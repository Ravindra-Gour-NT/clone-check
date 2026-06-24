package com.nucleusteq.isms.model;

import lombok.Getter;

@Getter
public enum UserRoleType {

    PORTAL_ADMIN(1, "Platform Admin", "Platform-level owner. Manages global Policies, Controls, TSCs, Families, creates project templates, and onboards Organizations."),

    ORGANIZATION_ADMIN(2, "Organization Admin", "Organization-level owner. Manages departments, users, and project scoping (enabling/disabling/adding controls)."),

    DEPARTMENT_HEAD(3, "Department Head", "Unit leader (IT, HR, etc.). Responsible for oversight of controls mapped to their department."),

    EVIDENCE_COLLECTOR(4, "Evidence Collector", "Functional user. Responsible for gathering and uploading evidence."),

    DEPARTMENT_INTERNAL_AUDITOR(5, "Department Internal Auditor", "Department level auditor before sending to Org level internal auditor."),

    ORGANIZATION_INTERNAL_AUDITOR(6, "Organization Internal Auditor", "Organization reviewer. Validates evidence quality before the external audit."),

    EXTERNAL_AUDITOR(7, "External Auditor", "Third-party certifier. Final reviewer who accepts/rejects evidence for official compliance.");

    private final int hierarchyLevel;
    private final String displayName;
    private final String description;

    UserRoleType(int hierarchyLevel, String displayName, String description) {
        this.hierarchyLevel = hierarchyLevel;
        this.displayName = displayName;
        this.description = description;
    }

    // Check if this role has higher authority than another
    public boolean hasHigherAuthority(UserRoleType other) {
        return this.hierarchyLevel < other.hierarchyLevel;
    }
}