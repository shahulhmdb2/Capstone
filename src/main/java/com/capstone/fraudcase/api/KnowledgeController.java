package com.capstone.fraudcase.api;

import com.capstone.fraudcase.domain.Enums.ActorType;
import com.capstone.fraudcase.domain.Enums.AuditEventType;
import com.capstone.fraudcase.application.AuditService;
import com.capstone.fraudcase.knowledge.PolicyKnowledgeService;
import com.capstone.fraudcase.tools.ToolResults.PolicyChunk;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final PolicyKnowledgeService knowledge;
    private final AuditService auditService;

    public KnowledgeController(PolicyKnowledgeService knowledge, AuditService auditService) {
        this.knowledge = knowledge;
        this.auditService = auditService;
    }

    /** Ingests/rebuilds the approved synthetic policy pack. */
    @PostMapping("/ingest")
    public Map<String, Object> ingest() {
        Map<String, Object> result = knowledge.ingestAll();
        auditService.record(AuditEventType.KNOWLEDGE_INGESTED, ActorType.REVIEWER, null, result);
        return result;
    }

    /** Development aid: inspect retrieved chunks, scores and source metadata. */
    @GetMapping("/search")
    public List<PolicyChunk> search(@RequestParam("q") String query,
                                    @RequestParam(value = "topK", required = false) Integer topK) {
        return topK == null ? knowledge.search(query) : knowledge.search(query, topK);
    }
}
