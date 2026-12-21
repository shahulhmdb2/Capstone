package com.capstone.fraudcase;

import com.capstone.fraudcase.config.CapstoneProperties;
import com.capstone.fraudcase.domain.Enums.TransactionChannel;
import com.capstone.fraudcase.tools.EvidenceTools;
import com.capstone.fraudcase.tools.ToolResults.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/** T11: deterministic tools return identical results for identical inputs. */
class DeterministicToolsTest {

    private final EvidenceTools tools = new EvidenceTools(new CapstoneProperties());

    @Test
    void sameReferenceReturnsSameSignals() {
        CustomerRiskSignals a = tools.getCustomerRiskSignals("CUST-9F2A", "OVER_2_YEARS");
        CustomerRiskSignals b = tools.getCustomerRiskSignals("CUST-9F2A", "OVER_2_YEARS");
        assertEquals(a, b);

        DeviceGeoSignals d1 = tools.checkDeviceAndGeoSignals("CUST-9F2A", "TXN-801");
        DeviceGeoSignals d2 = tools.checkDeviceAndGeoSignals("CUST-9F2A", "TXN-801");
        assertEquals(d1, d2);
    }

    @Test
    void unavailableTransactionReportsNotFound() {
        TransactionDetails td = tools.getTransactionDetails("TXN-UNAVAILABLE-1",
                "MRC-X", BigDecimal.TEN, "USD", TransactionChannel.ECOMMERCE, Instant.now());
        assertFalse(td.found());
    }

    @Test
    void identicalTransactionsShareFingerprint() {
        Instant t = Instant.parse("2026-12-20T10:00:00Z");
        TransactionDetails a = tools.getTransactionDetails("TXN-1", "MRC-DUP",
                new BigDecimal("50.00"), "USD", TransactionChannel.ECOMMERCE, t);
        TransactionDetails b = tools.getTransactionDetails("TXN-2", "MRC-DUP",
                new BigDecimal("50.00"), "USD", TransactionChannel.ECOMMERCE,
                t.plusSeconds(60));
        assertTrue(a.found() && b.found());
        assertEquals(a.fingerprint(), b.fingerprint());
    }

    @Test
    void differentSeedsOrRefsProduceDifferentSignals() {
        assertNotEquals(
                tools.checkDeviceAndGeoSignals("CUST-AAA", "T1"),
                tools.checkDeviceAndGeoSignals("CUST-BBB", "T1"));
    }
}
