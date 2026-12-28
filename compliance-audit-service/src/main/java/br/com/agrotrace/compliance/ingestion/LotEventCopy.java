package br.com.agrotrace.compliance.ingestion;

import br.com.agrotrace.contracts.LotEventEnvelope;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** Cópia do evento mantida por este serviço para verificar a cadeia sem depender do banco de origem. */
@Entity
@Table(name = "lot_events")
public class LotEventCopy implements Persistable<UUID> {

    @Id
    private UUID eventId;
    private UUID lotId;
    private long sequenceNumber;
    private String eventType;
    private int eventVersion;
    private String payload;
    private String actorId;
    private Instant occurredAt;
    private String previousHash;
    private String eventHash;

    protected LotEventCopy() {
    }

    LotEventCopy(LotEventEnvelope event) {
        this.eventId = event.eventId();
        this.lotId = event.aggregateId();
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
        return new LotEventEnvelope(eventId, lotId, sequenceNumber, eventType, eventVersion, payload, actorId,
                occurredAt, previousHash, eventHash);
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
