package br.com.agrotrace.compliance.ingestion;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LotEventCopyRepository extends JpaRepository<LotEventCopy, UUID> {

    List<LotEventCopy> findByLotIdOrderBySequenceNumber(UUID lotId);
}
