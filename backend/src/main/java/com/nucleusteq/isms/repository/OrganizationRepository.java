package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.enums.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrganizationRepository
        extends JpaRepository<Organization, Long>,
        JpaSpecificationExecutor<Organization> {
    long countByStatus(Status status);

    boolean existsByName(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}