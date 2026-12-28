package br.com.agrotrace.traceability.domain;

import br.com.agrotrace.contracts.ConservationPracticeRecorded;
import br.com.agrotrace.contracts.FiscalInvoiceLinked;
import br.com.agrotrace.contracts.HarvestRecorded;
import br.com.agrotrace.contracts.LaborComplianceAttested;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import br.com.agrotrace.contracts.SoilManagementRecorded;
import br.com.agrotrace.contracts.WasteDisposalRecorded;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Lote de produção. O estado só muda por {@link #apply}, seja no replay do histórico ou em um evento novo. */
public final class ProductionLot {

    private final UUID lotId;
    private LotCreated origin;
    private LotStatus status;
    private BigDecimal harvestedKg;
    private String invoiceAccessKey;
    private long version;
    private String lastEventHash = LotEventEnvelope.GENESIS_HASH;

    private ProductionLot(UUID lotId) {
        this.lotId = lotId;
    }

    /** @param history eventos do lote em ordem crescente de sequência; vazio para um lote ainda não criado */
    public static ProductionLot replay(UUID lotId, List<LotEventEnvelope> history) {
        ProductionLot lot = new ProductionLot(lotId);
        history.forEach(lot::apply);
        return lot;
    }

    /** Valida o evento contra o estado atual, sela o próximo elo da cadeia e o aplica. */
    public LotEventEnvelope record(LotEventPayload payload, String actorId, Instant occurredAt) {
        requireAllowed(payload);
        LotEventEnvelope event = LotEventEnvelope.seal(UUID.randomUUID(), lotId, version + 1, payload, actorId,
                occurredAt, lastEventHash);
        apply(event);
        return event;
    }

    private void requireAllowed(LotEventPayload payload) {
        if (origin == null && !(payload instanceof LotCreated)) {
            throw new DomainRuleViolationException("O primeiro evento do lote deve ser LotCreated");
        }
        switch (payload) {
            case LotCreated ignored when origin != null ->
                    throw new DomainRuleViolationException("O lote já foi criado");
            case SoilManagementRecorded ignored when harvestedKg != null ->
                    throw new DomainRuleViolationException("Manejo de solo após a colheita pertence a um novo lote");
            case ConservationPracticeRecorded ignored when harvestedKg != null ->
                    throw new DomainRuleViolationException("Prática conservacionista após a colheita pertence a um novo lote");
            case HarvestRecorded ignored when harvestedKg != null ->
                    throw new DomainRuleViolationException("A colheita do lote já foi registrada");
            case FiscalInvoiceLinked ignored when harvestedKg == null ->
                    throw new DomainRuleViolationException("A NF-e só pode ser vinculada após a colheita");
            case LaborComplianceAttested labor when labor.validUntil().isBefore(labor.attestedOn()) ->
                    throw new DomainRuleViolationException("A validade do atestado é anterior à sua emissão");
            default -> { }
        }
    }

    private void apply(LotEventEnvelope event) {
        switch (event.readPayload()) {
            case LotCreated created -> {
                origin = created;
                status = LotStatus.IN_CULTIVATION;
            }
            case HarvestRecorded harvest -> {
                harvestedKg = harvest.quantityKg();
                status = LotStatus.HARVESTED;
            }
            case FiscalInvoiceLinked invoice -> {
                invoiceAccessKey = invoice.accessKey();
                status = LotStatus.INVOICED;
            }
            case SoilManagementRecorded ignored -> { }
            case ConservationPracticeRecorded ignored -> { }
            case WasteDisposalRecorded ignored -> { }
            case LaborComplianceAttested ignored -> { }
        }
        version = event.sequenceNumber();
        lastEventHash = event.eventHash();
    }

    public UUID lotId() {
        return lotId;
    }

    public LotCreated origin() {
        return origin;
    }

    public LotStatus status() {
        return status;
    }

    public BigDecimal harvestedKg() {
        return harvestedKg;
    }

    public String invoiceAccessKey() {
        return invoiceAccessKey;
    }

    public long version() {
        return version;
    }

    public String lastEventHash() {
        return lastEventHash;
    }
}
