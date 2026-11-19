package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectTemplateRepository extends JpaRepository<ProjectTemplate, Long> {

    /**
     * Find project template by name
     */
    Optional<ProjectTemplate> findByName(String name);

    /**
     * Check if template exists by name
     */
    boolean existsByName(String name);

    /**
     * Find all active templates
     */
    List<ProjectTemplate> findAllByIsActiveTrue();

    /**
     * Find templates by framework
     */
    List<ProjectTemplate> findByFramework(String framework);

    /**
     * Find active templates by framework
     */
    List<ProjectTemplate> findByFrameworkAndIsActiveTrue(String framework);

    /**
     * Count active templates
     */
    long countByIsActiveTrue();

    /**
     * Get all templates with their associated controls (eager loaded)
     */
    @Query("SELECT DISTINCT pt FROM ProjectTemplate pt LEFT JOIN FETCH pt.controls")
    List<ProjectTemplate> findAllWithControls();

    /**
     * Get template by ID with associated controls (eager loaded)
     */
    @Query("SELECT DISTINCT pt FROM ProjectTemplate pt LEFT JOIN FETCH pt.controls WHERE pt.id = :id")
    Optional<ProjectTemplate> findByIdWithControls(@Param("id") Long id);
}