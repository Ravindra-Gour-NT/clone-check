package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectRepository
        extends JpaRepository<Project, Long> {

    List<Project> findByOrganizationId(Long organizationId);

    boolean existsByName(String name);
}