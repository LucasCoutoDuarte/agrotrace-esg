package br.com.agrotrace.compliance.rules;

import br.com.agrotrace.contracts.ChainVerification;
import br.com.agrotrace.contracts.ConservationPracticeRecorded;
import br.com.agrotrace.contracts.FiscalInvoiceLinked;
import br.com.agrotrace.contracts.HarvestRecorded;
import br.com.agrotrace.contracts.LaborComplianceAttested;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import br.com.agrotrace.contracts.NfeStatus;
import br.com.agrotrace.contracts.WasteDisposalRecorded;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Regras ESG como função pura: o mesmo dossiê na mesma data sempre produz o mesmo resultado. */
public final class EsgRuleEngine {

    private EsgRuleEngine() {
    }

    public static List<RuleResult> evaluate(LotDossier dossier, LocalDate today) {
        List<LotEventPayload> payloads = dossier.events().stream().map(LotEventEnvelope::readPayload).toList();
        return List.of(
                hashChain(dossier.events()),
                laborAttestation(payloads, today),
                wasteDisposal(payloads),
                soilConservation(payloads),
                harvestWithValidInvoice(payloads, dossier.invoices()));
    }

    private static RuleResult hashChain(List<LotEventEnvelope> events) {
        ChainVerification chain = ChainVerification.verify(events);
        return chain.valid()
                ? satisfied(EsgRule.HASH_CHAIN_INTEGRITY, "Cadeia íntegra com " + events.size() + " eventos")
                : pending(EsgRule.HASH_CHAIN_INTEGRITY,
                        "Cadeia inválida na sequência " + chain.firstInvalidSequence() + ": " + chain.reason());
    }

    /** Vale o atestado mais recente: um atestado negativo posterior invalida o anterior. */
    private static RuleResult laborAttestation(List<LotEventPayload> payloads, LocalDate today) {
        LaborComplianceAttested latest = latest(payloads, LaborComplianceAttested.class);
        if (latest == null) {
            return pending(EsgRule.LABOR_ATTESTATION, "Nenhum atestado trabalhista registrado");
        }
        if (!latest.noChildLabor() || !latest.noSlaveLikeLabor()) {
            return pending(EsgRule.LABOR_ATTESTATION,
                    "O atestado mais recente não confirma ausência de trabalho infantil e análogo à escravidão");
        }
        if (latest.validUntil().isBefore(today)) {
            return pending(EsgRule.LABOR_ATTESTATION, "Atestado trabalhista vencido em " + latest.validUntil());
        }
        return satisfied(EsgRule.LABOR_ATTESTATION, "Atestado válido até " + latest.validUntil());
    }

    /** Para cada tipo de resíduo vale o registro mais recente, o que permite corrigir uma destinação irregular. */
    private static RuleResult wasteDisposal(List<LotEventPayload> payloads) {
        Map<String, Boolean> segregatedByType = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (LotEventPayload payload : payloads) {
            if (payload instanceof WasteDisposalRecorded waste) {
                segregatedByType.put(waste.wasteType(), waste.segregated());
            }
        }
        if (segregatedByType.isEmpty()) {
            return pending(EsgRule.WASTE_DISPOSAL, "Nenhuma destinação de resíduos registrada");
        }
        List<String> irregular = segregatedByType.entrySet().stream()
                .filter(entry -> !entry.getValue()).map(Map.Entry::getKey).toList();
        return irregular.isEmpty()
                ? satisfied(EsgRule.WASTE_DISPOSAL, "Resíduos separados e destinados: "
                        + String.join(", ", segregatedByType.keySet()))
                : pending(EsgRule.WASTE_DISPOSAL, "Resíduos sem separação: " + String.join(", ", irregular));
    }

    private static RuleResult soilConservation(List<LotEventPayload> payloads) {
        ConservationPracticeRecorded practice = latest(payloads, ConservationPracticeRecorded.class);
        return practice == null
                ? pending(EsgRule.SOIL_CONSERVATION, "Nenhuma prática conservacionista de solo registrada")
                : satisfied(EsgRule.SOIL_CONSERVATION, "Prática registrada: " + practice.practice());
    }

    private static RuleResult harvestWithValidInvoice(List<LotEventPayload> payloads, Map<String, NfeStatus> invoices) {
        if (latest(payloads, HarvestRecorded.class) == null) {
            return pending(EsgRule.HARVEST_WITH_VALID_NFE, "Colheita não registrada");
        }
        FiscalInvoiceLinked invoice = latest(payloads, FiscalInvoiceLinked.class);
        if (invoice == null) {
            return pending(EsgRule.HARVEST_WITH_VALID_NFE, "Colheita sem NF-e vinculada");
        }
        NfeStatus status = invoices.get(invoice.accessKey());
        if (status == null) {
            return pending(EsgRule.HARVEST_WITH_VALID_NFE, "NF-e " + invoice.accessKey() + " ainda não validada");
        }
        return switch (status) {
            case AUTHORIZED -> satisfied(EsgRule.HARVEST_WITH_VALID_NFE, "NF-e " + invoice.accessKey() + " autorizada");
            case CANCELLED -> pending(EsgRule.HARVEST_WITH_VALID_NFE, "NF-e " + invoice.accessKey() + " cancelada");
            case DENIED -> pending(EsgRule.HARVEST_WITH_VALID_NFE, "NF-e " + invoice.accessKey() + " denegada");
        };
    }

    private static <T extends LotEventPayload> T latest(List<LotEventPayload> payloads, Class<T> type) {
        return payloads.stream().filter(type::isInstance).map(type::cast).reduce((first, second) -> second).orElse(null);
    }

    private static RuleResult satisfied(EsgRule rule, String detail) {
        return new RuleResult(rule, true, detail);
    }

    private static RuleResult pending(EsgRule rule, String detail) {
        return new RuleResult(rule, false, detail);
    }
}
