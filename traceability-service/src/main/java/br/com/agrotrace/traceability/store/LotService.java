package br.com.agrotrace.traceability.store;

import br.com.agrotrace.contracts.ChainVerification;
import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import br.com.agrotrace.contracts.MessagingTopology;
import br.com.agrotrace.traceability.domain.ProductionLot;
import br.com.agrotrace.traceability.outbox.OutboxEvent;
import br.com.agrotrace.traceability.outbox.OutboxRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LotService {

    private static final Limit RECENT_LOTS = Limit.of(100);

    private final EventStoreRepository eventStore;
    private final LotReadModelRepository readModels;
    private final OutboxRepository outbox;
    private final Clock clock;

    public LotService(EventStoreRepository eventStore, LotReadModelRepository readModels, OutboxRepository outbox,
                      Clock clock) {
        this.eventStore = eventStore;
        this.readModels = readModels;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public LotEventEnvelope create(LotCreated payload, String actorId) {
        return append(ProductionLot.replay(UUID.randomUUID(), List.of()), payload, actorId);
    }

    /** @param expectedVersion versão conhecida pelo cliente, ou {@code null} para aceitar a versão atual */
    @Transactional
    public LotEventEnvelope record(UUID lotId, LotEventPayload payload, String actorId, Long expectedVersion) {
        ProductionLot lot = ProductionLot.replay(lotId, history(lotId));
        if (expectedVersion != null && expectedVersion != lot.version()) {
            throw new ConcurrencyConflictException(
                    "Versão esperada %d, versão atual %d".formatted(expectedVersion, lot.version()));
        }
        return append(lot, payload, actorId);
    }

    /** Lotes alterados mais recentemente, a partir da projeção de leitura. */
    @Transactional(readOnly = true)
    public List<LotReadModel> recent() {
        return readModels.findAllByOrderByUpdatedAtDesc(RECENT_LOTS);
    }

    @Transactional(readOnly = true)
    public Timeline timeline(UUID lotId) {
        List<LotEventEnvelope> events = history(lotId);
        return new Timeline(readModels.findById(lotId).orElseThrow(() -> new LotNotFoundException(lotId)), events);
    }

    /**
     * Recalcula a cadeia e compara seu último elo com a projeção. A cadeia sozinha não percebe a remoção dos últimos
     * eventos, porque o prefixo restante continua válido.
     */
    @Transactional(readOnly = true)
    public ChainVerification verifyIntegrity(UUID lotId) {
        LotReadModel readModel = readModels.findById(lotId).orElseThrow(() -> new LotNotFoundException(lotId));
        List<LotEventEnvelope> events = load(lotId);
        ChainVerification chain = ChainVerification.verify(events);
        if (!chain.valid()) {
            return chain;
        }
        String lastHash = events.isEmpty() ? LotEventEnvelope.GENESIS_HASH : events.getLast().eventHash();
        if (events.size() != readModel.getVersion() || !lastHash.equals(readModel.getLastEventHash())) {
            return new ChainVerification(false, events.size(), events.size() + 1L,
                    "Último evento da cadeia diverge da projeção do lote");
        }
        return chain;
    }

    private LotEventEnvelope append(ProductionLot lot, LotEventPayload payload, String actorId) {
        LotEventEnvelope event = lot.record(payload, actorId, clock.instant());
        try {
            eventStore.saveAndFlush(new StoredEvent(event));
        } catch (DataIntegrityViolationException e) {
            throw new ConcurrencyConflictException("Outro evento foi gravado no lote ao mesmo tempo; tente novamente");
        }
        readModels.save(new LotReadModel(lot, event.occurredAt()));
        outbox.save(new OutboxEvent(event.eventId(), MessagingTopology.LOT_ROUTING_PREFIX + event.eventType(),
                ContractJson.canonical(event), event.occurredAt()));
        return event;
    }

    private List<LotEventEnvelope> history(UUID lotId) {
        List<LotEventEnvelope> events = load(lotId);
        if (events.isEmpty()) {
            throw new LotNotFoundException(lotId);
        }
        return events;
    }

    private List<LotEventEnvelope> load(UUID lotId) {
        return eventStore.findByAggregateIdOrderBySequenceNumber(lotId).stream().map(StoredEvent::toEnvelope).toList();
    }

    public record Timeline(LotReadModel lot, List<LotEventEnvelope> events) {
    }
}
