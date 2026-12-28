package br.com.agrotrace.fiscal.nfe;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Abre após falhas consecutivas e, passado o tempo de espera, deixa passar uma única chamada de teste. */
class CircuitBreaker {

    private final int failureThreshold;
    private final Duration openDuration;
    private final Clock clock;
    private int consecutiveFailures;
    private Instant retryAt;

    CircuitBreaker(int failureThreshold, Duration openDuration, Clock clock) {
        this.failureThreshold = failureThreshold;
        this.openDuration = openDuration;
        this.clock = clock;
    }

    synchronized boolean allowsCall() {
        if (retryAt == null) {
            return true;
        }
        Instant now = clock.instant();
        if (now.isBefore(retryAt)) {
            return false;
        }
        // Adia a próxima liberação para que chamadas simultâneas não acompanhem a chamada de teste.
        retryAt = now.plus(openDuration);
        return true;
    }

    synchronized void recordSuccess() {
        consecutiveFailures = 0;
        retryAt = null;
    }

    synchronized void recordFailure() {
        consecutiveFailures++;
        if (consecutiveFailures >= failureThreshold) {
            retryAt = clock.instant().plus(openDuration);
        }
    }
}
