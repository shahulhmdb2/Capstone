package com.capstone.fraudcase.api.dto;

import com.capstone.fraudcase.domain.Enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Case intake contract. Only masked/tokenised references are accepted;
 * real PII must never be submitted (see AGENTS.md).
 */
public record CaseIntakeRequest(
        @NotNull Channel channel,
        Instant reportedAt,
        @NotBlank @Size(max = 4000) String statement,

        @NotBlank
        @Pattern(regexp = "^[A-Z0-9][A-Z0-9\\-_]{2,40}$",
                 message = "customerRef must be a masked/tokenised reference, e.g. CUST-9F2A")
        String customerRef,

        @NotNull AccountAgeBand accountAgeBand,
        Boolean customerPresent,

        @NotEmpty @Valid List<@Valid TransactionInput> transactions,

        @NotNull @Valid ClaimInput claim,

        @NotNull(message = "consentToInvestigate is required")
        Boolean consentToInvestigate,

        Map<String, Object> attachmentsMetadata) {

    public record TransactionInput(
            @NotBlank String transactionId,
            @NotNull Instant timestamp,
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @NotNull Currency currency,
            @NotBlank String merchant,
            @NotNull TransactionChannel channel,
            @NotNull TransactionStatus status) {}

    public record ClaimInput(
            Boolean recognisesMerchant,
            Boolean cardPossession,
            @NotNull ClaimedIssue claimedIssue,
            ContactOutcome contactOutcome,
            @Size(max = 2000) String note) {}
}
