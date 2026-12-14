package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Evidence;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    @EntityGraph(attributePaths = {"uploadedBy"})
    List<Evidence> findByProjectControlIdOrderByUploadedAtDesc(Long projectControlId);

    long countByProjectControlId(Long projectControlId);

    @Query("""
            SELECT e.projectControl.id, COUNT(e.id)
            FROM Evidence e
            WHERE e.projectControl.id IN :projectControlIds
            GROUP BY e.projectControl.id
            """)
    List<Object[]> countByProjectControlIds(@Param("projectControlIds") List<Long> projectControlIds);
}
