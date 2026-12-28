package br.com.agrotrace.compliance;

import static br.com.agrotrace.compliance.LotFixtures.ACCESS_KEY;
import static br.com.agrotrace.compliance.LotFixtures.CREATED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.agrotrace.compliance.ingestion.EventListeners;
import br.com.agrotrace.compliance.ingestion.InvoiceStatusRepository;
import br.com.agrotrace.compliance.ingestion.LotEventCopyRepository;
import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.FiscalInvoiceValidated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.NfeStatus;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.ResultActions;

/** Mesmos cenários executados no H2 e no PostgreSQL pelas subclasses. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ComplianceFlowScenarios {

    private static final Instant NOW = Instant.parse("2026-02-10T12:00:00Z");

    @Autowired
    EventListeners listeners;
    @Autowired
    LotEventCopyRepository lotEvents;
    @Autowired
    InvoiceStatusRepository invoices;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MockMvc anonymous;
    @Autowired
    WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("DELETE FROM certificates");
        jdbc.execute("DELETE FROM invoice_status");
        jdbc.execute("DELETE FROM lot_events");
        jdbc.execute("DELETE FROM processed_events");
    }

    @BeforeEach
    void signIn() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").with(user("ana")).with(csrf())).build();
    }

    @Test
    void redeliveredEventsAreProcessedOnce() {
        Message lotEvent = message(LotFixtures.chain(CREATED).getFirst());
        Message invoice = message(validated(NfeStatus.AUTHORIZED, NOW));

        for (int i = 0; i < 3; i++) {
            listeners.onLotEvent(lotEvent);
            listeners.onFiscalEvent(invoice);
        }

        assertThat(lotEvents.count()).isEqualTo(1);
        assertThat(invoices.count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM processed_events", Integer.class)).isEqualTo(2);
    }

    @Test
    void olderInvoiceStatusDoesNotOverwriteNewerOne() {
        listeners.onFiscalEvent(message(validated(NfeStatus.CANCELLED, NOW)));
        listeners.onFiscalEvent(message(validated(NfeStatus.AUTHORIZED, NOW.minusSeconds(60))));

        assertThat(invoices.findById(ACCESS_KEY).orElseThrow().getStatus()).isEqualTo(NfeStatus.CANCELLED);
    }

    @Test
    void failedEventLeavesNoProcessedMark() {
        LotEventEnvelope first = LotFixtures.chain(CREATED).getFirst();
        LotEventEnvelope conflicting = LotEventEnvelope.seal(UUID.randomUUID(), first.aggregateId(), 1, CREATED, "bia",
                NOW, LotEventEnvelope.GENESIS_HASH);
        listeners.onLotEvent(message(first));

        assertThatThrownBy(() -> listeners.onLotEvent(message(conflicting))).isInstanceOf(RuntimeException.class);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM processed_events", Integer.class)).isEqualTo(1);
    }

    @Test
    void rejectsEventThatCouldNotBeEvaluatedLater() {
        LotEventEnvelope e = LotFixtures.chain(CREATED).getFirst();
        LotEventEnvelope poisoned = new LotEventEnvelope(e.eventId(), e.aggregateId(), 1, "HarvestRecorded", 1,
                "{\"quantityKg\":1e999999999}", "ana", NOW, e.previousHash(), e.eventHash());

        assertThatThrownBy(() -> listeners.onLotEvent(message(poisoned))).isInstanceOf(IllegalArgumentException.class);
        assertThat(lotEvents.count()).isZero();
    }

    @Test
    void rejectsUnsupportedEventVersion() {
        FiscalInvoiceValidated future = new FiscalInvoiceValidated(UUID.randomUUID(), 2, ACCESS_KEY,
                NfeStatus.AUTHORIZED, NOW);

        assertThatThrownBy(() -> listeners.onFiscalEvent(message(future))).hasMessageContaining("Versão de evento");
    }

    @Test
    void acceptsEventsDeliveredOutOfOrder() throws Exception {
        List<LotEventEnvelope> events = LotFixtures.compliantLot();
        listeners.onFiscalEvent(message(validated(NfeStatus.AUTHORIZED, NOW)));
        events.reversed().forEach(event -> listeners.onLotEvent(message(event)));

        evaluate(events).andExpect(jsonPath("$.compliant").value(true))
                .andExpect(jsonPath("$.evaluatedVersion").value(6));
    }

    @Test
    void gapInTheChainKeepsTheLotPending() throws Exception {
        List<LotEventEnvelope> events = LotFixtures.compliantLot();
        LotEventEnvelope delayed = events.remove(1);
        deliver(events);

        evaluate(events).andExpect(jsonPath("$.compliant").value(false))
                .andExpect(jsonPath("$.pendingRequirements[0].rule").value("HASH_CHAIN_INTEGRITY"));

        listeners.onLotEvent(message(delayed));
        evaluate(events).andExpect(jsonPath("$.compliant").value(true));
    }

    @Test
    void refusesCertificateAndListsPendingRequirements() throws Exception {
        LotEventEnvelope created = LotFixtures.chain(CREATED).getFirst();
        listeners.onLotEvent(message(created));

        mvc.perform(post("/api/v1/compliance/lots/{id}/certificate", created.aggregateId()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.pendingRequirements", hasSize(4)));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates", Integer.class)).isZero();
    }

    @Test
    void certificateLifecycle() throws Exception {
        List<LotEventEnvelope> events = LotFixtures.compliantLot();
        deliver(events);
        UUID lotId = events.getFirst().aggregateId();

        String code = issue(lotId, 201);
        issue(lotId, 409);
        mvc.perform(get("/api/v1/compliance/certificates/{code}", code)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.authentic").value(true))
                .andExpect(jsonPath("$.snapshot.certificateCode").value(code))
                .andExpect(jsonPath("$.snapshot.report.lastEventHash").value(events.getLast().eventHash()));

        revoke(code, 200);
        revoke(code, 409);
        mvc.perform(get("/api/v1/compliance/certificates/{code}", code))
                .andExpect(jsonPath("$.status").value("REVOKED"))
                .andExpect(jsonPath("$.revokedBy").value("ana"))
                .andExpect(jsonPath("$.revocationReason").value("Erro cadastral"));
        issue(lotId, 201);
        mvc.perform(get("/api/v1/compliance/lots/{id}/certificates", lotId))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[1].certificateCode").value(code));
    }

    @Test
    void detectsSnapshotChangedDirectlyInTheDatabase() throws Exception {
        List<LotEventEnvelope> events = LotFixtures.compliantLot();
        deliver(events);
        String code = issue(events.getFirst().aggregateId(), 201);

        jdbc.update("UPDATE certificates SET snapshot = REPLACE(snapshot, 'Boa Vista', 'Outra') WHERE certificate_code = ?",
                code);

        mvc.perform(get("/api/v1/compliance/certificates/{code}", code)).andExpect(jsonPath("$.authentic").value(false));
    }

    @Test
    void unknownResourcesReturn404() throws Exception {
        mvc.perform(post("/api/v1/compliance/lots/{id}/evaluate", UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/compliance/certificates/AGT-0")).andExpect(status().isNotFound());
    }

    private void deliver(List<LotEventEnvelope> events) {
        events.forEach(event -> listeners.onLotEvent(message(event)));
        listeners.onFiscalEvent(message(validated(NfeStatus.AUTHORIZED, NOW)));
    }

    private ResultActions evaluate(List<LotEventEnvelope> events) throws Exception {
        return mvc.perform(post("/api/v1/compliance/lots/{id}/evaluate", events.getFirst().aggregateId()))
                .andExpect(status().isOk());
    }

    private String issue(UUID lotId, int expectedStatus) throws Exception {
        String body = mvc.perform(post("/api/v1/compliance/lots/{id}/certificate", lotId))
                .andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
        return expectedStatus == 201 ? JsonPath.read(body, "$.certificateCode") : null;
    }

    private void revoke(String code, int expectedStatus) throws Exception {
        mvc.perform(post("/api/v1/compliance/certificates/{code}/revoke", code).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Erro cadastral\"}")).andExpect(status().is(expectedStatus));
    }

    private static FiscalInvoiceValidated validated(NfeStatus status, Instant at) {
        return new FiscalInvoiceValidated(UUID.randomUUID(), FiscalInvoiceValidated.EVENT_VERSION, ACCESS_KEY, status, at);
    }

    private static Message message(Object event) {
        return new Message(ContractJson.canonical(event).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void onlyTheCertificateLookupIsPublic() throws Exception {
        List<LotEventEnvelope> events = LotFixtures.compliantLot();
        deliver(events);
        UUID lotId = events.getFirst().aggregateId();
        String code = issue(lotId, 201);

        anonymous.perform(get("/api/v1/compliance/certificates/{code}", code)).andExpect(status().isOk());
        anonymous.perform(get("/api/v1/compliance/lots/{id}/certificates", lotId)).andExpect(status().isUnauthorized());
        anonymous.perform(post("/api/v1/compliance/lots/{id}/evaluate", lotId).with(csrf()))
                .andExpect(status().isUnauthorized());
        anonymous.perform(post("/api/v1/compliance/lots/{id}/certificate", lotId).with(csrf()))
                .andExpect(status().isUnauthorized());
        anonymous.perform(post("/api/v1/compliance/certificates/{code}/revoke", code).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/compliance/certificates/{code}", code)).andExpect(jsonPath("$.status").value("ACTIVE"));

        revoke(code, 200);
        anonymous.perform(get("/api/v1/compliance/certificates/{code}", code))
                .andExpect(jsonPath("$.revocationReason").value("Erro cadastral"))
                .andExpect(jsonPath("$.revokedBy").value(nullValue()));
    }
}
