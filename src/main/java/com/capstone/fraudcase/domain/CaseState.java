package com.capstone.fraudcase.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Lifecycle states for a dispute case. Transitions are owned by the
 * application service; model output never changes state directly.
 */
public enum CaseState {
    NEW,
    ENRICHING,
    INCOMPLETE,
    READY_FOR_REVIEW,
    UNDER_REVIEW,
    RESOLVED,
    ERROR;

    /**
     * RESOLVED doubles as the closed state for the capstone; a reopen
     * (RESOLVED -> ENRICHING) is only performed by an audited service call.
     */
    private static final Map<CaseState, Set<CaseState>> ALLOWED = Map.of(
        NEW, EnumSet.of(ENRICHING),
        ENRICHING, EnumSet.of(READY_FOR_REVIEW, INCOMPLETE, ERROR),
        INCOMPLETE, EnumSet.of(ENRICHING, RESOLVED),
        READY_FOR_REVIEW, EnumSet.of(UNDER_REVIEW, ENRICHING),
        UNDER_REVIEW, EnumSet.of(RESOLVED, ENRICHING),
        RESOLVED, EnumSet.of(ENRICHING),
        ERROR, EnumSet.of(ENRICHING)
    );

    public boolean canTransitionTo(CaseState target) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }
}
