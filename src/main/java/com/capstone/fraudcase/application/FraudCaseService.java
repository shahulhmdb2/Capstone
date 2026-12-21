package com.capstone.fraudcase.application;

import com.capstone.fraudcase.agent.RuleEvaluator;
import com.capstone.fraudcase.api.dto.CaseIntakeRequest;
import com.capstone.fraudcase.api.dto.Requests.ReviewRequest;
import com.capstone.fraudcase.application.CaseExceptions.*;
import com.capstone.fraudcase.config.CapstoneProperties;
import com.capstone.fraudcase.domain.CaseState;
import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseContext.ClaimFacts;
import com.capstone.fraudcase.domain.FraudCaseContext.TransactionFact;
import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.domain.InvestigationEvidence;
import com.capstone.fraudcase.domain.Enums.*;
import com.capstone.fraudcase.persistence.*;
import com.capstone.fraudcase.tools.ToolResults.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Year;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Orchestrates intake, analysis (mode-selected processor), persistence,
 * state transitions and human review. The model never owns state changes.
 */
@Service
public class FraudCaseService {

    private static final Logger log = LoggerFactory.getLogger(FraudCaseService.class);
    private static final AtomicLong CASE_SEQ = new AtomicLong(40);

    private final FraudCaseRepository caseRepo;
    private final TransactionClaimRepository claimRepo;
    private final EvidenceItemRepository evidenceRepo;
    private final RecommendationRepository recRepo;
    private final PolicyCitationRepository citationRepo;
    private final ToolTraceRepository traceRepo;
    private final HumanReviewRepository reviewRepo;
    private final AuditService auditService;
    private final CaseMemoryService memoryService;
    private final RecommendationValidator validator;
    private final CapstoneProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<ProcessingMode, FraudCaseProcessor> processors;

    public FraudCaseService(FraudCaseRepository caseRepo, TransactionClaimRepository claimRepo,
                            EvidenceItemRepository evidenceRepo, RecommendationRepository recRepo,
                            PolicyCitationRepository citationRepo, ToolTraceRepository traceRepo,
                            HumanReviewRepository reviewRepo, AuditService auditService,
                            CaseMemoryService memoryService, RecommendationValidator validator,
                            CapstoneProperties properties, ObjectMapper objectMapper,
                            List<FraudCaseProcessor> processorList) {
        this.caseRepo = caseRepo;
        this.claimRepo = claimRepo;
        this.evidenceRepo = evidenceRepo;
        this.recRepo = recRepo;
        this.citationRepo = citationRepo;
        this.traceRepo = traceRepo;
        this.reviewRepo = reviewRepo;
        this.auditService = auditService;
        this.memoryService = memoryService;
        this.validator = validator;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.processors = new EnumMap<>(ProcessingMode.class);
        processorList.forEach(p -> processors.put(p.mode(), p));
    }

    // ------------------------------------------------------------------ intake

    @Transactional
    public FraudCaseEntity createCase(CaseIntakeRequest req) {
        if (!Boolean.TRUE.equals(req.consentToInvestigate()))
            throw new IntakeValidationException("consentToInvestigate must be true to open a case");
        Set<String> txnIds = new HashSet<>();
        for (var t : req.transactions()) {
            if (!txnIds.add(t.transactionId()))
                throw new IntakeValidationException(
                        "transactionId must be unique within a case: " + t.transactionId());
        }

        FraudCaseEntity entity = new FraudCaseEntity();
        entity.setCaseId(nextCaseId());
        entity.setState(CaseState.NEW);
        entity.setChannel(req.channel());
        entity.setCustomerRef(req.customerRef());
        entity.setAccountAgeBand(req.accountAgeBand());
        entity.setCustomerPresent(req.customerPresent());
        entity.setStatement(req.statement());
        entity.setReportedAt(req.reportedAt() != null ? req.reportedAt() : Instant.now());
        entity.setConsentToInvestigate(true);
        entity.setRecognisesMerchant(req.claim().recognisesMerchant());
        entity.setCardPossession(req.claim().cardPossession());
        entity.setClaimedIssue(req.claim().claimedIssue());
        entity.setContactOutcome(req.claim().contactOutcome());
        entity.setClaimNote(req.claim().note());
        entity.setAttachmentsJson(toJson(req.attachmentsMetadata()));
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        FraudCaseEntity saved = caseRepo.save(entity);

        for (var t : req.transactions()) {
            TransactionClaimEntity claim = new TransactionClaimEntity();
            claim.setClaimId("clm-" + UUID.randomUUID());
            claim.setCaseId(saved.getCaseId());
            claim.setTransactionRef(t.transactionId());
            claim.setTxnTimestamp(t.timestamp());
            claim.setAmount(t.amount());
            claim.setCurrency(t.currency());
            claim.setMerchant(t.merchant());
            claim.setChannel(t.channel());
            claim.setStatus(t.status());
            claimRepo.save(claim);
        }

        auditService.record(AuditEventType.CASE_CREATED, ActorType.AGENT, saved.getCaseId(),
                Map.of("channel", req.channel().name(), "transactions", req.transactions().size()));
        return saved;
    }

    // ---------------------------------------------------------------- analysis

    @Transactional
    public FraudCaseRecommendation analyze(String caseId, ProcessingMode requestedMode, boolean force) {
        FraudCaseEntity entity = getOrThrow(caseId);
        ProcessingMode mode = requestedMode != null ? requestedMode
                : ProcessingMode.valueOf(properties.getProcessorMode().toUpperCase(Locale.ROOT));

        // Idempotency: an existing recommendation is returned unless re-run is forced.
        Optional<RecommendationEntity> existing = recRepo.findFirstByCaseIdOrderByCreatedAtDesc(caseId);
        if (!force && entity.getState() == CaseState.READY_FOR_REVIEW && existing.isPresent()
                && existing.get().getMode() == mode) {
            return toRecommendation(existing.get());
        }
        if (entity.getState() == CaseState.RESOLVED)
            throw new InvalidStateTransitionException(
                    "Case is RESOLVED; reopen via an audited action before re-analysis");

        transition(entity, CaseState.ENRICHING, ActorType.AGENT);
        auditService.record(AuditEventType.ANALYSIS_STARTED, ActorType.AGENT, caseId,
                Map.of("mode", mode.name()));

        try {
            FraudCaseContext ctx = toContext(entity);
            FraudCaseProcessor.ProcessorResult result = processors.get(mode).analyze(ctx);

            List<String> violations = validator.validate(result.recommendation());
            if (!violations.isEmpty())
                throw new IllegalStateException("processor produced invalid recommendation: " + violations);

            persistEvidence(caseId, result.evidence());
            persistRecommendation(caseId, result);

            CaseState next = result.recommendation().classification() == Classification.INSUFFICIENT_EVIDENCE
                    ? CaseState.INCOMPLETE : CaseState.READY_FOR_REVIEW;
            transition(entity, next, ActorType.AGENT);
            auditService.record(AuditEventType.RECOMMENDATION_GENERATED, ActorType.AGENT, caseId,
                    Map.of("classification", result.recommendation().classification().name(),
                            "route", result.recommendation().recommendedRoute().name(),
                            "mode", mode.name()));
            return result.recommendation();
        } catch (RuntimeException e) {
            transition(entity, CaseState.ERROR, ActorType.SYSTEM);
            auditService.record(AuditEventType.ERROR, ActorType.SYSTEM, caseId,
                    Map.of("error", String.valueOf(e.getMessage())));
            throw e;
        }
    }

    // ------------------------------------------------------------------- views

    @Transactional(readOnly = true)
    public Map<String, Object> detail(String caseId) {
        FraudCaseEntity entity = getOrThrow(caseId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("case", entity);
        out.put("transactions", claimRepo.findByCaseId(caseId));
        out.put("evidence", evidenceRepo.findByCaseIdOrderByObservedAt(caseId));
        out.put("toolTraces", traceRepo.findByCaseIdOrderByCreatedAt(caseId));
        out.put("recommendations", recRepo.findByCaseIdOrderByCreatedAtDesc(caseId));
        out.put("latestRecommendation",
                recRepo.findFirstByCaseIdOrderByCreatedAtDesc(caseId).map(this::toRecommendation).orElse(null));
        recRepo.findFirstByCaseIdOrderByCreatedAtDesc(caseId).ifPresent(r ->
                out.put("policyCitations", citationRepo.findByRecommendationId(r.getRecommendationId())));
        out.put("reviews", reviewRepo.findByCaseIdOrderByReviewedAtDesc(caseId));
        return out;
    }

    @Transactional(readOnly = true)
    public List<AuditEventEntity> auditTrail(String caseId) {
        getOrThrow(caseId);
        return auditService.trail(caseId);
    }

    // -------------------------------------------------------------------- chat

    @Transactional(readOnly = true)
    public Map<String, Object> chat(String caseId, String message) {
        FraudCaseEntity entity = getOrThrow(caseId);
        String systemContext = buildChatContext(entity);
        String reply = memoryService.chat(caseId, systemContext, message);
        auditService.record(AuditEventType.CHAT_MESSAGE, ActorType.INVESTIGATOR, caseId,
                Map.of("messageLength", message.length()));
        return Map.of("caseId", caseId, "reply", reply,
                "memorySize", memoryService.history(caseId).size());
    }

    // ------------------------------------------------------------------ review

    @Transactional
    public HumanReviewEntity review(String caseId, ReviewRequest req) {
        FraudCaseEntity entity = getOrThrow(caseId);
        if (recRepo.findFirstByCaseIdOrderByCreatedAtDesc(caseId).isEmpty())
            throw new InvalidStateTransitionException("No recommendation exists to review");
        if (entity.getState() == CaseState.RESOLVED)
            throw new InvalidStateTransitionException("Case already RESOLVED; reopen via audited action");
        if (entity.getState() == CaseState.READY_FOR_REVIEW)
            transition(entity, CaseState.UNDER_REVIEW, ActorType.REVIEWER);

        HumanReviewEntity review = new HumanReviewEntity();
        review.setReviewId("rev-" + UUID.randomUUID());
        review.setCaseId(caseId);
        review.setDisposition(req.disposition());
        review.setModifiedRoute(req.modifiedRoute());
        review.setReason(req.reason());
        review.setReviewerRef(req.reviewerRef());
        review.setReviewedAt(Instant.now());
        HumanReviewEntity saved = reviewRepo.save(review);

        if (req.disposition() == Disposition.REQUEST_MORE_INFO) {
            // Re-enrichment loop: allowed from UNDER_REVIEW/INCOMPLETE.
            transition(entity, CaseState.ENRICHING, ActorType.REVIEWER);
        } else {
            transition(entity, CaseState.RESOLVED, ActorType.REVIEWER);
        }
        auditService.record(AuditEventType.REVIEW_RECORDED, ActorType.REVIEWER, caseId,
                Map.of("disposition", req.disposition().name(),
                        "modifiedRoute", req.modifiedRoute() == null ? "" : req.modifiedRoute().name()));
        return saved;
    }

    // ---------------------------------------------------------------- internals

    private void transition(FraudCaseEntity entity, CaseState target, ActorType actor) {
        if (!entity.getState().canTransitionTo(target))
            throw new InvalidStateTransitionException(
                    "Illegal transition %s -> %s for case %s".formatted(
                            entity.getState(), target, entity.getCaseId()));
        CaseState from = entity.getState();
        entity.setState(target);
        entity.setUpdatedAt(Instant.now());
        caseRepo.save(entity);
        auditService.record(AuditEventType.STATE_CHANGED, actor, entity.getCaseId(),
                Map.of("from", from.name(), "to", target.name()));
    }

    private FraudCaseContext toContext(FraudCaseEntity e) {
        List<TransactionFact> txns = claimRepo.findByCaseId(e.getCaseId()).stream()
                .map(c -> new TransactionFact(c.getTransactionRef(), c.getTxnTimestamp(),
                        c.getAmount(), c.getCurrency(), c.getMerchant(), c.getChannel(), c.getStatus()))
                .toList();
        ClaimFacts claim = new ClaimFacts(e.getRecognisesMerchant(), e.getCardPossession(),
                e.getClaimedIssue(), e.getContactOutcome(), e.getClaimNote());
        return new FraudCaseContext(e.getCaseId(), e.getChannel(), e.getReportedAt(),
                e.getStatement(), e.getCustomerRef(), e.getAccountAgeBand(),
                e.getCustomerPresent(), txns, claim, e.isConsentToInvestigate(), Map.of());
    }

    private void persistEvidence(String caseId, InvestigationEvidence evidence) {
        if (evidence == null) return;
        for (InvestigationEvidence.ToolExecution exec : evidence.executions()) {
            Object r = exec.result();
            switch (r) {
                case TransactionDetails td -> {
                    EvidenceItemEntity item = base(caseId, EvidenceType.TRANSACTION,
                            "txn-" + td.transactionId(), toJson(td),
                            td.found() ? Severity.MEDIUM : Severity.HIGH,
                            exec.toolName(), exec.traceId());
                    evidenceRepo.save(item);
                }
                case CustomerRiskSignals crs -> crs.anomalies().forEach(a ->
                        evidenceRepo.save(base(caseId, EvidenceType.CUSTOMER_RISK, a.code(),
                                a.description(), a.severity(), a.provenance(), exec.traceId())));
                case DeviceGeoSignals dgs -> evidenceRepo.save(base(caseId, EvidenceType.DEVICE_GEO,
                        "device-geo", toJson(dgs), dgs.anomalySeverity(),
                        dgs.provenance(), exec.traceId()));
                case MerchantRiskSignals mrs -> evidenceRepo.save(base(caseId, EvidenceType.MERCHANT_RISK,
                        "merchant-" + mrs.merchant(), toJson(mrs),
                        "HIGH".equals(mrs.priorDisputeRateBand()) ? Severity.HIGH : Severity.LOW,
                        mrs.provenance(), exec.traceId()));
                case PriorDisputes pd -> evidenceRepo.save(base(caseId, EvidenceType.PRIOR_DISPUTE,
                        "prior-disputes", toJson(pd),
                        pd.last30Days() > 0 ? Severity.MEDIUM : Severity.LOW,
                        pd.provenance(), exec.traceId()));
                case SlaEstimate sla -> evidenceRepo.save(base(caseId, EvidenceType.SLA,
                        "sla", toJson(sla), null, exec.toolName(), exec.traceId()));
                default -> { /* policy chunks handled below; unknown results ignored */ }
            }
        }
        for (PolicyChunk chunk : evidence.policyChunks()) {
            evidenceRepo.save(base(caseId, EvidenceType.POLICY, chunk.chunkId(),
                    chunk.text(), null, chunk.source(), null));
        }
    }

    private EvidenceItemEntity base(String caseId, EvidenceType type, String code, String value,
                                    Severity severity, String source, String traceId) {
        EvidenceItemEntity e = new EvidenceItemEntity();
        e.setEvidenceId("evi-" + UUID.randomUUID());
        e.setCaseId(caseId);
        e.setType(type);
        e.setCode(code);
        e.setValue(value);
        e.setSeverity(severity);
        e.setSource(source);
        e.setTraceId(traceId);
        e.setObservedAt(Instant.now());
        return e;
    }

    private void persistRecommendation(String caseId, FraudCaseProcessor.ProcessorResult result) {
        FraudCaseRecommendation r = result.recommendation();
        RecommendationEntity entity = new RecommendationEntity();
        entity.setRecommendationId("rec-" + UUID.randomUUID());
        entity.setCaseId(caseId);
        entity.setMode(r.mode());
        entity.setClassification(r.classification());
        entity.setRoute(r.recommendedRoute());
        entity.setRisk(r.riskLevel());
        entity.setConfidence(r.confidence());
        entity.setHumanReviewRequired(Boolean.TRUE.equals(r.humanReviewRequired()));
        entity.setRationale(r.rationale());
        entity.setEvidenceSummaryJson(toJson(r.evidenceSummary()));
        entity.setMissingInfoJson(toJson(r.missingInformation()));
        entity.setRulesFiredJson(toJson(r.rulesFired()));
        entity.setToolTraceIdsJson(toJson(r.toolTraceIds()));
        entity.setContradictionsJson(toJson(r.contradictions()));
        entity.setPlanJson(toJson(r.plan()));
        entity.setRawModelResponse(result.rawModelResponse());
        entity.setModelVersion(result.modelVersion());
        entity.setPromptVersion(properties.getPromptVersion());
        entity.setCreatedAt(Instant.now());
        RecommendationEntity saved = recRepo.save(entity);

        if (r.policyCitations() != null) {
            for (var c : r.policyCitations()) {
                PolicyCitationEntity citation = new PolicyCitationEntity();
                citation.setCitationId("cit-" + UUID.randomUUID());
                citation.setRecommendationId(saved.getRecommendationId());
                citation.setSource(c.source());
                citation.setSection(c.section());
                citation.setChunkId(c.chunkId());
                citation.setScore(c.score());
                citationRepo.save(citation);
            }
        }
    }

    private FraudCaseRecommendation toRecommendation(RecommendationEntity e) {
        List<FraudCaseRecommendation.PolicyCitation> citations =
                citationRepo.findByRecommendationId(e.getRecommendationId()).stream()
                        .map(c -> new FraudCaseRecommendation.PolicyCitation(
                                c.getSource(), c.getSection(), c.getChunkId(), c.getScore()))
                        .toList();
        return new FraudCaseRecommendation(e.getCaseId(), e.getClassification(), e.getRisk(),
                e.getRoute(), e.getConfidence(), e.isHumanReviewRequired(),
                fromJsonList(e.getEvidenceSummaryJson()), citations,
                fromJsonList(e.getMissingInfoJson()), fromJsonList(e.getRulesFiredJson()),
                fromJsonList(e.getToolTraceIdsJson()), e.getRationale(), e.getMode(),
                fromJsonList(e.getContradictionsJson()), fromJsonList(e.getPlanJson()));
    }

    private String buildChatContext(FraudCaseEntity e) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are assisting on dispute case ").append(e.getCaseId())
          .append(" (state ").append(e.getState()).append("). ")
          .append("Facts: customer ").append(e.getCustomerRef())
          .append(", issue ").append(e.getClaimedIssue())
          .append(", statement: \"").append(e.getStatement()).append("\". ");
        recRepo.findFirstByCaseIdOrderByCreatedAtDesc(e.getCaseId()).ifPresent(r ->
                sb.append("Current recommendation: ").append(r.getClassification())
                  .append(" -> ").append(r.getRoute())
                  .append(" (confidence ").append(r.getConfidence()).append("). "));
        sb.append("Answer concisely using only this case context. Never reveal other cases. ")
          .append("All outputs are advisory; a human reviewer decides.");
        return sb.toString();
    }

    private FraudCaseEntity getOrThrow(String caseId) {
        return caseRepo.findById(caseId).orElseThrow(() -> new CaseNotFoundException(caseId));
    }

    private String nextCaseId() {
        String id;
        do {
            id = "CASE-" + Year.now() + "-" + String.format("%04d", CASE_SEQ.incrementAndGet());
        } while (caseRepo.existsById(id));
        return id;
    }

    private String toJson(Object o) {
        try { return o == null ? null : objectMapper.writeValueAsString(o); }
        catch (Exception e) { return String.valueOf(o); }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json,
                objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)); }
        catch (Exception e) { return List.of(json); }
    }
}
