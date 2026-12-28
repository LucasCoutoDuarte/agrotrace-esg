package br.com.agrotrace.compliance.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceStatusRepository extends JpaRepository<InvoiceStatus, String> {
}
