package br.com.agrotrace.contracts;

import java.time.Instant;
import java.util.UUID;

/** Evento de integração publicado pelo fiscal-integration-service. */
public record FiscalInvoiceValidated(UUID eventId, int eventVersion, String accessKey, NfeStatus status,
                                     Instant validatedAt) {

    public static final int EVENT_VERSION = 1;
}
