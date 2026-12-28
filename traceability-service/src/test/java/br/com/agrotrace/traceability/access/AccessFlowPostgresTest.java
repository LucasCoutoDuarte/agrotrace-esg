package br.com.agrotrace.traceability.access;

import br.com.agrotrace.contracts.PostgresForTests;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@EnabledIf("br.com.agrotrace.contracts.PostgresForTests#isAvailable")
class AccessFlowPostgresTest extends AccessFlowScenarios {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        PostgresForTests.register(registry);
    }
}
