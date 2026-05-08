package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "template_controls")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TemplateControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private ProjectTemplate template;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "control_library_id", nullable = false)
    private ControlsLibrary controlLibrary;
}
