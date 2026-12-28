package br.com.agrotrace.traceability.outbox;

import br.com.agrotrace.contracts.MessagingTopology;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Envia os eventos pendentes ao RabbitMQ e só os marca como publicados após a confirmação do broker. */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final Limit BATCH = Limit.of(50);
    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final OutboxRepository outbox;
    private final RabbitTemplate rabbitTemplate;
    private final Clock clock;

    public OutboxPublisher(OutboxRepository outbox, RabbitTemplate rabbitTemplate, Clock clock) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
        this.clock = clock;
    }

    /** Interrompe o lote na primeira falha: o evento continua pendente e a ordem de envio é mantida. */
    @Scheduled(fixedDelayString = "${agrotrace.outbox.poll-interval}")
    @Transactional
    public void publishPending() {
        for (OutboxEvent event : outbox.findByPublishedAtIsNullOrderById(BATCH)) {
            try {
                send(event);
                event.markPublished(clock.instant());
            } catch (AmqpException e) {
                event.markFailed(String.valueOf(e.getMessage()));
                log.warn("Evento {} continua pendente no outbox: {}", event.getEventId(), e.getMessage());
                return;
            }
        }
    }

    private void send(OutboxEvent event) {
        Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(event.getEventId().toString())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        CorrelationData correlation = new CorrelationData(event.getEventId().toString());
        rabbitTemplate.send(MessagingTopology.EXCHANGE, event.getRoutingKey(), message, correlation);
        CorrelationData.Confirm confirm = await(correlation);
        if (!confirm.isAck()) {
            throw new AmqpException("Broker recusou a mensagem: " + confirm.getReason());
        }
        // Sem fila vinculada o broker confirma (ack) e descarta a mensagem; o retorno é o único sinal da perda.
        if (correlation.getReturned() != null) {
            throw new AmqpException("Nenhuma fila vinculada para " + event.getRoutingKey());
        }
    }

    private static CorrelationData.Confirm await(CorrelationData correlation) {
        try {
            return correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Interrompido aguardando confirmação do broker", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("Broker não confirmou a mensagem", e);
        }
    }
}
