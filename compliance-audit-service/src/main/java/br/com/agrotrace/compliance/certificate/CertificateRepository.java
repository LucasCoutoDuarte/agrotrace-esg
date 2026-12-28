package br.com.agrotrace.compliance.certificate;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CertificateRepository extends JpaRepository<Certificate, String> {

    List<Certificate> findByLotIdOrderByIssuedAtDesc(UUID lotId);

    boolean existsByLotIdAndStatus(UUID lotId, Certificate.Status status);
}
