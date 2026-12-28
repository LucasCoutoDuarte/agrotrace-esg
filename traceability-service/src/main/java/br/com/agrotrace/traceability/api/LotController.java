package br.com.agrotrace.traceability.api;

import br.com.agrotrace.contracts.ChainVerification;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.traceability.store.LotReadModel;
import br.com.agrotrace.traceability.store.LotService;
import com.fasterxml.jackson.annotation.JsonRawValue;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lots")
@Tag(name = "Lotes", description = "Trilha auditável do lote de produção")
public class LotController {

    private final LotService lots;
    private final EventPayloadReader payloadReader;

    public LotController(LotService lots, EventPayloadReader payloadReader) {
        this.lots = lots;
        this.payloadReader = payloadReader;
    }

    @GetMapping
    public List<LotReadModel> recent() {
        return lots.recent();
    }

    @PostMapping
    public ResponseEntity<EventReceipt> create(@Valid @RequestBody CreateLotRequest request) {
        EventReceipt receipt = EventReceipt.of(lots.create(request.lot(), request.actorId()));
        return ResponseEntity.created(URI.create("/api/v1/lots/" + receipt.lotId() + "/timeline")).body(receipt);
    }

    @PostMapping("/{lotId}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventReceipt record(@PathVariable UUID lotId, @Valid @RequestBody RecordEventRequest request) {
        return EventReceipt.of(lots.record(lotId, payloadReader.read(request.eventType(), request.payload()),
                request.actorId(), request.expectedVersion()));
    }

    @GetMapping("/{lotId}/timeline")
    public TimelineResponse timeline(@PathVariable UUID lotId) {
        LotService.Timeline timeline = lots.timeline(lotId);
        return new TimelineResponse(timeline.lot(), timeline.events().stream().map(TimelineEvent::of).toList());
    }

    @GetMapping("/{lotId}/verify-integrity")
    public ChainVerification verifyIntegrity(@PathVariable UUID lotId) {
        return lots.verifyIntegrity(lotId);
    }

    public record CreateLotRequest(@NotBlank @Size(max = 100) String actorId, @NotNull @Valid LotCreated lot) {
    }

    public record RecordEventRequest(
            @NotBlank @Size(max = 100) String actorId,
            @NotBlank @Schema(example = "HarvestRecorded") String eventType,
            @Schema(description = "Versão do lote conhecida pelo cliente; se divergir da atual, a resposta é 409")
            Long expectedVersion,
            @NotNull @Schema(type = "object", example = "{\"quantityKg\": 48000, \"harvestedOn\": \"2026-02-10\"}")
            JsonNode payload) {
    }

    public record EventReceipt(UUID lotId, UUID eventId, String eventType, long version, String eventHash) {

        static EventReceipt of(LotEventEnvelope event) {
            return new EventReceipt(event.aggregateId(), event.eventId(), event.eventType(), event.sequenceNumber(),
                    event.eventHash());
        }
    }

    public record TimelineResponse(LotReadModel lot, List<TimelineEvent> events) {
    }

    public record TimelineEvent(UUID eventId, long sequenceNumber, String eventType, int eventVersion,
                                @JsonRawValue @Schema(type = "object") String payload, String actorId,
                                Instant occurredAt, String previousHash, String eventHash) {

        static TimelineEvent of(LotEventEnvelope e) {
            return new TimelineEvent(e.eventId(), e.sequenceNumber(), e.eventType(), e.eventVersion(), e.payload(),
                    e.actorId(), e.occurredAt(), e.previousHash(), e.eventHash());
        }
    }
}
