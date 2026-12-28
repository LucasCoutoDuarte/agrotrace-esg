package br.com.agrotrace.fiscal;

import br.com.agrotrace.contracts.PostgresForTests;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@EnabledIf("br.com.agrotrace.contracts.PostgresForTests#isAvailable")
class NfeFlowPostgresTest extends NfeFlowScenarios {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        PostgresForTests.register(registry);
    }
}
