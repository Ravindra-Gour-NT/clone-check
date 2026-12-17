package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "control_evidence")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "control_id", nullable = false)
    private Control control;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_evidence_id")
    private ControlEvidence sourceEvidence;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private EvidenceType type;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "attachment_file_key", length = 512)
    private String attachmentFileKey;

    public enum EvidenceType {
        PRIMARY,
        SUPPLEMENTARY
    }
}
