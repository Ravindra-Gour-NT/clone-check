package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Override
    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findAll(Pageable pageable);

    /** Non-paginated — use only when full list is required (e.g. export) */
    List<Project> findByOrganizationId(Long organizationId);

    /** Paginated with eager fetches to avoid N+1 on organization and createdBy */
    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByOrganizationId(Long organizationId, Pageable pageable);

    Optional<Project> findByOrganizationIdAndName(Long organizationId, String name);

    boolean existsByOrganizationIdAndName(Long organizationId, String name);

    boolean existsByName(String name);
}
