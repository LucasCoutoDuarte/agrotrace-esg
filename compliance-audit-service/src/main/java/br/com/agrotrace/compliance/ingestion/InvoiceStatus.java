package br.com.agrotrace.compliance.ingestion;

import br.com.agrotrace.contracts.NfeStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "invoice_status")
public class InvoiceStatus {

    @Id
    private String accessKey;
    @Enumerated(EnumType.STRING)
    private NfeStatus status;
    private Instant validatedAt;

    protected InvoiceStatus() {
    }

    InvoiceStatus(String accessKey, NfeStatus status, Instant validatedAt) {
        this.accessKey = accessKey;
        this.status = status;
        this.validatedAt = validatedAt;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public NfeStatus getStatus() {
        return status;
    }

    Instant getValidatedAt() {
        return validatedAt;
    }
}
