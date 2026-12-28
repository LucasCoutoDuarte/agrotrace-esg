package br.com.agrotrace.compliance.api;

import br.com.agrotrace.compliance.certificate.Certificate;
import br.com.agrotrace.compliance.certificate.ComplianceReport;
import br.com.agrotrace.compliance.certificate.ComplianceService;
import com.fasterxml.jackson.annotation.JsonRawValue;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/compliance")
@Tag(name = "Conformidade", description = "Avaliação ESG e certificados")
public class ComplianceController {

    private final ComplianceService service;

    public ComplianceController(ComplianceService service) {
        this.service = service;
    }

    @PostMapping("/lots/{lotId}/evaluate")
    public ComplianceReport evaluate(@PathVariable UUID lotId) {
        return service.evaluate(lotId);
    }

    @PostMapping("/lots/{lotId}/certificate")
    public ResponseEntity<CertificateResponse> issue(@PathVariable UUID lotId) {
        CertificateResponse certificate = CertificateResponse.of(service.issue(lotId));
        URI location = URI.create("/api/v1/compliance/certificates/" + certificate.certificateCode());
        return ResponseEntity.created(location).body(certificate);
    }

    @GetMapping("/lots/{lotId}/certificates")
    public List<CertificateResponse> findByLot(@PathVariable UUID lotId) {
        return service.findByLot(lotId).stream().map(CertificateResponse::of).toList();
    }

    @GetMapping("/certificates/{certificateCode}")
    public CertificateResponse find(@PathVariable String certificateCode, Principal user) {
        CertificateResponse certificate = CertificateResponse.of(service.find(certificateCode));
        return user == null ? certificate.withoutUsername() : certificate;
    }

    @PostMapping("/certificates/{certificateCode}/revoke")
    public CertificateResponse revoke(@PathVariable String certificateCode, @Valid @RequestBody RevokeRequest request,
            Principal user) {
        return CertificateResponse.of(service.revoke(certificateCode, user.getName(), request.reason()));
    }

    public record RevokeRequest(@NotBlank @Size(max = 500) String reason) {
    }

    public record CertificateResponse(String certificateCode, UUID lotId, Certificate.Status status, Instant issuedAt,
                                      String verificationHash, boolean authentic, Instant revokedAt, String revokedBy,
                                      String revocationReason,
                                      @JsonRawValue @Schema(type = "object") String snapshot) {

        static CertificateResponse of(Certificate c) {
            return new CertificateResponse(c.getCertificateCode(), c.getLotId(), c.getStatus(), c.getIssuedAt(),
                    c.getVerificationHash(), c.isAuthentic(), c.getRevokedAt(), c.getRevokedBy(),
                    c.getRevocationReason(), c.getSnapshot());
        }

        /** A consulta é pública, e o nome de quem revogou também serve para entrar no sistema. */
        CertificateResponse withoutUsername() {
            return new CertificateResponse(certificateCode, lotId, status, issuedAt, verificationHash, authentic,
                    revokedAt, null, revocationReason, snapshot);
        }
    }
}
