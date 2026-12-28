package br.com.agrotrace.compliance.certificate;

import br.com.agrotrace.contracts.LotCreated;

/** Conteúdo coberto pelo {@code verification_hash} do certificado. */
public record CertificateSnapshot(String certificateCode, LotCreated lot, ComplianceReport report) {
}
