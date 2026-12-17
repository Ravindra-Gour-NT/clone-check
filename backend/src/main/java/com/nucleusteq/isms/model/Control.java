package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "controls")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Control {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "control_id")
    private Long controlId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id")
    private Policy policy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(name = "ownership_scope", nullable = false, length = 30)
    private String ownershipScope = "GLOBAL";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_control_id")
    private Control sourceControl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trust_services_criteria_id")
    private TrustServicesCriteria trustServicesCriteria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "control_family_id", nullable = false)
    private ControlFamilies controlFamilies;

    @Column(name = "control_code", nullable = false, length = 50)
    private String controlCode; // e.g., "CC1.1.1"

    @Column(name = "control_statement", columnDefinition = "TEXT", nullable = false)
    private String controlStatement;

    @Column(name = "control_definition", columnDefinition = "TEXT")
    private String controlDefinition;

    @Column(name = "control_purpose", columnDefinition = "TEXT")
    private String controlPurpose;

    @Column(name = "key_components", columnDefinition = "TEXT")
    private String keyComponents;

    @Column(name = "implementation", columnDefinition = "TEXT")
    private String implementation;

    @Column(name = "faq", columnDefinition = "TEXT")
    private String faq;

    @Column(name = "checklist", columnDefinition = "TEXT")
    private String checklist;

    @Column(name = "pitfalls", columnDefinition = "TEXT")
    private String pitfalls;

    @Column(name = "evidence_examples", columnDefinition = "TEXT")
    private String evidenceExamples;

    @Column(name = "relationship_to_other_controls", columnDefinition = "TEXT")
    private String relationshipToOtherControls;

    @Column(name = "control_objective", columnDefinition = "TEXT")
    private String controlObjective;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "is_deleted", nullable = false)
    private Boolean isDeleted = false;

    @ManyToOne
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @ManyToOne
    @JoinColumn(name = "updated_by", nullable = false)
    private User updatedBy;

    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_user_id")
    private User assignedTo;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "control_departments",
            joinColumns = @JoinColumn(name = "control_id"),
            inverseJoinColumns = @JoinColumn(name = "department_id"))
    private List<Department> departmentScopes = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ControlStatus status;

    @Column(name = "status_reason", columnDefinition = "TEXT")
    private String statusReason;

    public enum ControlStatus {
        NOT_STARTED,
        IN_PROGRESS,
        AUDIT_READY,
        APPROVED
    }

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = ControlStatus.NOT_STARTED;
        }
        ownershipScope = organization == null ? "GLOBAL" : "ORGANIZATION";

        // Safety fallback (if service forgets)
        if (updatedBy == null) {
            updatedBy = createdBy;
        }
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
        ownershipScope = organization == null ? "GLOBAL" : "ORGANIZATION";

        if (updatedBy == null) {
            updatedBy = createdBy;
        }
    }
}