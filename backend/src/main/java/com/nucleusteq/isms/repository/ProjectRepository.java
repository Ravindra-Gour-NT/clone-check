package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface ProjectRepository
        extends JpaRepository<Project, Long> {

    @Override
    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "template", "createdBy"})
    Page<Project> findByOrganizationId(Long organizationId, Pageable pageable);

    boolean existsByName(String name);
}