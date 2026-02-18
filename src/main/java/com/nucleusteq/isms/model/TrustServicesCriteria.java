package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trust_services_criteria")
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

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}