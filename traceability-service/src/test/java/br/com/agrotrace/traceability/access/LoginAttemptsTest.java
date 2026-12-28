package br.com.agrotrace.traceability.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LoginAttemptsTest {

    private static final Instant START = Instant.parse("2026-02-10T12:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @BeforeEach
    void exhaust() {
        when(clock.instant()).thenReturn(START);
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            assertThat(attempts.tryStart("ana")).isTrue();
        }
    }

    @Test
    void blocksOnlyTheUsernameThatFailedUntilTheWindowEnds() {
        assertThat(attempts.tryStart("ana")).isFalse();
        assertThat(attempts.tryStart("bia")).isTrue();

        when(clock.instant()).thenReturn(START.plus(LoginAttempts.WINDOW));
        assertThat(attempts.tryStart("ana")).isTrue();
    }

    @Test
    void successClearsTheCount() {
        attempts.succeeded("ana");

        assertThat(attempts.tryStart("ana")).isTrue();
    }
}
