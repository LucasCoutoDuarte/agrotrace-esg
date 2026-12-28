package br.com.agrotrace.traceability.access;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.Persistable;

/** O nome de usuário é gravado como autor dos eventos, por isso não muda e a conta nunca é apagada. */
@Entity
@Table(name = "user_accounts")
public class UserAccount implements Persistable<String> {

    public enum Role {
        ADMIN,
        OPERATOR
    }

    @Id
    private String username;
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    private Role role;
    private boolean active;
    private Instant createdAt;
    private Instant passwordChangedAt;
    @Transient
    private boolean persisted;

    protected UserAccount() {
    }

    UserAccount(String username, String passwordHash, Role role, Instant now) {
        this.username = username;
        this.role = role;
        this.active = true;
        this.createdAt = now;
        changePassword(passwordHash, now);
    }

    void changePassword(String newHash, Instant now) {
        passwordHash = newHash;
        // A sessão guarda o instante do login em segundos; a mesma precisão permite comparar os dois.
        passwordChangedAt = now.truncatedTo(ChronoUnit.SECONDS);
    }

    void setActive(boolean active) {
        this.active = active;
    }

    /** Falso quando a conta foi desativada ou a senha mudou depois do login. */
    boolean accepts(Instant authenticatedAt) {
        return active && !authenticatedAt.isBefore(passwordChangedAt);
    }

    public String getUsername() {
        return username;
    }

    @JsonIgnore
    String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    @JsonIgnore
    public String getId() {
        return username;
    }

    /** Com o nome como chave, sem isto o save de um nome repetido sobrescreveria a conta existente. */
    @Override
    @JsonIgnore
    public boolean isNew() {
        return !persisted;
    }

    @PostLoad
    @PostPersist
    void markPersisted() {
        persisted = true;
    }
}
