package br.com.agrotrace.fiscal.nfe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CircuitBreakerTest {

    private static final Instant START = Instant.parse("2026-02-10T12:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final CircuitBreaker circuit = new CircuitBreaker(2, Duration.ofSeconds(30), clock);

    @BeforeEach
    void startClock() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    void opensOnlyAfterConsecutiveFailures() {
        circuit.recordFailure();
        circuit.recordSuccess();
        circuit.recordFailure();
        assertThat(circuit.allowsCall()).isTrue();

        circuit.recordFailure();
        assertThat(circuit.allowsCall()).isFalse();
    }

    @Test
    void letsASingleProbeThroughAndClosesOnSuccess() {
        circuit.recordFailure();
        circuit.recordFailure();
        when(clock.instant()).thenReturn(START.plusSeconds(30));

        assertThat(circuit.allowsCall()).isTrue();
        assertThat(circuit.allowsCall()).isFalse();

        circuit.recordSuccess();
        assertThat(circuit.allowsCall()).isTrue();
    }
}
