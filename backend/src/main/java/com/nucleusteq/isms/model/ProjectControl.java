package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "project_controls")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "control_id", nullable = false)
    private Control control;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(name = "current_status", nullable = false, length = 50)
    private String currentStatus = "ALLOCATED_DEPT";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_dept_id")
    private Department assignedDept;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_user_id")
    private User assignedUser;

    @Column(name = "is_disabled", nullable = false)
    private Boolean isDisabled = false;

    @Column(name = "disable_reason", columnDefinition = "TEXT")
    private String disableReason;

    @Column(name = "scope_reason", columnDefinition = "TEXT")
    private String scopeReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "projectControl", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Evidence> evidenceList = new ArrayList<>();

    @OneToMany(mappedBy = "projectControl", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StatusHistory> statusHistory = new ArrayList<>();

    @OneToMany(mappedBy = "projectControl", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CollectorAssignment> collectorAssignments = new ArrayList<>();

    @OneToMany(mappedBy = "projectControl", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ControlAssignment> controlAssignments = new ArrayList<>();
}
