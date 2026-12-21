package com.capstone.fraudcase.application;

import org.springframework.http.HttpStatus;

/** Stable API error types. */
public final class CaseExceptions {

    private CaseExceptions() {}

    public abstract static class ApiException extends RuntimeException {
        private final HttpStatus status;
        protected ApiException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }
        public HttpStatus status() { return status; }
    }

    public static class CaseNotFoundException extends ApiException {
        public CaseNotFoundException(String caseId) {
            super(HttpStatus.NOT_FOUND, "Case not found: " + caseId);
        }
    }

    public static class InvalidStateTransitionException extends ApiException {
        public InvalidStateTransitionException(String message) {
            super(HttpStatus.CONFLICT, message);
        }
    }

    public static class IntakeValidationException extends ApiException {
        public IntakeValidationException(String message) {
            super(HttpStatus.UNPROCESSABLE_ENTITY, message);
        }
    }
}
