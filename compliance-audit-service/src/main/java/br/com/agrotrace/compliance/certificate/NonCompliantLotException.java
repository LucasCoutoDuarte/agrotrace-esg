package br.com.agrotrace.compliance.certificate;

public class NonCompliantLotException extends RuntimeException {

    private final transient ComplianceReport report;

    public NonCompliantLotException(ComplianceReport report) {
        super("O lote não atende a todos os requisitos ESG");
        this.report = report;
    }

    public ComplianceReport report() {
        return report;
    }
}
