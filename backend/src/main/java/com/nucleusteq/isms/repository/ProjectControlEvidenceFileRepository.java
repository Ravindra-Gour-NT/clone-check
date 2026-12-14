package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectControlEvidenceFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectControlEvidenceFileRepository
        extends JpaRepository<ProjectControlEvidenceFile, Long> {

    List<ProjectControlEvidenceFile> findByProjectControlIdAndControlEvidenceIdOrderByCreatedAtDesc(
            Long projectControlId,
            Long controlEvidenceId);

    Optional<ProjectControlEvidenceFile> findByIdAndProjectControlIdAndControlEvidenceId(
            Long id,
            Long projectControlId,
            Long controlEvidenceId);

    @Query("""
            SELECT COUNT(DISTINCT file.controlEvidence.id)
            FROM ProjectControlEvidenceFile file
            WHERE file.projectControl.organization.id = :organizationId
              AND file.projectControl.controlLibrary.code = :controlCode
              AND file.projectControl.project.status <> 'ARCHIVED'
            """)
    long countDistinctEvidencePointsWithFiles(
            @Param("organizationId") Long organizationId,
            @Param("controlCode") String controlCode);
}
