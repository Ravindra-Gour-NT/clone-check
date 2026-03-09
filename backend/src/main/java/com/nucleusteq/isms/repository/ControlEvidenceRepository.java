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
    @Query(value = "SELECT control_id, COUNT(*), COALESCE(SUM(CASE WHEN attachment_file_key IS NOT NULL AND TRIM(attachment_file_key) <> '' THEN 1 ELSE 0 END), 0) FROM control_evidence WHERE control_id IN :ids GROUP BY control_id", nativeQuery = true)
    List<Object[]> countAndAttachmentByControlIdIn(@Param("ids") List<Long> ids);
}
