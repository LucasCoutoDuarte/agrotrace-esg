package br.com.agrotrace.fiscal.nfe;

import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.FiscalInvoiceValidated;
import br.com.agrotrace.contracts.MessagingTopology;
import br.com.agrotrace.fiscal.outbox.OutboxEvent;
import br.com.agrotrace.fiscal.outbox.OutboxRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class NfeValidationService {

    private final NfeGateway gateway;
    private final NfeRecordRepository records;
    private final OutboxRepository outbox;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public NfeValidationService(NfeGateway gateway, NfeRecordRepository records, OutboxRepository outbox,
                                TransactionTemplate transaction, Clock clock) {
        this.gateway = gateway;
        this.records = records;
        this.outbox = outbox;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** A consulta externa fica fora da transação para não prender uma conexão do banco enquanto espera a rede. */
    public NfeRecord validate(NfeAccessKey accessKey) {
        NfeGateway.NfeResult result = gateway.query(accessKey);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        FiscalInvoiceValidated event = new FiscalInvoiceValidated(UUID.randomUUID(),
                FiscalInvoiceValidated.EVENT_VERSION, accessKey.value(), result.status(), now);
        return transaction.execute(tx -> {
            outbox.save(new OutboxEvent(event.eventId(), MessagingTopology.FISCAL_ROUTING_KEY,
                    ContractJson.canonical(event), now));
            return records.save(new NfeRecord(accessKey, result, now));
        });
    }

    public NfeRecord find(NfeAccessKey accessKey) {
        return records.findById(accessKey.value()).orElseThrow(() -> new NfeNotFoundException(accessKey.value()));
    }
}
