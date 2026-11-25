package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Evidence;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    @EntityGraph(attributePaths = {"uploadedBy"})
    List<Evidence> findByProjectControlIdOrderByUploadedAtDesc(Long projectControlId);

    long countByProjectControlId(Long projectControlId);
}
