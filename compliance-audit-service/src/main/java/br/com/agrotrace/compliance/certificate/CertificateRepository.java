package br.com.agrotrace.compliance.certificate;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CertificateRepository extends JpaRepository<Certificate, String> {

    boolean existsByLotIdAndStatus(UUID lotId, Certificate.Status status);
}
