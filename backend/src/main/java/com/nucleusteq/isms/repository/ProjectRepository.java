package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends
        JpaRepository<Project, Long>,
        JpaSpecificationExecutor<Project> {

    @Override
    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findAll(Pageable pageable);

    /** Non-paginated — use only when full list is required (e.g. export) */
    List<Project> findByOrganizationId(Long organizationId);

    /** Paginated with eager fetches to avoid N+1 on organization and createdBy */
    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByOrganizationId(Long organizationId, Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByStatus(String status, Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByOrganizationIdAndStatus(
            Long organizationId,
            String status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByStatusNot(String status, Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByOrganizationIdAndStatusNot(
            Long organizationId,
            String status,
            Pageable pageable
    );

    @Override
    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findAll(Specification<Project> specification, Pageable pageable);

    Optional<Project> findByOrganizationIdAndName(Long organizationId, String name);

    boolean existsByOrganizationIdAndName(Long organizationId, String name);

    boolean existsByOrganizationId(Long organizationId);

    @Query("""
            SELECT DISTINCT p.organization.id
            FROM Project p
            WHERE p.organization.id IN :organizationIds
            """)
    List<Long> findOrganizationIdsWithProjects(
            @Param("organizationIds") Collection<Long> organizationIds
    );

    boolean existsByName(String name);
}
