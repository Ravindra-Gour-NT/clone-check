package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ControlEvidenceRepository extends JpaRepository<ControlEvidence, Long> {

    List<ControlEvidence> findByControlControlIdOrderByTypeAscSortOrderAsc(Long controlId);

    void deleteByControlControlId(Long controlId);

    /** Returns [controlId, totalCount, countWithAttachment] for list views. Attachment = non-null, non-empty attachment_file_key. */
    @Query(value = """
    SELECT
        ce.control_id,
        COUNT(ce.id) as total,
        SUM(
            CASE
                WHEN EXISTS (
                    SELECT 1 FROM evidence_files ef
                    WHERE ef.control_evidence_id = ce.id
                )
                THEN 1
                ELSE 0
            END
        ) as with_files
    FROM control_evidence ce
    WHERE ce.control_id IN :ids
    GROUP BY ce.control_id
""", nativeQuery = true)
    List<Object[]> countAndAttachmentByControlIdIn(@Param("ids") List<Long> ids);
}