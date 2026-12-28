package br.com.agrotrace.fiscal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.FiscalInvoiceValidated;
import br.com.agrotrace.contracts.NfeStatus;
import br.com.agrotrace.fiscal.nfe.NfeRecordRepository;
import br.com.agrotrace.fiscal.outbox.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.ResultActions;

/** Mesmos cenários executados no H2 e no PostgreSQL pelas subclasses. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class NfeFlowScenarios {

    @Autowired
    MockMvc anonymous;
    @Autowired
    WebApplicationContext context;
    MockMvc mvc;
    @Autowired
    NfeRecordRepository records;
    @Autowired
    OutboxRepository outbox;

    @BeforeEach
    void cleanDatabase() {
        records.deleteAll();
        outbox.deleteAll();
    }

    @BeforeEach
    void signIn() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").with(user("ana")).with(csrf())).build();
    }

    @ParameterizedTest
    @CsvSource({TestKeys.AUTHORIZED + ",AUTHORIZED", TestKeys.CANCELLED + ",CANCELLED", TestKeys.DENIED + ",DENIED"})
    void persistsAndPublishesEachSandboxScenario(String key, NfeStatus expected) throws Exception {
        validate(key).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expected.name()))
                .andExpect(jsonPath("$.source").value("SANDBOX"));

        mvc.perform(get("/api/v1/fiscal/nfe/{key}", key)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expected.name()));
        assertThat(outbox.findAll()).singleElement().satisfies(pending -> {
            FiscalInvoiceValidated event = ContractJson.read(pending.getPayload(), FiscalInvoiceValidated.class);
            assertThat(event.eventId()).isEqualTo(pending.getEventId());
            assertThat(event.accessKey()).isEqualTo(key);
            assertThat(event.status()).isEqualTo(expected);
        });
    }

    @Test
    void revalidationUpdatesTheRecordAndPublishesAgain() throws Exception {
        validate(TestKeys.AUTHORIZED).andExpect(status().isOk());
        validate(TestKeys.AUTHORIZED).andExpect(status().isOk());

        assertThat(records.count()).isEqualTo(1);
        assertThat(outbox.count()).isEqualTo(2);
    }

    @Test
    void rejectsInvalidKeysAndReportsUnknownOnes() throws Exception {
        validate("1".repeat(44)).andExpect(status().isBadRequest());
        validate("123").andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/fiscal/nfe/{key}", TestKeys.DENIED)).andExpect(status().isNotFound());
        assertThat(outbox.count()).isZero();
    }

    private ResultActions validate(String key) throws Exception {
        return mvc.perform(post("/api/v1/fiscal/nfe/validate").contentType(MediaType.APPLICATION_JSON)
                .content("{\"accessKey\":\"" + key + "\"}"));
    }

    @Test
    void requiresLogin() throws Exception {
        anonymous.perform(get("/api/v1/fiscal/nfe/{key}", TestKeys.AUTHORIZED)).andExpect(status().isUnauthorized());
        anonymous.perform(post("/api/v1/fiscal/nfe/validate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"accessKey\":\"" + TestKeys.AUTHORIZED + "\"}")).andExpect(status().isUnauthorized());
        assertThat(outbox.count()).isZero();
    }
}
