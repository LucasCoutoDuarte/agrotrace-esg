package br.com.agrotrace.traceability.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.agrotrace.contracts.ChainVerification;
import br.com.agrotrace.contracts.ConservationPracticeRecorded;
import br.com.agrotrace.contracts.FiscalInvoiceLinked;
import br.com.agrotrace.contracts.HarvestRecorded;
import br.com.agrotrace.contracts.LaborComplianceAttested;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import br.com.agrotrace.contracts.SoilManagementRecorded;
import br.com.agrotrace.contracts.WasteDisposalRecorded;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductionLotTest {

    private static final UUID LOT_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 2, 10);
    private static final LotCreated CREATED =
            new LotCreated("Fazenda Boa Vista", "MT-5107925-" + "A1".repeat(16), "Soja", "2025/2026");
    private static final HarvestRecorded HARVEST = new HarvestRecorded(new BigDecimal("48000.500"), DAY);
    private static final FiscalInvoiceLinked INVOICE = new FiscalInvoiceLinked("1".repeat(44));

    @Test
    void replayRebuildsTheSameStateAsTheOriginalLot() {
        ProductionLot original = ProductionLot.replay(LOT_ID, List.of());
        List<LotEventEnvelope> history = recordAll(original, CREATED,
                new SoilManagementRecorded("Correção com calcário", null, DAY),
                new ConservationPracticeRecorded("Plantio direto", new BigDecimal("120.5"), DAY),
                new WasteDisposalRecorded("Embalagens", true, "inpEV", "R-1", DAY),
                new LaborComplianceAttested(true, true, "Auditoria", DAY, DAY.plusYears(1)), HARVEST, INVOICE);

        ProductionLot replayed = ProductionLot.replay(LOT_ID, history);

        assertThat(replayed).usingRecursiveComparison().withEqualsForType(
                (a, b) -> a.compareTo(b) == 0, BigDecimal.class).isEqualTo(original);
        assertThat(replayed.status()).isEqualTo(LotStatus.INVOICED);
        assertThat(replayed.version()).isEqualTo(7);
        assertThat(ChainVerification.verify(history).valid()).isTrue();
    }

    @Test
    void firstEventMustBeLotCreated() {
        assertRejected(ProductionLot.replay(LOT_ID, List.of()), HARVEST);
    }

    @Test
    void rejectsSecondCreationAndInvoiceBeforeHarvest() {
        ProductionLot lot = lotWith(CREATED);
        assertRejected(lot, CREATED);
        assertRejected(lot, INVOICE);
    }

    @Test
    void rejectsFieldWorkAndSecondHarvestAfterHarvest() {
        ProductionLot lot = lotWith(CREATED, HARVEST);
        assertRejected(lot, HARVEST);
        assertRejected(lot, new SoilManagementRecorded("Aração", null, DAY));
        assertRejected(lot, new ConservationPracticeRecorded("Terraceamento", BigDecimal.ONE, DAY));
    }

    @Test
    void rejectsAttestationThatExpiresBeforeItWasIssued() {
        assertRejected(lotWith(CREATED), new LaborComplianceAttested(true, true, "Auditoria", DAY, DAY.minusDays(1)));
    }

    @Test
    void acceptsReplacementInvoice() {
        ProductionLot lot = lotWith(CREATED, HARVEST, INVOICE, new FiscalInvoiceLinked("2".repeat(44)));
        assertThat(lot.invoiceAccessKey()).isEqualTo("2".repeat(44));
    }

    private static void assertRejected(ProductionLot lot, LotEventPayload payload) {
        long version = lot.version();
        assertThatThrownBy(() -> lot.record(payload, "operador", Instant.now()))
                .isInstanceOf(DomainRuleViolationException.class);
        assertThat(lot.version()).isEqualTo(version);
    }

    private static ProductionLot lotWith(LotEventPayload... payloads) {
        ProductionLot lot = ProductionLot.replay(LOT_ID, List.of());
        recordAll(lot, payloads);
        return lot;
    }

    private static List<LotEventEnvelope> recordAll(ProductionLot lot, LotEventPayload... payloads) {
        List<LotEventEnvelope> events = new ArrayList<>();
        for (LotEventPayload payload : payloads) {
            events.add(lot.record(payload, "operador", Instant.now()));
        }
        return events;
    }
}
