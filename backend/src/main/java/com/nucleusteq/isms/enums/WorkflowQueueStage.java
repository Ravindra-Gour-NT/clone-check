package com.nucleusteq.isms.enums;

import java.util.Set;

/**
 * Work queues of the control workflow. Each stage lists the FSM statuses waiting for that
 * stage's actors, and whether the queue is limited to the caller's departments.
 */
public enum WorkflowQueueStage {

    /** Dept Head assigns an evidence collector. */
    ASSIGNMENT(Set.of(ProjectControlStatus.ALLOCATED_DEPT, ProjectControlStatus.ALLOCATED_COLLECTOR), true),
    /** Dept Head / Dept Internal Auditor review submitted evidence. */
    DEPT_REVIEW(Set.of(ProjectControlStatus.SUBMITTED, ProjectControlStatus.DEPT_REVIEW), true),
    /** Org Internal Auditor / Org Admin perform the org-level internal review. */
    ORG_REVIEW(Set.of(ProjectControlStatus.ORG_REVIEW), false),
    /** External Auditor starts and completes the external review. */
    EXTERNAL_REVIEW(Set.of(ProjectControlStatus.INTERNAL_ACCEPTED, ProjectControlStatus.EXTERNAL_REVIEW), false);

    private final Set<ProjectControlStatus> statuses;
    private final boolean departmentScoped;

    WorkflowQueueStage(Set<ProjectControlStatus> statuses, boolean departmentScoped) {
        this.statuses = statuses;
        this.departmentScoped = departmentScoped;
    }

    public Set<ProjectControlStatus> getStatuses() {
        return statuses;
    }

    public boolean isDepartmentScoped() {
        return departmentScoped;
    }
}
