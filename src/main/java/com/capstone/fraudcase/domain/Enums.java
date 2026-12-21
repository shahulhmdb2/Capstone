package com.capstone.fraudcase.domain;

/** Controlled vocabularies used across intake, evidence and output contracts. */
public final class Enums {

    private Enums() {}

    public enum Channel { CALL_CENTRE, WEB, MOBILE, BRANCH, EMAIL }

    public enum TransactionChannel { ECOMMERCE, POS, ATM, MOTO, RECURRING }

    public enum TransactionStatus { PENDING, POSTED, SETTLED, REVERSED }

    public enum Currency { USD, EUR, GBP, INR, AUD, CAD }

    public enum AccountAgeBand { UNDER_90_DAYS, DAYS_90_TO_365, OVER_1_YEAR, OVER_2_YEARS }

    public enum ClaimedIssue {
        UNAUTHORISED, NON_DELIVERY, CANCELLED_RECURRING, DUPLICATE,
        AMOUNT_DISPUTE, CREDIT_NOT_PROCESSED, OTHER
    }

    public enum ContactOutcome { REACHED, NO_CONTACT, LEFT_MESSAGE, NOT_ATTEMPTED }

    public enum Classification {
        UNAUTHORISED_TRANSACTION,
        MERCHANT_OR_BILLING_DISPUTE,
        DUPLICATE_OR_PROCESSING_ERROR,
        CUSTOMER_QUERY,
        INSUFFICIENT_EVIDENCE
    }

    public enum RiskLevel { LOW, MEDIUM, HIGH }

    public enum RecommendedRoute {
        FRAUD_INVESTIGATION, MERCHANT_DISPUTE, PAYMENT_OPERATIONS,
        SERVICE_RESOLUTION, MANUAL_REVIEW
    }

    public enum Severity { LOW, MEDIUM, HIGH }

    public enum EvidenceType {
        TRANSACTION, CUSTOMER_RISK, DEVICE_GEO, MERCHANT_RISK,
        PRIOR_DISPUTE, SLA, POLICY, INTAKE
    }

    public enum ProcessingMode { LLM, RULES }

    public enum ActorType { AGENT, INVESTIGATOR, REVIEWER, SYSTEM }

    public enum AuditEventType {
        CASE_CREATED, ANALYSIS_STARTED, TOOL_CALLED, POLICY_RETRIEVED,
        RECOMMENDATION_GENERATED, STATE_CHANGED, REVIEW_RECORDED,
        CHAT_MESSAGE, KNOWLEDGE_INGESTED, ANALYSIS_FALLBACK, ERROR
    }

    public enum Disposition {
        ACCEPT_ROUTE, MODIFY_ROUTE, REQUEST_MORE_INFO, CLOSE_NO_ACTION
    }
}
