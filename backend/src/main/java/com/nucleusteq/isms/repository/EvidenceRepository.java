package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Evidence;
import com.nucleusteq.isms.enums.EvidenceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    @EntityGraph(attributePaths = {"uploadedBy"})
    List<Evidence> findByProjectControlIdAndEvidenceStatusOrderByUploadedAtDesc(
            Long projectControlId, EvidenceStatus evidenceStatus);

    @EntityGraph(attributePaths = {"uploadedBy", "evidencePoint"})
    List<Evidence> findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
            Long projectControlId, EvidenceStatus evidenceStatus);

    long countByProjectControlIdAndEvidenceStatus(Long projectControlId, EvidenceStatus evidenceStatus);

    java.util.Optional<Evidence> findFirstByProjectControlIdAndEvidenceStatusOrderByUploadedAtDesc(
            Long projectControlId, EvidenceStatus evidenceStatus);

    java.util.Optional<Evidence> findByIdAndProjectControlIdAndEvidenceStatus(
            Long id, Long projectControlId, EvidenceStatus evidenceStatus);

    List<Evidence> findByProjectControlIdInAndEvidenceStatusOrderByUploadedAtDesc(
            List<Long> projectControlIds, EvidenceStatus evidenceStatus);

    List<Evidence> findByProjectControlIdAndEvidenceStatus(Long projectControlId, EvidenceStatus evidenceStatus);

    long countByProjectControlIdInAndEvidenceStatus(List<Long> projectControlIds, EvidenceStatus evidenceStatus);

    @Query("""
            SELECT e.projectControl.id, COUNT(e.id)
            FROM Evidence e
            WHERE e.projectControl.id IN :projectControlIds
              AND e.evidenceStatus = :evidenceStatus
            GROUP BY e.projectControl.id
            """)
    List<Object[]> countByProjectControlIdsAndEvidenceStatus(
            @Param("projectControlIds") List<Long> projectControlIds,
            @Param("evidenceStatus") EvidenceStatus evidenceStatus);

    @Query("""
            SELECT DISTINCT e.projectControl.controlLibrary.code, e.evidencePoint.id
            FROM Evidence e
            WHERE e.organization.id = :organizationId
              AND e.projectControl.controlLibrary.code IN :controlCodes
              AND e.projectControl.project.status <> 'ARCHIVED'
              AND e.evidencePoint IS NOT NULL
              AND e.evidenceStatus = com.nucleusteq.isms.enums.EvidenceStatus.SUBMITTED
            """)
    List<Object[]> findDistinctSubmittedEvidencePointsByControlCode(
            @Param("organizationId") Long organizationId,
            @Param("controlCodes") java.util.Collection<String> controlCodes);
}
