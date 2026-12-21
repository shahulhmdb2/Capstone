package com.capstone.fraudcase.tools;

import com.capstone.fraudcase.config.CapstoneProperties;
import com.capstone.fraudcase.domain.Enums.Severity;
import com.capstone.fraudcase.domain.Enums.TransactionChannel;
import com.capstone.fraudcase.domain.Enums.TransactionStatus;
import com.capstone.fraudcase.tools.ToolResults.*;
import com.capstone.fraudcase.util.Hashing;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic, synthetic evidence tools. Every signal is derived from a
 * stable hash of the masked reference plus {@code capstone.tools.deterministic-seed},
 * so the same input always returns the same output (required for reproducible
 * demos and tests). No real banking systems are contacted.
 *
 * Test hooks (documented, still deterministic):
 *  - a transactionId containing "UNAVAILABLE" or "UNKNOWN" reports found=false
 *  - identical merchant+amount+currency+day produce the same fingerprint
 */
@Component
public class EvidenceTools {

    private final CapstoneProperties properties;

    public EvidenceTools(CapstoneProperties properties) {
        this.properties = properties;
    }

    private String seed() { return properties.getTools().getDeterministicSeed(); }

    public TransactionDetails getTransactionDetails(
            String transactionId, String merchant, BigDecimal amount,
            String currency, TransactionChannel channel, Instant timestamp) {

        if (transactionId == null || transactionId.contains("UNAVAILABLE")
                || transactionId.contains("UNKNOWN")) {
            return new TransactionDetails(false, transactionId, null, channel,
                    timestamp, amount, currency, mask(merchant), null, null,
                    List.of("lookup-failed"));
        }
        String auth = switch (Hashing.bucket(seed(), "auth|" + transactionId, 4)) {
            case 1 -> "CHALLENGED_PASSED";
            case 2 -> "CHALLENGED_FAILED";
            default -> "NONE";
        };
        String dayBand = timestamp != null ? timestamp.truncatedTo(ChronoUnit.DAYS).toString() : "na";
        String fingerprint = "fp-" + Hashing.shortHash(
                seed() + "|" + merchant + "|" + amount + "|" + currency + "|" + dayBand, 12);
        TransactionStatus status = Hashing.flag(seed(), "pending|" + transactionId, 0.35)
                ? TransactionStatus.PENDING : TransactionStatus.POSTED;
        List<String> timeline = List.of(
                "AUTHORISED " + (timestamp != null ? timestamp : "unknown"),
                (status == TransactionStatus.PENDING ? "PENDING_SETTLEMENT" : "POSTED"),
                "channel=" + channel);
        return new TransactionDetails(true, transactionId, status, channel,
                timestamp, amount, currency, mask(merchant), auth, fingerprint, timeline);
    }

    public CustomerRiskSignals getCustomerRiskSignals(String customerRef, String accountAgeBand) {
        double r = Hashing.fraction(seed(), "customer-risk|" + customerRef);
        List<Signal> anomalies = new ArrayList<>();
        if (r > 0.7) {
            anomalies.add(new Signal("NEW_PAYEE_PATTERN",
                    "Merchant not seen in the customer's 12-month history", Severity.HIGH,
                    "mock-customer-risk:v1"));
            anomalies.add(new Signal("VELOCITY_SPIKE",
                    "Transaction velocity above the customer's usual band", Severity.MEDIUM,
                    "mock-customer-risk:v1"));
        } else if (r > 0.4) {
            anomalies.add(new Signal("OFF_HOURS_ACTIVITY",
                    "Activity outside the customer's usual hours", Severity.MEDIUM,
                    "mock-customer-risk:v1"));
        }
        return new CustomerRiskSignals(customerRef, accountAgeBand,
                List.copyOf(anomalies), "mock-customer-risk:v1 (hash-derived)");
    }

    public DeviceGeoSignals checkDeviceAndGeoSignals(String customerRef, String transactionId) {
        boolean newDevice = Hashing.fraction(seed(), "device|" + customerRef) > 0.55;
        boolean impossibleTravel = Hashing.fraction(seed(), "geo|" + customerRef) > 0.6;
        double distanceKm = Math.round(Hashing.fraction(seed(), "distance|" + customerRef) * 8000);
        long deltaMin = Hashing.bucket(seed(), "delta|" + customerRef, 600);
        Severity sev = (newDevice && impossibleTravel) ? Severity.HIGH
                : (newDevice || impossibleTravel) ? Severity.MEDIUM : Severity.LOW;
        boolean contradiction = Hashing.flag(seed(), "contradict|" + customerRef, 0.12);
        double confidence = Math.round((0.6 + Hashing.fraction(seed(), "conf|" + customerRef) * 0.35) * 100.0) / 100.0;
        return new DeviceGeoSignals(newDevice, impossibleTravel, distanceKm, deltaMin,
                sev, confidence, contradiction, "mock-device-geo:v1 (hash-derived)");
    }

    public MerchantRiskSignals getMerchantRiskSignals(String merchant) {
        String[] categories = {"DIGITAL_SUBSCRIPTION", "ELECTRONICS", "TRAVEL",
                "GENERAL_RETAIL", "FOOD_DELIVERY", "GAMING"};
        String category = categories[Hashing.bucket(seed(), "merchant-cat|" + merchant, categories.length)];
        String band = switch (Hashing.bucket(seed(), "merchant-band|" + merchant, 3)) {
            case 0 -> "LOW";
            case 1 -> "MEDIUM";
            default -> "HIGH";
        };
        List<String> flags = new ArrayList<>();
        if ("HIGH".equals(band)) flags.add("ELEVATED_DISPUTE_RATE");
        if (Hashing.flag(seed(), "merchant-cnp|" + merchant, 0.5)) flags.add("CARD_NOT_PRESENT_HEAVY");
        if (Hashing.flag(seed(), "merchant-new|" + merchant, 0.2)) flags.add("RECENTLY_ONBOARDED");
        return new MerchantRiskSignals(merchant, category, band,
                List.copyOf(flags), "mock-merchant-risk:v1 (hash-derived)");
    }

    public PriorDisputes getPriorDisputes(String customerRef) {
        int d30 = Hashing.bucket(seed(), "pd30|" + customerRef, 3);
        int d90 = d30 + Hashing.bucket(seed(), "pd90|" + customerRef, 3);
        int d365 = d90 + Hashing.bucket(seed(), "pd365|" + customerRef, 4);
        String outcomes = d365 == 0 ? "no prior disputes in lookback"
                : Hashing.flag(seed(), "pdlost|" + customerRef, 0.3)
                ? "prior disputes include issuer-lost outcomes"
                : "prior disputes resolved in customer or merchant favour";
        return new PriorDisputes(d30, d90, d365, outcomes, "mock-prior-disputes:v1 (hash-derived)");
    }

    public SlaEstimate calculateCaseSla(String route, String riskLevel, String channel) {
        int hours = switch (route == null ? "MANUAL_REVIEW" : route) {
            case "FRAUD_INVESTIGATION" -> "HIGH".equals(riskLevel) ? 24 : 48;
            case "MERCHANT_DISPUTE" -> 72;
            case "PAYMENT_OPERATIONS" -> 48;
            case "SERVICE_RESOLUTION" -> 24;
            default -> 12;
        };
        Instant target = Instant.now().plus(Duration.ofHours(hours));
        String explanation = "Route %s with %s risk via %s targets %d business hours."
                .formatted(route, riskLevel, channel, hours);
        return new SlaEstimate(route == null ? "MANUAL_REVIEW" : route, hours, target, explanation);
    }

    private static String mask(String merchant) {
        if (merchant == null || merchant.length() < 6) return "MRC-****";
        return merchant.substring(0, 3) + "****" + merchant.substring(merchant.length() - 2);
    }
}
