package br.com.agrotrace.traceability.access;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    /** Limite do BCrypt, que ignora o que passar disso. */
    private static final int MAX_PASSWORD_BYTES = 72;
    /** Depois disso é preciso informar a senha de novo, mesmo com o painel aberto. */
    static final Duration MAX_SESSION = Duration.ofHours(12);

    private final UserAccountRepository accounts;
    private final LoginAttempts attempts;
    private final Clock clock;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final String unknownUserHash = encoder.encode(UUID.randomUUID().toString());

    AccountService(UserAccountRepository accounts, LoginAttempts attempts, Clock clock) {
        this.accounts = accounts;
        this.attempts = attempts;
        this.clock = clock;
    }

    /** A resposta e o tempo são os mesmos para usuário inexistente, conta desativada e senha errada. */
    public UserAccount login(String username, String password) {
        String name = username.strip().toLowerCase(Locale.ROOT);
        Optional<UserAccount> account = accounts.findById(name).filter(UserAccount::isActive);
        if (!passwordMatches(name, password, account.map(UserAccount::getPasswordHash).orElse(unknownUserHash))) {
            throw new AccessException(HttpStatus.UNAUTHORIZED, "Usuário ou senha incorretos");
        }
        return account.orElseThrow();
    }

    /** Conta da sessão, se ela ainda puder ser renovada. */
    public Optional<UserAccount> renew(String username, Instant authenticatedAt) {
        if (clock.instant().isAfter(authenticatedAt.plus(MAX_SESSION))) {
            return Optional.empty();
        }
        return accounts.findById(username).filter(account -> account.accepts(authenticatedAt));
    }

    @Transactional
    public UserAccount changeOwnPassword(String username, String currentPassword, String newPassword) {
        UserAccount account = find(username);
        if (!account.isActive() || !passwordMatches(username, currentPassword, account.getPasswordHash())) {
            throw new AccessException(HttpStatus.UNPROCESSABLE_ENTITY, "A senha atual não confere");
        }
        account.changePassword(hash(newPassword), clock.instant());
        return account;
    }

    public List<UserAccount> list() {
        return accounts.findAllByOrderByUsername();
    }

    public UserAccount create(String username, String password, UserAccount.Role role) {
        try {
            return accounts.saveAndFlush(new UserAccount(username, hash(password), role, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            throw new AccessException(HttpStatus.CONFLICT, "Já existe um usuário com este nome");
        }
    }

    @Transactional
    public UserAccount resetPassword(String username, String password) {
        UserAccount account = find(username);
        account.changePassword(hash(password), clock.instant());
        return account;
    }

    /** Ninguém desativa a própria conta, então sempre resta um administrador ativo. */
    @Transactional
    public UserAccount setActive(String username, boolean active, String requestedBy) {
        if (!active && username.equals(requestedBy)) {
            throw new AccessException(HttpStatus.UNPROCESSABLE_ENTITY, "Você não pode desativar a própria conta");
        }
        UserAccount account = find(username);
        account.setActive(active);
        return account;
    }

    private boolean passwordMatches(String username, String password, String hash) {
        if (!attempts.tryStart(username)) {
            throw new AccessException(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas. Aguarde um minuto");
        }
        boolean matches = encoder.matches(password, hash);
        if (matches) {
            attempts.succeeded(username);
        }
        return matches;
    }

    private String hash(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new AccessException(HttpStatus.BAD_REQUEST, "A senha é longa demais");
        }
        return encoder.encode(password);
    }

    private UserAccount find(String username) {
        return accounts.findById(username)
                .orElseThrow(() -> new AccessException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
    }
}
