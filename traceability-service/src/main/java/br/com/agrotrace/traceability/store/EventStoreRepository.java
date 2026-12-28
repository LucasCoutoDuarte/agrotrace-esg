package br.com.agrotrace.traceability.store;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Expõe somente inserção e leitura: o event store é append-only. */
public interface EventStoreRepository extends Repository<StoredEvent, UUID> {

    StoredEvent saveAndFlush(StoredEvent event);

    List<StoredEvent> findByAggregateIdOrderBySequenceNumber(UUID aggregateId);
}
