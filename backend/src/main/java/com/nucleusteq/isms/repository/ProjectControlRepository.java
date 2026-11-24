package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectControl;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectControlRepository extends JpaRepository<ProjectControl, Long> {

    @EntityGraph(attributePaths = {
            "control",
            "assignedDept"
    })
    List<ProjectControl> findByProject_IdOrderById(Long projectId);

    @EntityGraph(attributePaths = {
            "control",
            "control.controlFamilies",
            "assignedDept"
    })
    Optional<ProjectControl> findByIdAndProject_Id(Long id, Long projectId);

    boolean existsByProject_IdAndControl_ControlId(Long projectId, Long controlId);

    @Query("""
            SELECT DISTINCT c.controlId
            FROM ProjectControl pc
            JOIN pc.control c
            WHERE pc.project.id = :projectId
            """)
    List<Long> findControlIdsByProjectId(@Param("projectId") Long projectId);
}
