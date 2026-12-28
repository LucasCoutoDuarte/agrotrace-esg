package br.com.agrotrace.traceability.access;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Limita as tentativas de senha por usuário, exista a conta ou não, para não revelar quais existem.
 * Fica em memória: reiniciar o serviço zera a contagem.
 */
@Component
class LoginAttempts {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_USERNAMES = 10_000;

    private final Clock clock;
    private final Map<String, Attempts> byUsername = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
            return size() > MAX_USERNAMES;
        }
    };

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Conta a tentativa antes de conferir a senha, para que requisições simultâneas não passem do limite. */
    synchronized boolean tryStart(String username) {
        Instant now = clock.instant();
        Attempts current = byUsername.get(username);
        if (current == null || !now.isBefore(current.since().plus(WINDOW))) {
            byUsername.remove(username);
            current = new Attempts(0, now);
        }
        if (current.count() >= MAX_FAILURES) {
            return false;
        }
        byUsername.put(username, new Attempts(current.count() + 1, current.since()));
        return true;
    }

    synchronized void succeeded(String username) {
        byUsername.remove(username);
    }

    private record Attempts(int count, Instant since) {
    }
}
