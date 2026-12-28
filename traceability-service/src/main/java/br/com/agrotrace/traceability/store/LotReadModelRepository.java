package br.com.agrotrace.traceability.store;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LotReadModelRepository extends JpaRepository<LotReadModel, UUID> {

    List<LotReadModel> findAllByOrderByUpdatedAtDesc(Limit limit);
}
