package br.com.agrotrace.compliance.ingestion;

import br.com.agrotrace.contracts.FiscalInvoiceValidated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Grava o efeito do evento e a marca de processado na mesma transação, tornando reentregas inofensivas. */
@Service
public class EventIngestionService {

    private final ProcessedEventRepository processedEvents;
    private final LotEventCopyRepository lotEvents;
    private final InvoiceStatusRepository invoices;
    private final Clock clock;

    public EventIngestionService(ProcessedEventRepository processedEvents, LotEventCopyRepository lotEvents,
                                 InvoiceStatusRepository invoices, Clock clock) {
        this.processedEvents = processedEvents;
        this.lotEvents = lotEvents;
        this.invoices = invoices;
        this.clock = clock;
    }

    @Transactional
    public void ingest(LotEventEnvelope event) {
        requireVersion(event.eventVersion(), LotEventPayload.EVENT_VERSION);
        // Um evento que não pode ser lido ou canonicalizado vai para a dead-letter, sem bloquear as avaliações do lote.
        event.readPayload();
        event.computeHash();
        if (markProcessed(event.eventId(), event.eventType())) {
            lotEvents.save(new LotEventCopy(event));
        }
    }

    @Transactional
    public void ingest(FiscalInvoiceValidated event) {
        requireVersion(event.eventVersion(), FiscalInvoiceValidated.EVENT_VERSION);
        if (markProcessed(event.eventId(), "FiscalInvoiceValidated") && isNewest(event)) {
            invoices.save(new InvoiceStatus(event.accessKey(), event.status(), event.validatedAt()));
        }
    }

    private boolean markProcessed(UUID eventId, String eventType) {
        if (processedEvents.existsById(eventId)) {
            return false;
        }
        processedEvents.save(new ProcessedEvent(eventId, eventType, clock.instant()));
        return true;
    }

    /** A ordem de entrega não é garantida: uma situação antiga não pode sobrescrever a mais recente. */
    private boolean isNewest(FiscalInvoiceValidated event) {
        return invoices.findById(event.accessKey())
                .map(known -> event.validatedAt().isAfter(known.getValidatedAt()))
                .orElse(true);
    }

    private static void requireVersion(int actual, int supported) {
        if (actual != supported) {
            throw new IllegalArgumentException("Versão de evento não suportada: " + actual);
        }
    }
}
