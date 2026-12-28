package br.com.agrotrace.compliance.rules;

import static br.com.agrotrace.compliance.LotFixtures.ACCESS_KEY;
import static br.com.agrotrace.compliance.LotFixtures.CONSERVATION;
import static br.com.agrotrace.compliance.LotFixtures.CREATED;
import static br.com.agrotrace.compliance.LotFixtures.DAY;
import static br.com.agrotrace.compliance.LotFixtures.HARVEST;
import static br.com.agrotrace.compliance.LotFixtures.INVOICE;
import static br.com.agrotrace.compliance.LotFixtures.LABOR;
import static br.com.agrotrace.compliance.LotFixtures.WASTE;
import static br.com.agrotrace.compliance.LotFixtures.chain;
import static br.com.agrotrace.compliance.LotFixtures.compliantLot;
import static br.com.agrotrace.compliance.LotFixtures.labor;
import static br.com.agrotrace.compliance.LotFixtures.waste;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.LotEventPayload;
import br.com.agrotrace.contracts.NfeStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class EsgRuleEngineTest {

    private static final Map<String, NfeStatus> AUTHORIZED = Map.of(ACCESS_KEY, NfeStatus.AUTHORIZED);

    @Test
    void approvesLotThatMeetsEveryRule() {
        List<RuleResult> results = evaluate(compliantLot(), AUTHORIZED);

        assertThat(results).extracting(RuleResult::rule).containsExactly(EsgRule.values());
        assertThat(results).allMatch(RuleResult::satisfied);
    }

    @ParameterizedTest
    @MethodSource("lotsMissingOneRequirement")
    void reportsExactlyTheMissingRequirement(EsgRule expected, List<LotEventPayload> payloads) {
        assertThat(pending(chain(payloads.toArray(LotEventPayload[]::new)), AUTHORIZED)).containsExactly(expected);
    }

    static Stream<Arguments> lotsMissingOneRequirement() {
        return Stream.of(
                Arguments.of(EsgRule.LABOR_ATTESTATION, List.of(CREATED, CONSERVATION, WASTE, HARVEST, INVOICE)),
                Arguments.of(EsgRule.LABOR_ATTESTATION, withLabor(false, true)),
                Arguments.of(EsgRule.LABOR_ATTESTATION, withLabor(true, false)),
                Arguments.of(EsgRule.WASTE_DISPOSAL, List.of(CREATED, CONSERVATION, LABOR, HARVEST, INVOICE)),
                Arguments.of(EsgRule.WASTE_DISPOSAL,
                        List.of(CREATED, CONSERVATION, WASTE, waste(false), LABOR, HARVEST, INVOICE)),
                Arguments.of(EsgRule.SOIL_CONSERVATION, List.of(CREATED, WASTE, LABOR, HARVEST, INVOICE)),
                Arguments.of(EsgRule.HARVEST_WITH_VALID_NFE, List.of(CREATED, CONSERVATION, WASTE, LABOR)),
                Arguments.of(EsgRule.HARVEST_WITH_VALID_NFE, List.of(CREATED, CONSERVATION, WASTE, LABOR, HARVEST)));
    }

    private static List<LotEventPayload> withLabor(boolean noChildLabor, boolean noSlaveLikeLabor) {
        return List.of(CREATED, CONSERVATION, WASTE, LABOR, labor(noChildLabor, noSlaveLikeLabor, DAY.plusYears(1)),
                HARVEST, INVOICE);
    }

    @Test
    void attestationIsValidThroughItsLastDay() {
        List<LotEventEnvelope> events = chain(CREATED, CONSERVATION, WASTE, labor(true, true, DAY), HARVEST, INVOICE);
        LotDossier dossier = new LotDossier(events, AUTHORIZED);

        assertThat(EsgRuleEngine.evaluate(dossier, DAY)).allMatch(RuleResult::satisfied);
        assertThat(EsgRuleEngine.evaluate(dossier, DAY.plusDays(1))).filteredOn(r -> !r.satisfied())
                .extracting(RuleResult::rule).containsExactly(EsgRule.LABOR_ATTESTATION);
    }

    @Test
    void laterRecordCorrectsIrregularDisposal() {
        assertThat(pending(chain(CREATED, CONSERVATION, waste(false), WASTE, LABOR, HARVEST, INVOICE), AUTHORIZED))
                .isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = NfeStatus.class, names = {"CANCELLED", "DENIED"})
    void rejectsInvoiceThatIsNotAuthorized(NfeStatus status) {
        assertThat(pending(compliantLot(), Map.of(ACCESS_KEY, status))).containsExactly(EsgRule.HARVEST_WITH_VALID_NFE);
    }

    @Test
    void rejectsInvoiceNotYetValidated() {
        assertThat(pending(compliantLot(), Map.of())).containsExactly(EsgRule.HARVEST_WITH_VALID_NFE);
    }

    @Test
    void rejectsBrokenChain() {
        List<LotEventEnvelope> events = compliantLot();
        LotEventEnvelope e = events.get(2);
        events.set(2, new LotEventEnvelope(e.eventId(), e.aggregateId(), e.sequenceNumber(), e.eventType(),
                e.eventVersion(), e.payload(), "intruso", e.occurredAt(), e.previousHash(), e.eventHash()));

        assertThat(pending(events, AUTHORIZED)).containsExactly(EsgRule.HASH_CHAIN_INTEGRITY);
    }

    @Test
    void newLotListsEveryPendingRequirement() {
        assertThat(pending(chain(CREATED), Map.of())).containsExactly(EsgRule.LABOR_ATTESTATION,
                EsgRule.WASTE_DISPOSAL, EsgRule.SOIL_CONSERVATION, EsgRule.HARVEST_WITH_VALID_NFE);
    }

    private static List<RuleResult> evaluate(List<LotEventEnvelope> events, Map<String, NfeStatus> invoices) {
        return EsgRuleEngine.evaluate(new LotDossier(events, invoices), DAY);
    }

    private static List<EsgRule> pending(List<LotEventEnvelope> events, Map<String, NfeStatus> invoices) {
        return evaluate(events, invoices).stream().filter(r -> !r.satisfied()).map(RuleResult::rule).toList();
    }
}
