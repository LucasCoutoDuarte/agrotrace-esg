package br.com.agrotrace.fiscal.nfe;

import br.com.agrotrace.contracts.NfeStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Última situação conhecida de uma NF-e. */
@Entity
@Table(name = "nfe_records")
public class NfeRecord {

    @Id
    private String accessKey;
    @Enumerated(EnumType.STRING)
    private NfeStatus status;
    private String protocol;
    @Enumerated(EnumType.STRING)
    private NfeGateway.Source source;
    private Instant validatedAt;

    protected NfeRecord() {
    }

    NfeRecord(NfeAccessKey accessKey, NfeGateway.NfeResult result, Instant validatedAt) {
        this.accessKey = accessKey.value();
        this.status = result.status();
        this.protocol = result.protocol();
        this.source = result.source();
        this.validatedAt = validatedAt;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public NfeStatus getStatus() {
        return status;
    }

    public String getProtocol() {
        return protocol;
    }

    public NfeGateway.Source getSource() {
        return source;
    }

    public Instant getValidatedAt() {
        return validatedAt;
    }
}
