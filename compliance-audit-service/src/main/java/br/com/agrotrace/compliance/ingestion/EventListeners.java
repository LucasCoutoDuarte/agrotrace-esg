package br.com.agrotrace.compliance.ingestion;

import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.FiscalInvoiceValidated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Mensagens que falham em todas as tentativas vão para a fila {@code compliance.dead-letter}. */
@Component
public class EventListeners {

    private final EventIngestionService ingestion;

    public EventListeners(EventIngestionService ingestion) {
        this.ingestion = ingestion;
    }

    @RabbitListener(queues = MessagingConfig.LOT_QUEUE)
    public void onLotEvent(Message message) {
        ingestion.ingest(read(message, LotEventEnvelope.class));
    }

    @RabbitListener(queues = MessagingConfig.FISCAL_QUEUE)
    public void onFiscalEvent(Message message) {
        ingestion.ingest(read(message, FiscalInvoiceValidated.class));
    }

    private static <T> T read(Message message, Class<T> type) {
        return ContractJson.read(new String(message.getBody(), StandardCharsets.UTF_8), type);
    }
}
