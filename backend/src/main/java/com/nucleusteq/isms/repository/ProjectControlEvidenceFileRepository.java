package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectControlEvidenceFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface ProjectControlEvidenceFileRepository
        extends JpaRepository<ProjectControlEvidenceFile, Long> {

    List<ProjectControlEvidenceFile> findByProjectControlIdAndControlEvidenceIdOrderByCreatedAtDesc(
            Long projectControlId,
            Long controlEvidenceId);

    List<ProjectControlEvidenceFile> findByProjectControlIdAndControlEvidenceIdInOrderByCreatedAtDesc(
            Long projectControlId,
            Collection<Long> controlEvidenceIds);

    Optional<ProjectControlEvidenceFile> findByIdAndProjectControlIdAndControlEvidenceId(
            Long id,
            Long projectControlId,
            Long controlEvidenceId);

    Optional<ProjectControlEvidenceFile> findByIdAndProjectControlIdAndControlEvidenceIdIn(
            Long id,
            Long projectControlId,
            Collection<Long> controlEvidenceIds);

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

    @Query("""
            SELECT file.projectControl.controlLibrary.code,
                   COUNT(DISTINCT file.controlEvidence.id)
            FROM ProjectControlEvidenceFile file
            WHERE file.projectControl.organization.id = :organizationId
              AND file.projectControl.controlLibrary.code IN :controlCodes
              AND file.projectControl.project.status <> 'ARCHIVED'
            GROUP BY file.projectControl.controlLibrary.code
            """)
    List<Object[]> countDistinctEvidencePointsWithFilesByControlCode(
            @Param("organizationId") Long organizationId,
            @Param("controlCodes") Collection<String> controlCodes);

    @Query("""
            SELECT DISTINCT file.projectControl.controlLibrary.code, file.controlEvidence.id
            FROM ProjectControlEvidenceFile file
            WHERE file.projectControl.organization.id = :organizationId
              AND file.projectControl.controlLibrary.code IN :controlCodes
              AND file.projectControl.project.status <> 'ARCHIVED'
            """)
    List<Object[]> findDistinctEvidencePointsWithFilesByControlCode(
            @Param("organizationId") Long organizationId,
            @Param("controlCodes") Collection<String> controlCodes);
}
