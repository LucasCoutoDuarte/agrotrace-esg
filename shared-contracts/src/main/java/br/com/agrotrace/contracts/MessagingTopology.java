package br.com.agrotrace.contracts;

/** Nomes compartilhados entre produtores e consumidores do RabbitMQ. */
public final class MessagingTopology {

    public static final String EXCHANGE = "agrotrace.events";
    public static final String LOT_ROUTING_PREFIX = "lot.";
    public static final String FISCAL_ROUTING_KEY = "fiscal.FiscalInvoiceValidated";

    private MessagingTopology() {
    }
}
