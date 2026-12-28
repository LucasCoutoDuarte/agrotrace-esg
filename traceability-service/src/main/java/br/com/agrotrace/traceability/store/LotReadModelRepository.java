package br.com.agrotrace.traceability.store;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LotReadModelRepository extends JpaRepository<LotReadModel, UUID> {
}
