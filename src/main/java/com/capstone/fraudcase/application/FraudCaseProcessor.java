package com.capstone.fraudcase.application;

import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.domain.InvestigationEvidence;
import com.capstone.fraudcase.domain.Enums.ProcessingMode;

/**
 * Framework-neutral processor contract. LLM and rules implementations are
 * interchangeable; a LangChain4j adapter could implement the same contract.
 */
public interface FraudCaseProcessor {

    ProcessingMode mode();

    ProcessorResult analyze(FraudCaseContext context);

    record ProcessorResult(
            FraudCaseRecommendation recommendation,
            InvestigationEvidence evidence,
            String rawModelResponse,
            String modelVersion) {}
}
