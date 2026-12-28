package br.com.agrotrace.compliance;

import br.com.agrotrace.contracts.ConservationPracticeRecorded;
import br.com.agrotrace.contracts.FiscalInvoiceLinked;
import br.com.agrotrace.contracts.HarvestRecorded;
import br.com.agrotrace.contracts.LaborComplianceAttested;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import br.com.agrotrace.contracts.WasteDisposalRecorded;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class LotFixtures {

    public static final LocalDate DAY = LocalDate.of(2026, 2, 10);
    public static final String ACCESS_KEY = "51260211222333000181550010000012311123456783";
    public static final LotCreated CREATED =
            new LotCreated("Fazenda Boa Vista", "MT-5107925-" + "A1".repeat(16), "Soja", "2025/2026");
    public static final ConservationPracticeRecorded CONSERVATION =
            new ConservationPracticeRecorded("Plantio direto", new BigDecimal("120.5"), DAY);
    public static final WasteDisposalRecorded WASTE = waste(true);
    public static final LaborComplianceAttested LABOR = labor(true, true, LocalDate.of(2999, 12, 31));
    public static final HarvestRecorded HARVEST = new HarvestRecorded(new BigDecimal("48000.5"), DAY);
    public static final FiscalInvoiceLinked INVOICE = new FiscalInvoiceLinked(ACCESS_KEY);

    private LotFixtures() {
    }

    public static WasteDisposalRecorded waste(boolean segregated) {
        return new WasteDisposalRecorded("Embalagens de defensivos", segregated, "inpEV", "R-1", DAY);
    }

    public static LaborComplianceAttested labor(boolean noChildLabor, boolean noSlaveLikeLabor, LocalDate validUntil) {
        return new LaborComplianceAttested(noChildLabor, noSlaveLikeLabor, "Auditoria independente", DAY, validUntil);
    }

    public static List<LotEventEnvelope> chain(LotEventPayload... payloads) {
        UUID lotId = UUID.randomUUID();
        List<LotEventEnvelope> events = new ArrayList<>();
        String previous = LotEventEnvelope.GENESIS_HASH;
        for (LotEventPayload payload : payloads) {
            LotEventEnvelope event = LotEventEnvelope.seal(UUID.randomUUID(), lotId, events.size() + 1, payload, "ana",
                    Instant.now(), previous);
            events.add(event);
            previous = event.eventHash();
        }
        return events;
    }

    public static List<LotEventEnvelope> compliantLot() {
        return chain(CREATED, CONSERVATION, WASTE, LABOR, HARVEST, INVOICE);
    }
}
