package com.nucleusteq.isms.enums;

/**
 * 12-Step FSM states + DISABLED for ProjectControl lifecycle.
 */
public enum ProjectControlStatus {
    ALLOCATED_DEPT,
    ALLOCATED_COLLECTOR,
    IN_PROGRESS,
    SELF_REVIEW,
    SUBMITTED,
    DEPT_REVIEW,
    /** Department-approved, held until every assigned department completes its review. */
    DEPT_ACCEPTED,
    /** Org-level internal review (ORG_INTERNAL_AUDITOR / ORG_ADMIN) after department acceptance. */
    ORG_REVIEW,
    INTERNAL_ACCEPTED,
    INTERNAL_REJECTED,
    EXTERNAL_REVIEW,
    EXTERNAL_ACCEPTED,
    EXTERNAL_REJECTED,
    FINALIZED,
    DISABLED
}
