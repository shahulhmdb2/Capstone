package com.capstone.fraudcase;

import com.capstone.fraudcase.knowledge.PolicyKnowledgeService;
import com.capstone.fraudcase.tools.ToolResults.PolicyChunk;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Retrieval quality: relevant queries return cited chunks; noise abstains. */
@SpringBootTest
class PolicyKnowledgeServiceTest {

    @Autowired PolicyKnowledgeService knowledge;

    @Test
    void relevantQueryReturnsCitedChunks() {
        List<PolicyChunk> chunks = knowledge.search(
                "unrecognised card-not-present transaction fraud escalation evidence");
        assertFalse(chunks.isEmpty());
        for (PolicyChunk c : chunks) {
            assertNotNull(c.chunkId());
            assertNotNull(c.source());
            assertNotNull(c.section());
        }
        assertTrue(chunks.stream().anyMatch(c -> c.source().contains("card-dispute")
                || c.source().contains("fraud-escalation")));
    }

    @Test
    void irrelevantQueryAbstains() {
        List<PolicyChunk> chunks = knowledge.search(
                "zebra quinoa telescope photosynthesis xylophone");
        assertTrue(chunks.isEmpty(),
                "unrelated queries must return no chunks above threshold");
    }
}
