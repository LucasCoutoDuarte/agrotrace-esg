package br.com.agrotrace.compliance.rules;

import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.NfeStatus;
import java.util.List;
import java.util.Map;

/**
 * Tudo o que o motor precisa para decidir.
 *
 * @param events eventos do lote em ordem crescente de sequência
 * @param invoices situação conhecida de cada NF-e vinculada ao lote
 */
public record LotDossier(List<LotEventEnvelope> events, Map<String, NfeStatus> invoices) {
}
