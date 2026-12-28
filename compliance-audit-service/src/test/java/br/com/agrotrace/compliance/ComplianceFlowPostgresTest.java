package br.com.agrotrace.compliance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.agrotrace.contracts.PostgresForTests;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@EnabledIf("br.com.agrotrace.contracts.PostgresForTests#isAvailable")
class ComplianceFlowPostgresTest extends ComplianceFlowScenarios {

    private static final String INSERT = """
            INSERT INTO certificates (certificate_code, lot_id, status, issued_at, snapshot, verification_hash, lock_version)
            VALUES (?, '00000000-0000-0000-0000-000000000001', ?, now(), '{}', '-', 0)""";

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        PostgresForTests.register(registry);
    }

    @Test
    void databaseAllowsOnlyOneActiveCertificatePerLot() {
        jdbc.update(INSERT, "A", "REVOKED");
        jdbc.update(INSERT, "B", "ACTIVE");

        assertThatThrownBy(() -> jdbc.update(INSERT, "C", "ACTIVE")).isInstanceOf(DuplicateKeyException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates", Integer.class)).isEqualTo(2);
    }
}
