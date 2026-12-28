package br.com.agrotrace.compliance.certificate;

import br.com.agrotrace.compliance.rules.RuleResult;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Resultado da avaliação de um lote.
 *
 * @param evaluatedVersion último evento do lote recebido por este serviço no momento da avaliação
 */
public record ComplianceReport(UUID lotId, boolean compliant, long evaluatedVersion, String lastEventHash,
                               Instant evaluatedAt, List<RuleResult> satisfiedRequirements,
                               List<RuleResult> pendingRequirements) {
}
