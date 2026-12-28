package br.com.agrotrace.traceability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.agrotrace.contracts.PostgresForTests;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@EnabledIf("br.com.agrotrace.contracts.PostgresForTests#isAvailable")
class LotFlowPostgresTest extends LotFlowScenarios {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        PostgresForTests.register(registry);
    }

    /** Simula um administrador que desliga a trigger para adulterar o histórico. */
    @Override
    void tamper(String sql, Object... args) {
        jdbc.execute("ALTER TABLE event_store DISABLE TRIGGER USER");
        try {
            jdbc.update(sql, args);
        } finally {
            jdbc.execute("ALTER TABLE event_store ENABLE TRIGGER USER");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"UPDATE event_store SET actor_id = 'x'", "DELETE FROM event_store", "TRUNCATE event_store"})
    void triggerBlocksMutation(String sql) {
        UUID lotId = newLot();

        assertThatThrownBy(() -> jdbc.execute(sql)).hasMessageContaining("event_store is append-only");
        assertThat(lots.verifyIntegrity(lotId).valid()).isTrue();
    }

    @Test
    void jsonbReordersKeysButTheHashStillMatches() {
        UUID lotId = newLot();

        String stored = jdbc.queryForObject("SELECT payload::text FROM event_store WHERE aggregate_id = ?",
                String.class, lotId);

        assertThat(stored).startsWith("{\"crop\": \"Soja\", \"season\"");
        assertThat(lots.verifyIntegrity(lotId).valid()).isTrue();
    }
}
