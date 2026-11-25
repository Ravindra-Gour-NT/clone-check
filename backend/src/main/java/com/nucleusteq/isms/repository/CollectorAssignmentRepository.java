package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.CollectorAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CollectorAssignmentRepository extends JpaRepository<CollectorAssignment, Long> {

    @EntityGraph(attributePaths = {"user", "assignedBy"})
    List<CollectorAssignment> findByProjectControlIdOrderByAssignedAtDesc(Long projectControlId);
}
