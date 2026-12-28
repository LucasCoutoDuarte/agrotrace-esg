package br.com.agrotrace.compliance.ingestion;

import br.com.agrotrace.contracts.MessagingTopology;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MessagingConfig {

    static final String LOT_QUEUE = "compliance.lot-events";
    static final String FISCAL_QUEUE = "compliance.fiscal-events";
    private static final String DEAD_LETTER = "compliance.dead-letter";

    @Bean
    Declarables topology() {
        TopicExchange events = new TopicExchange(MessagingTopology.EXCHANGE);
        FanoutExchange deadLetterExchange = new FanoutExchange(DEAD_LETTER);
        Queue lotQueue = QueueBuilder.durable(LOT_QUEUE).deadLetterExchange(DEAD_LETTER).build();
        Queue fiscalQueue = QueueBuilder.durable(FISCAL_QUEUE).deadLetterExchange(DEAD_LETTER).build();
        Queue deadLetterQueue = QueueBuilder.durable(DEAD_LETTER).build();
        return new Declarables(events, deadLetterExchange, lotQueue, fiscalQueue, deadLetterQueue,
                BindingBuilder.bind(lotQueue).to(events).with(MessagingTopology.LOT_ROUTING_PREFIX + "#"),
                BindingBuilder.bind(fiscalQueue).to(events).with(MessagingTopology.FISCAL_ROUTING_KEY),
                BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange));
    }
}
