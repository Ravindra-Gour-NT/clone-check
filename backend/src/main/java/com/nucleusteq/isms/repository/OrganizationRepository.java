package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OrganizationRepository
        extends JpaRepository<Organization, Long>,
        JpaSpecificationExecutor<Organization> {

    boolean existsByName(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    @Query("SELECT organization.status, COUNT(organization) "
            + "FROM Organization organization GROUP BY organization.status")
    List<Object[]> countOrganizationsByStatus();
}