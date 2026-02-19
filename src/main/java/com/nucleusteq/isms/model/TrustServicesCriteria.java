package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trust_services_criteria",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_tsc_policy_name",
                        columnNames = {"policy_id", "name"}
                )
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrustServicesCriteria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trust_services_criteria_id")
    private Long trustServicesCriteriaId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @Column(name = "name", nullable = false, length = 100)
    private String name; // e.g., "Security", "Availability", "Confidentiality"

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "status_enum")
    private StatusEnum status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne
    @JoinColumn(name="created_by", nullable=false)
    private User createdBy;

    @ManyToOne
    @JoinColumn(name="updated_by", nullable=false)
    private User updatedBy;

    @OneToMany(mappedBy = "trustServicesCriteria", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ControlFamilies> controlFamilies = new ArrayList<>();

    @OneToMany(mappedBy = "trustServicesCriteria", cascade = CascadeType.ALL)
    private List<Control> controls = new ArrayList<>();

    public enum StatusEnum {
        ACTIVE,
        INACTIVE
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}