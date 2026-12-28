package br.com.agrotrace.compliance.certificate;

import br.com.agrotrace.compliance.ingestion.InvoiceStatus;
import br.com.agrotrace.compliance.ingestion.InvoiceStatusRepository;
import br.com.agrotrace.compliance.ingestion.LotEventCopy;
import br.com.agrotrace.compliance.ingestion.LotEventCopyRepository;
import br.com.agrotrace.compliance.rules.EsgRuleEngine;
import br.com.agrotrace.compliance.rules.LotDossier;
import br.com.agrotrace.compliance.rules.RuleResult;
import br.com.agrotrace.contracts.ContractJson;
import br.com.agrotrace.contracts.FiscalInvoiceLinked;
import br.com.agrotrace.contracts.LotCreated;
import br.com.agrotrace.contracts.LotEventEnvelope;
import br.com.agrotrace.contracts.NfeStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComplianceService {

    private final LotEventCopyRepository lotEvents;
    private final InvoiceStatusRepository invoices;
    private final CertificateRepository certificates;
    private final Clock clock;

    public ComplianceService(LotEventCopyRepository lotEvents, InvoiceStatusRepository invoices,
                             CertificateRepository certificates, Clock clock) {
        this.lotEvents = lotEvents;
        this.invoices = invoices;
        this.certificates = certificates;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ComplianceReport evaluate(UUID lotId) {
        return evaluate(lotId, load(lotId));
    }

    @Transactional
    public Certificate issue(UUID lotId) {
        List<LotEventEnvelope> events = load(lotId);
        ComplianceReport report = evaluate(lotId, events);
        if (!report.compliant()) {
            throw new NonCompliantLotException(report);
        }
        if (certificates.existsByLotIdAndStatus(lotId, Certificate.Status.ACTIVE)) {
            throw activeCertificateExists();
        }
        String code = "AGT-%d-%s".formatted(report.evaluatedAt().atZone(ZoneOffset.UTC).getYear(),
                UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        LotCreated lot = (LotCreated) events.getFirst().readPayload();
        String snapshot = ContractJson.canonical(new CertificateSnapshot(code, lot, report));
        try {
            return certificates.saveAndFlush(new Certificate(code, lotId, report.evaluatedAt(), snapshot));
        } catch (DataIntegrityViolationException e) {
            throw activeCertificateExists();
        }
    }

    @Transactional(readOnly = true)
    public Certificate find(String certificateCode) {
        return certificates.findById(certificateCode)
                .orElseThrow(() -> new ResourceNotFoundException("Certificado não encontrado: " + certificateCode));
    }

    @Transactional(readOnly = true)
    public List<Certificate> findByLot(UUID lotId) {
        return certificates.findByLotIdOrderByIssuedAtDesc(lotId);
    }

    @Transactional
    public Certificate revoke(String certificateCode, String actorId, String reason) {
        Certificate certificate = find(certificateCode);
        certificate.revoke(actorId, reason, now());
        return certificate;
    }

    private ComplianceReport evaluate(UUID lotId, List<LotEventEnvelope> events) {
        Instant now = now();
        List<RuleResult> results = EsgRuleEngine.evaluate(new LotDossier(events, invoicesOf(events)),
                LocalDate.ofInstant(now, ZoneOffset.UTC));
        Map<Boolean, List<RuleResult>> bySatisfied =
                results.stream().collect(Collectors.partitioningBy(RuleResult::satisfied));
        LotEventEnvelope last = events.getLast();
        return new ComplianceReport(lotId, bySatisfied.get(false).isEmpty(), last.sequenceNumber(), last.eventHash(),
                now, bySatisfied.get(true), bySatisfied.get(false));
    }

    private Map<String, NfeStatus> invoicesOf(List<LotEventEnvelope> events) {
        List<String> accessKeys = events.stream().map(LotEventEnvelope::readPayload)
                .filter(FiscalInvoiceLinked.class::isInstance)
                .map(payload -> ((FiscalInvoiceLinked) payload).accessKey()).distinct().toList();
        return invoices.findAllById(accessKeys).stream()
                .collect(Collectors.toMap(InvoiceStatus::getAccessKey, InvoiceStatus::getStatus));
    }

    private List<LotEventEnvelope> load(UUID lotId) {
        List<LotEventEnvelope> events = lotEvents.findByLotIdOrderBySequenceNumber(lotId).stream()
                .map(LotEventCopy::toEnvelope).toList();
        if (events.isEmpty()) {
            throw new ResourceNotFoundException("Nenhum evento recebido para o lote " + lotId);
        }
        return events;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static CertificateConflictException activeCertificateExists() {
        return new CertificateConflictException("O lote já possui um certificado ativo");
    }
}
