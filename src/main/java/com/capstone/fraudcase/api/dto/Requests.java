package com.capstone.fraudcase.api.dto;

import com.capstone.fraudcase.domain.Enums.Disposition;
import com.capstone.fraudcase.domain.Enums.ProcessingMode;
import com.capstone.fraudcase.domain.Enums.RecommendedRoute;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Small request DTOs grouped for brevity. */
public final class Requests {

    private Requests() {}

    public record AnalyzeRequest(ProcessingMode mode, Boolean force) {}

    public record ChatRequest(@NotBlank @Size(max = 4000) String message) {}

    public record ReviewRequest(
            @NotNull Disposition disposition,
            @NotBlank @Size(max = 4000) String reason,
            RecommendedRoute modifiedRoute,
            @Size(max = 200) String reviewerRef) {}

    public record KnowledgeIngestRequest(String knowledgeBase) {}

    public record ApiError(String error, String message, Object details, String timestamp) {
        public static ApiError of(String error, String message) {
            return new ApiError(error, message, null, java.time.Instant.now().toString());
        }
        public static ApiError of(String error, String message, Object details) {
            return new ApiError(error, message, details, java.time.Instant.now().toString());
        }
    }
}
