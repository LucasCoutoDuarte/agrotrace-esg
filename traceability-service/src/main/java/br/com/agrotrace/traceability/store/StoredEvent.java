package br.com.agrotrace.traceability.store;

import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.LotEventEnvelope;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Immutable
@Table(name = "event_store")
public class StoredEvent implements Persistable<UUID> {

    @Id
    private UUID eventId;
    private UUID aggregateId;
    private long sequenceNumber;
    private String eventType;
    private int eventVersion;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String payload;
    private String actorId;
    private Instant occurredAt;
    private String previousHash;
    private String eventHash;

    protected StoredEvent() {
    }

    public StoredEvent(LotEventEnvelope event) {
        this.eventId = event.eventId();
        this.aggregateId = event.aggregateId();
        this.sequenceNumber = event.sequenceNumber();
        this.eventType = event.eventType();
        this.eventVersion = event.eventVersion();
        this.payload = event.payload();
        this.actorId = event.actorId();
        this.occurredAt = event.occurredAt();
        this.previousHash = event.previousHash();
        this.eventHash = event.eventHash();
    }

    public LotEventEnvelope toEnvelope() {
        return new LotEventEnvelope(eventId, aggregateId, sequenceNumber, eventType, eventVersion,
                ContractJson.canonicalize(payload), actorId, occurredAt, previousHash, eventHash);
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    /** Eventos são apenas inseridos; sem isto, o {@code save} de um id já preenchido viraria {@code merge}. */
    @Override
    public boolean isNew() {
        return true;
    }
}
