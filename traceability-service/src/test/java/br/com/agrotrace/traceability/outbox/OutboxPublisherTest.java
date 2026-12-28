package br.com.agrotrace.traceability.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.agrotrace.contracts.MessagingTopology;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class OutboxPublisherTest {

    private final OutboxRepository repository = mock(OutboxRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final OutboxPublisher publisher = new OutboxPublisher(repository, rabbit, Clock.systemUTC());
    private final OutboxEvent first = new OutboxEvent(UUID.randomUUID(), "key.a", "{}", Instant.now());
    private final OutboxEvent second = new OutboxEvent(UUID.randomUUID(), "key.b", "{}", Instant.now());

    @BeforeEach
    void pendingEvents() {
        when(repository.findByPublishedAtIsNullOrderById(any())).thenReturn(List.of(first, second));
    }

    @Test
    void marksEventsAsPublishedOnlyAfterBrokerAck() {
        brokerAnswers(true, false);

        publisher.publishPending();

        assertThat(first.getPublishedAt()).isNotNull();
        assertThat(second.getPublishedAt()).isNotNull();
    }

    @Test
    void keepsEventPendingWhenBrokerIsDownAndStopsTheBatch() {
        doThrow(new AmqpConnectException(new IllegalStateException("offline")))
                .when(rabbit).send(any(), any(), any(Message.class), any(CorrelationData.class));

        publisher.publishPending();

        assertStoppedAtFirst();
    }

    @Test
    void keepsEventPendingWhenBrokerNacks() {
        brokerAnswers(false, false);

        publisher.publishPending();

        assertStoppedAtFirst();
    }

    @Test
    void keepsEventPendingWhenNoQueueIsBound() {
        brokerAnswers(true, true);

        publisher.publishPending();

        assertStoppedAtFirst();
        assertThat(first.getLastError()).contains("key.a");
    }

    private void assertStoppedAtFirst() {
        assertThat(first.getPublishedAt()).isNull();
        assertThat(first.getAttempts()).isEqualTo(1);
        assertThat(second.getAttempts()).isZero();
        verify(rabbit, times(1)).send(any(), any(), any(Message.class), any(CorrelationData.class));
    }

    private void brokerAnswers(boolean ack, boolean returned) {
        doAnswer(call -> {
            CorrelationData correlation = call.getArgument(3);
            if (returned) {
                correlation.setReturned(new ReturnedMessage(call.getArgument(2), 312, "NO_ROUTE",
                        call.getArgument(0), call.getArgument(1)));
            }
            correlation.getFuture().complete(new CorrelationData.Confirm(ack, null));
            return null;
        }).when(rabbit).send(eq(MessagingTopology.EXCHANGE), any(), any(Message.class), any(CorrelationData.class));
    }
}
