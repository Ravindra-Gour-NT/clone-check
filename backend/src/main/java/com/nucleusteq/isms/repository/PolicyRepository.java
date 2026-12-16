package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Policy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
    Optional<Policy> findByNameAndVersion(String name, String version);

    List<Policy> findByOrganization_Id(Long organizationId);

    @Query("""
            SELECT p.policyId
            FROM Policy p
            WHERE p.organization.id = :organizationId
            """)
    List<Long> findDashboardPolicyIdsByOrganizationId(
            @Param("organizationId") Long organizationId);

    @Query("""
            SELECT COUNT(p)
            FROM Policy p
            WHERE p.organization IS NULL
              AND p.createdBy.organization IS NULL
            """)
    long countPortalDashboardPolicies();

    long countByPolicyIdIn(Collection<Long> policyIds);

    @Query("SELECT DISTINCT p FROM Policy p LEFT JOIN FETCH p.organization LEFT JOIN FETCH p.createdBy LEFT JOIN FETCH p.updatedBy LEFT JOIN FETCH p.controls")
    List<Policy> findAllWithAssociations();

    @Query("SELECT DISTINCT p FROM Policy p LEFT JOIN FETCH p.organization LEFT JOIN FETCH p.createdBy LEFT JOIN FETCH p.updatedBy LEFT JOIN FETCH p.controls WHERE p.policyId = :id")
    Optional<Policy> findByIdWithAssociations(@Param("id") Long id);

    @Query("SELECT DISTINCT p FROM Policy p LEFT JOIN FETCH p.organization LEFT JOIN FETCH p.createdBy LEFT JOIN FETCH p.updatedBy LEFT JOIN FETCH p.controls WHERE p.policyId IN :ids")
    List<Policy> findByPolicyIdInWithAssociations(@Param("ids") Collection<Long> ids);
}