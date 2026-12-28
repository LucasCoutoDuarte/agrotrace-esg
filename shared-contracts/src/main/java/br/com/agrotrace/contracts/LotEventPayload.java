package br.com.agrotrace.contracts;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Payloads aceitos na trilha de um lote. O nome simples do record é o {@code eventType} no contrato. */
public sealed interface LotEventPayload permits LotCreated, SoilManagementRecorded, ConservationPracticeRecorded,
        WasteDisposalRecorded, LaborComplianceAttested, HarvestRecorded, FiscalInvoiceLinked {

    int EVENT_VERSION = 1;

    Map<String, Class<? extends LotEventPayload>> TYPES = Arrays.stream(LotEventPayload.class.getPermittedSubclasses())
            .<Class<? extends LotEventPayload>>map(type -> type.asSubclass(LotEventPayload.class))
            .collect(Collectors.toUnmodifiableMap(Class::getSimpleName, Function.identity()));

    default String eventType() {
        return getClass().getSimpleName();
    }
}
