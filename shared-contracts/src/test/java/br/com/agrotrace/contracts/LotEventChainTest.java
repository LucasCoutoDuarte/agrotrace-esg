package br.com.agrotrace.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LotEventChainTest {

    private static final UUID LOT = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void wireNamesAreStable() {
        assertThat(LotEventPayload.TYPES.keySet()).containsExactlyInAnyOrder("LotCreated", "SoilManagementRecorded",
                "ConservationPracticeRecorded", "WasteDisposalRecorded", "LaborComplianceAttested", "HarvestRecorded",
                "FiscalInvoiceLinked");
    }

    @Test
    void canonicalJsonIgnoresKeyOrderWhitespaceAndNumberFormatting() {
        assertThat(ContractJson.canonicalize("{\"b\": 1.50, \"a\": {\"d\":1e3,\"c\":null}}"))
                .isEqualTo("{\"a\":{\"c\":null,\"d\":1000},\"b\":1.5}");
    }

    @Test
    void rejectsNumbersThatWouldExpandToHugeText() {
        for (String number : new String[] {"1e999999999", "1e-999999999"}) {
            assertThatThrownBy(() -> ContractJson.canonicalize("{\"a\":" + number + "}"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsTextThatJsonbCannotStore() {
        assertThatThrownBy(() -> ContractJson.canonicalize("{\"a\":\"x\\u0000\"}"))
                .isInstanceOf(UnstorableTextException.class);
        assertThatThrownBy(() -> ContractJson.canonicalize("{\"a\":\"\\ud800\"}"))
                .isInstanceOf(UnstorableTextException.class);
    }

    @Test
    void envelopeSurvivesJsonRoundTripWithSameHash() {
        LotEventEnvelope original = chain().get(1);

        LotEventEnvelope received = ContractJson.read(ContractJson.canonical(original), LotEventEnvelope.class);

        assertThat(received).isEqualTo(original);
        assertThat(received.computeHash()).isEqualTo(original.eventHash());
        assertThat(received.readPayload()).isInstanceOf(HarvestRecorded.class);
    }

    @Test
    void acceptsIntactChain() {
        assertThat(ChainVerification.verify(chain())).isEqualTo(new ChainVerification(true, 3, null, null));
    }

    @Test
    void detectsTamperingOfAnyHashedField() {
        LotEventEnvelope e = chain().get(1);
        List<LotEventEnvelope> tampered = List.of(
                copy(e, e.payload().replace("1200.5", "9999"), e.actorId(), e.occurredAt(), e.eventHash()),
                copy(e, e.payload(), "outro", e.occurredAt(), e.eventHash()),
                copy(e, e.payload(), e.actorId(), e.occurredAt().plusSeconds(1), e.eventHash()));

        for (LotEventEnvelope candidate : tampered) {
            List<LotEventEnvelope> events = chain();
            events.set(1, candidate);
            assertThat(ChainVerification.verify(events).firstInvalidSequence()).isEqualTo(2L);
        }
    }

    @Test
    void detectsRehashedEventBecauseNextLinkBreaks() {
        List<LotEventEnvelope> events = chain();
        LotEventEnvelope e = events.get(1);
        LotEventEnvelope forged = copy(e, e.payload(), "outro", e.occurredAt(), null);
        events.set(1, copy(e, e.payload(), "outro", e.occurredAt(), forged.computeHash()));

        assertThat(ChainVerification.verify(events).firstInvalidSequence()).isEqualTo(3L);
    }

    @Test
    void detectsRemovedEvent() {
        List<LotEventEnvelope> events = chain();
        events.remove(1);

        assertThat(ChainVerification.verify(events).firstInvalidSequence()).isEqualTo(2L);
    }

    private static List<LotEventEnvelope> chain() {
        List<LotEventPayload> payloads = List.of(
                new LotCreated("Fazenda Boa Vista", "MT-5107925-" + "A1".repeat(16), "Soja", "2025/2026"),
                new HarvestRecorded(new BigDecimal("1200.50"), LocalDate.of(2026, 2, 10)),
                new FiscalInvoiceLinked("1".repeat(44)));
        List<LotEventEnvelope> events = new ArrayList<>();
        String previous = LotEventEnvelope.GENESIS_HASH;
        for (LotEventPayload payload : payloads) {
            LotEventEnvelope event = LotEventEnvelope.seal(new UUID(0, events.size() + 10), LOT, events.size() + 1,
                    payload, "operador-1", Instant.parse("2026-02-10T12:00:00.123456789Z"), previous);
            events.add(event);
            previous = event.eventHash();
        }
        return events;
    }

    private static LotEventEnvelope copy(LotEventEnvelope e, String payload, String actor, Instant at, String hash) {
        return new LotEventEnvelope(e.eventId(), e.aggregateId(), e.sequenceNumber(), e.eventType(), e.eventVersion(),
                payload, actor, at, e.previousHash(), hash);
    }
}
