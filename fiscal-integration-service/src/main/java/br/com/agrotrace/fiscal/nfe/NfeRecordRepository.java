package br.com.agrotrace.fiscal.nfe;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NfeRecordRepository extends JpaRepository<NfeRecord, String> {
}
