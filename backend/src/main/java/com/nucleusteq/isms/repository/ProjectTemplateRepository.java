package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectTemplateRepository extends JpaRepository<ProjectTemplate, Long> {

    Optional<ProjectTemplate> findByName(String name);

    boolean existsByName(String name);

    boolean existsByNameIgnoreCaseAndVersion(String name, String version);

    boolean existsByNameIgnoreCaseAndVersionAndIdNot(String name, String version, Long id);

    List<ProjectTemplate> findByFrameworkIgnoreCase(String framework);

    List<ProjectTemplate> findByIsActiveTrue();

    List<ProjectTemplate> findByFrameworkIgnoreCaseAndIsActiveTrue(String framework);
}
