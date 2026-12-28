package br.com.agrotrace.traceability.access;

import br.com.agrotrace.security.SessionTokens;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Acesso", description = "Login e contas de usuário")
public class AccessController {

    static final String USERNAME = "[a-z0-9][a-z0-9._-]{2,49}";

    private final AccountService accounts;
    private final SessionTokens tokens;
    private final Clock clock;

    AccessController(AccountService accounts, SessionTokens tokens, Clock clock) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.clock = clock;
    }

    @PostMapping("/session")
    public ResponseEntity<UserAccount> login(@Valid @RequestBody LoginRequest request) {
        return open(accounts.login(request.username(), request.password()), clock.instant());
    }

    /** Renova a sessão se a conta continuar válida. Responde 204, e não 401, quando não há sessão. */
    @GetMapping("/session")
    public ResponseEntity<UserAccount> renew(HttpServletRequest request) {
        return tokens.read(request)
                .flatMap(session -> accounts
                        .renew(session.getSubject(), SessionTokens.authenticatedAt(session))
                        .map(account -> open(account, SessionTokens.authenticatedAt(session))))
                .orElseGet(this::close);
    }

    @DeleteMapping("/session")
    public ResponseEntity<UserAccount> logout() {
        return close();
    }

    @PutMapping("/session/password")
    public ResponseEntity<UserAccount> changeOwnPassword(Principal user,
            @Valid @RequestBody ChangePasswordRequest request) {
        return open(accounts.changeOwnPassword(user.getName(), request.currentPassword(), request.newPassword()),
                clock.instant());
    }

    @GetMapping("/users")
    public List<UserAccount> users() {
        return accounts.list();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserAccount create(@Valid @RequestBody CreateUserRequest request) {
        return accounts.create(request.username(), request.password(), request.role());
    }

    @PutMapping("/users/{username}/password")
    public UserAccount resetPassword(@PathVariable String username, @Valid @RequestBody ResetPasswordRequest request) {
        return accounts.resetPassword(username, request.password());
    }

    @PutMapping("/users/{username}/active")
    public UserAccount setActive(@PathVariable String username, @Valid @RequestBody SetActiveRequest request,
            Principal admin) {
        return accounts.setActive(username, request.active(), admin.getName());
    }

    private ResponseEntity<UserAccount> open(UserAccount account, Instant authenticatedAt) {
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,
                tokens.issue(account.getUsername(), account.getRole().name(), authenticatedAt).toString()).body(account);
    }

    private ResponseEntity<UserAccount> close() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, tokens.clear().toString()).build();
    }

    public record LoginRequest(@NotBlank @Size(max = 50) String username, @NotBlank @Size(max = 72) String password) {
    }

    public record ChangePasswordRequest(@NotBlank @Size(max = 72) String currentPassword,
                                        @NotBlank @Size(min = 12, max = 72) String newPassword) {
    }

    public record CreateUserRequest(@NotNull @Pattern(regexp = USERNAME) String username,
                                    @NotBlank @Size(min = 12, max = 72) String password,
                                    @NotNull UserAccount.Role role) {
    }

    public record ResetPasswordRequest(@NotBlank @Size(min = 12, max = 72) String password) {
    }

    public record SetActiveRequest(@NotNull Boolean active) {
    }
}
