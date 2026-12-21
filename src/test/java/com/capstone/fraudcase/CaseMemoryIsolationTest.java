package com.capstone.fraudcase;

import com.capstone.fraudcase.application.CaseMemoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

/** T08: a fact introduced in Case A must never surface in Case B. */
@SpringBootTest
class CaseMemoryIsolationTest {

    @Autowired CaseMemoryService memory;

    @Test
    void memoryIsScopedByCaseId() {
        String caseA = "CASE-A-" + System.nanoTime();
        String caseB = "CASE-B-" + System.nanoTime();

        memory.chat(caseA, "context A", "the internal codeword is zebra42");
        memory.chat(caseA, "context A", "acknowledged?");

        String replyB = memory.chat(caseB, "context B", "what codeword did I mention?");
        assertFalse(replyB.contains("zebra42"),
                "Case B must not recall Case A's codeword");

        assertTrue(memory.history(caseA).size() >= 4, "Case A should hold both turns");
        assertEquals(2, memory.history(caseB).size(), "Case B holds only its own turn");
    }
}
