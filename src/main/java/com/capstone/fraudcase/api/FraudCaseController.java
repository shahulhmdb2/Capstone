package com.capstone.fraudcase.api;

import com.capstone.fraudcase.api.dto.CaseIntakeRequest;
import com.capstone.fraudcase.api.dto.Requests.*;
import com.capstone.fraudcase.application.FraudCaseService;
import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.persistence.AuditEventEntity;
import com.capstone.fraudcase.persistence.FraudCaseEntity;
import com.capstone.fraudcase.persistence.HumanReviewEntity;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cases")
public class FraudCaseController {

    private final FraudCaseService service;

    public FraudCaseController(FraudCaseService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CaseIntakeRequest req) {
        FraudCaseEntity saved = service.createCase(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("caseId", saved.getCaseId(), "state", saved.getState().name()));
    }

    @PostMapping("/{caseId}/analyze")
    public FraudCaseRecommendation analyze(@PathVariable String caseId,
                                           @RequestBody(required = false) AnalyzeRequest req) {
        return service.analyze(caseId, req == null ? null : req.mode(),
                req != null && Boolean.TRUE.equals(req.force()));
    }

    @GetMapping("/{caseId}")
    public Map<String, Object> detail(@PathVariable String caseId) {
        return service.detail(caseId);
    }

    @GetMapping("/{caseId}/audit")
    public List<AuditEventEntity> audit(@PathVariable String caseId) {
        return service.auditTrail(caseId);
    }

    @PostMapping("/{caseId}/chat")
    public Map<String, Object> chat(@PathVariable String caseId,
                                    @Valid @RequestBody ChatRequest req) {
        return service.chat(caseId, req.message());
    }

    @PostMapping("/{caseId}/review")
    public HumanReviewEntity review(@PathVariable String caseId,
                                    @Valid @RequestBody ReviewRequest req) {
        return service.review(caseId, req);
    }
}
