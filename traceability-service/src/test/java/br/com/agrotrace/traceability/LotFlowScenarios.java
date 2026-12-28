package br.com.agrotrace.traceability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.agrotrace.contracts.ChainVerification;
import br.com.agrotrace.contracts.ConservationPracticeRecorded;
import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.HarvestRecorded;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.traceability.outbox.OutboxRepository;
import br.com.agrotrace.traceability.store.ConcurrencyConflictException;
import br.com.agrotrace.traceability.store.EventStoreRepository;
import br.com.agrotrace.traceability.store.LotService;
import br.com.agrotrace.traceability.store.StoredEvent;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Mesmos cenários executados no H2 e no PostgreSQL pelas subclasses. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class LotFlowScenarios {

    private static final LocalDate DAY = LocalDate.of(2026, 2, 10);
    static final LotCreated CREATED =
            new LotCreated("Fazenda São João", "MT-5107925-" + "A1".repeat(16), "Soja", "2025/2026");

    @Autowired
    LotService lots;
    @Autowired
    EventStoreRepository eventStore;
    @Autowired
    OutboxRepository outbox;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MockMvc anonymous;
    @Autowired
    WebApplicationContext context;
    MockMvc mvc;

    abstract void tamper(String sql, Object... args);

    @BeforeEach
    void signIn() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").with(user("ana")).with(csrf())).build();
    }

    @Test
    void recordsEventsThroughTheApiAndExposesTimeline() throws Exception {
        String receipt = mvc.perform(post("/api/v1/lots").contentType(MediaType.APPLICATION_JSON).content("""
                        {"lot":{"propertyName":"Fazenda São João",
                         "carCode":"MT-5107925-A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1","crop":"Soja","season":"2025/2026"}}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andReturn().getResponse().getContentAsString();
        String lotId = JsonPath.read(receipt, "$.lotId");

        postEvent(lotId, """
                {"eventType":"HarvestRecorded","expectedVersion":1,"actorId":"outra.pessoa",
                 "payload":{"quantityKg":48000.50,"harvestedOn":"2026-02-10"}}""", 201);

        mvc.perform(get("/api/v1/lots/{id}/timeline", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lot.status").value("HARVESTED"))
                .andExpect(jsonPath("$.lot.version").value(2))
                .andExpect(jsonPath("$.events.length()").value(2))
                .andExpect(jsonPath("$.events[1].actorId").value("ana"))
                .andExpect(jsonPath("$.events[1].payload.quantityKg").value(48000.5));
        mvc.perform(get("/api/v1/lots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.lotId == '" + lotId + "')].status").value("HARVESTED"));
        mvc.perform(get("/api/v1/lots/{id}/verify-integrity", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void mapsErrorsToHttpStatus() throws Exception {
        String lotId = newLot().toString();
        String harvest = "\"payload\":{\"quantityKg\":10,\"harvestedOn\":\"2026-02-10\"}}";

        postEvent(lotId, "{\"eventType\":\"Unknown\"," + harvest, 400);
        postEvent(lotId, "{\"eventType\":\"SoilManagementRecorded\",\"payload\":{\"technique\":\"a\\u0000\","
                + "\"performedOn\":\"2026-02-10\"}}", 400);
        postEvent(lotId, "{\"eventType\":\"HarvestRecorded\",\"payload\":{\"quantityKg\":-1}}", 400);
        postEvent(lotId, "{\"eventType\":\"HarvestRecorded\",\"payload\":{\"typo\":1}}", 400);
        postEvent(lotId, "{\"eventType\":\"HarvestRecorded\",\"expectedVersion\":9," + harvest, 409);
        postEvent(lotId, "{\"eventType\":\"FiscalInvoiceLinked\",\"payload\":{\"accessKey\":\""
                + "1".repeat(44) + "\"}}", 422);
        postEvent(UUID.randomUUID().toString(), "{\"eventType\":\"HarvestRecorded\"," + harvest, 404);
        mvc.perform(get("/api/v1/lots/{id}/verify-integrity", UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void writesOutboxInTheSameTransactionAsTheEvent() {
        LotEventEnvelope event = lots.create(CREATED, "ana");

        var pending = outbox.findAll().stream().filter(o -> o.getEventId().equals(event.eventId())).toList();

        assertThat(pending).singleElement().satisfies(o -> {
            assertThat(o.getRoutingKey()).isEqualTo("lot.LotCreated");
            assertThat(o.getPublishedAt()).isNull();
            assertThat(ContractJson.read(o.getPayload(), LotEventEnvelope.class)).isEqualTo(event);
        });
    }

    @Test
    void databaseRejectsTwoEventsInTheSamePosition() {
        LotEventEnvelope first = lots.create(CREATED, "ana");
        LotEventEnvelope duplicate = LotEventEnvelope.seal(UUID.randomUUID(), first.aggregateId(), 1, CREATED, "bia",
                Instant.now(), LotEventEnvelope.GENESIS_HASH);

        assertThatThrownBy(() -> eventStore.saveAndFlush(new StoredEvent(duplicate)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void concurrentWritersNeverForkTheChain() throws Exception {
        UUID lotId = newLot();
        int writers = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(writers)) {
            for (int i = 0; i < writers; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return lots.record(lotId, new ConservationPracticeRecorded("Curva de nível", BigDecimal.TEN, DAY),
                            "ana", 1L);
                }));
            }
            start.countDown();
        }

        int accepted = 0;
        for (Future<?> result : results) {
            try {
                result.get();
                accepted++;
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(ConcurrencyConflictException.class);
            }
        }
        assertThat(accepted).isEqualTo(1);
        assertThat(lots.verifyIntegrity(lotId)).isEqualTo(new ChainVerification(true, 2, null, null));
    }

    @Test
    void detectsPayloadChangedDirectlyInTheDatabase() {
        UUID lotId = newLot();
        lots.record(lotId, new HarvestRecorded(new BigDecimal("100"), DAY), "ana", null);

        tamper("UPDATE event_store SET actor_id = 'intruso' WHERE aggregate_id = ? AND sequence_number = 1", lotId);

        ChainVerification result = lots.verifyIntegrity(lotId);
        assertThat(result.valid()).isFalse();
        assertThat(result.firstInvalidSequence()).isEqualTo(1L);
    }

    @Test
    void detectsRemovalOfTheLastEvent() {
        UUID lotId = newLot();
        lots.record(lotId, new HarvestRecorded(new BigDecimal("100"), DAY), "ana", null);

        tamper("DELETE FROM event_store WHERE aggregate_id = ? AND sequence_number = 2", lotId);

        assertThat(lots.verifyIntegrity(lotId).valid()).isFalse();
    }

    UUID newLot() {
        return lots.create(CREATED, "ana").aggregateId();
    }

    private void postEvent(String lotId, String body, int expectedStatus) throws Exception {
        mvc.perform(post("/api/v1/lots/{id}/events", lotId).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus));
    }
}
