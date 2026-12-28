package br.com.agrotrace.compliance.certificate;

import br.com.agrotrace.contracts.LotEventEnvelope;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "certificates")
public class Certificate {

    public enum Status {
        ACTIVE,
        REVOKED
    }

    @Id
    private String certificateCode;
    private UUID lotId;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant issuedAt;
    private String snapshot;
    private String verificationHash;
    private Instant revokedAt;
    private String revokedBy;
    private String revocationReason;
    @Version
    private Long lockVersion;

    protected Certificate() {
    }

    Certificate(String certificateCode, UUID lotId, Instant issuedAt, String snapshot) {
        this.certificateCode = certificateCode;
        this.lotId = lotId;
        this.status = Status.ACTIVE;
        this.issuedAt = issuedAt;
        this.snapshot = snapshot;
        this.verificationHash = LotEventEnvelope.sha256(snapshot);
    }

    void revoke(String actorId, String reason, Instant when) {
        if (status == Status.REVOKED) {
            throw new CertificateConflictException("O certificado já foi revogado");
        }
        status = Status.REVOKED;
        revokedAt = when;
        revokedBy = actorId;
        revocationReason = reason;
    }

    /** Falso quando o snapshot gravado não corresponde mais ao hash emitido. */
    public boolean isAuthentic() {
        return LotEventEnvelope.sha256(snapshot).equals(verificationHash);
    }

    public String getCertificateCode() {
        return certificateCode;
    }

    public UUID getLotId() {
        return lotId;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public String getSnapshot() {
        return snapshot;
    }

    public String getVerificationHash() {
        return verificationHash;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public String getRevokedBy() {
        return revokedBy;
    }

    public String getRevocationReason() {
        return revocationReason;
    }
}
