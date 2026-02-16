package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "controls")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Control {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "framework_id", nullable = false)
    private Framework framework;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trust_services_criteria_id")
    private TrustServicesCriteria trustServicesCriteria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "control_group_id")
    private ControlGroup controlGroup;

    @Column(name = "evidence_id")
    private Long evidenceId;

    @Column(name = "control_code", nullable = false, length = 50, unique = true)
    private String controlCode; // e.g., "CC1.1.1"

    @Column(name = "control_objective", columnDefinition = "TEXT")
    private String controlObjective;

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

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_department_id")
    private Department assignedDepartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_user_id")
    private User assignedTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private ControlStatus status;

    public enum ControlStatus{

        NOT_STARTED,
        IN_PROGRESS,
        AUDIT_READY,
        APPROVED

    }

    @PrePersist
    protected void onCreate() {

        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();

        if(status == null)
            status = ControlStatus.NOT_STARTED;

    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}