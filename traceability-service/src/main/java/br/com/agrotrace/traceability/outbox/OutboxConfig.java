package br.com.agrotrace.traceability.outbox;

import br.com.agrotrace.contracts.MessagingTopology;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
public class OutboxConfig {

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(MessagingTopology.EXCHANGE);
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnBooleanProperty("agrotrace.outbox.enabled")
    static class SchedulingConfig {
    }
}
