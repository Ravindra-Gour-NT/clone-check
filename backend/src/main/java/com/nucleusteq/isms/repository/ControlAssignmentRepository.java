package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ControlAssignmentRepository extends JpaRepository<ControlAssignment, Long> {

    @EntityGraph(attributePaths = {"department", "assignedBy"})
    List<ControlAssignment> findByProjectControlIdOrderByAssignedAtDesc(Long projectControlId);
}
