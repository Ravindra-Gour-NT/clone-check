package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;

public interface ControlFamiliesRepository
        extends JpaRepository<ControlFamilies, Long> {

    // Get control groups by policy
    List<ControlFamilies> findByPolicy(Policy policy);

    // Get control groups by policyId
    List<ControlFamilies> findByPolicyPolicyId(Long policyId);

    // Get control groups by Trust Services Criteria
    List<ControlFamilies> findByTrustServicesCriteria(
            TrustServicesCriteria trustServicesCriteria
    );

    boolean existsByPolicyPolicyIdAndName(Long policyId, String name);

    @Query("""
SELECT cf FROM ControlFamilies cf
LEFT JOIN FETCH cf.policy
LEFT JOIN FETCH cf.createdBy
LEFT JOIN FETCH cf.updatedBy
""")
    List<ControlFamilies> findAllWithAssociations();

    @Query("""
SELECT DISTINCT cf FROM ControlFamilies cf
LEFT JOIN FETCH cf.policy
LEFT JOIN FETCH cf.trustServicesCriteria
LEFT JOIN FETCH cf.createdBy
LEFT JOIN FETCH cf.updatedBy
WHERE cf.controlFamilyId IN :ids
""")
    List<ControlFamilies> findByIdsWithAssociations(Collection<Long> ids);

    @Query("""
SELECT DISTINCT cf FROM ControlFamilies cf
LEFT JOIN FETCH cf.policy
LEFT JOIN FETCH cf.trustServicesCriteria
LEFT JOIN FETCH cf.createdBy
LEFT JOIN FETCH cf.updatedBy
WHERE cf.policy.policyId IN :policyIds
""")
    List<ControlFamilies> findByPolicyIdsWithAssociations(Collection<Long> policyIds);

    @Query("""
            SELECT family.controlFamilyId AS id,
                   family.name AS name,
                   creator.userId AS createdByUserId
            FROM ControlFamilies family
            JOIN family.createdBy creator
            WHERE family.controlFamilyId IN :ids
            """)
    List<DashboardCatalogProjection> findDashboardEntriesByIds(
            @Param("ids") Collection<Long> ids);

    @Query("""
            SELECT family.controlFamilyId AS id,
                   family.name AS name,
                   creator.userId AS createdByUserId
            FROM ControlFamilies family
            JOIN family.createdBy creator
            WHERE family.policy.policyId IN :policyIds
            """)
    List<DashboardCatalogProjection> findDashboardEntriesByPolicyIds(
            @Param("policyIds") Collection<Long> policyIds);

    @Query("""
            SELECT family.controlFamilyId AS id,
                   family.name AS name,
                   creator.userId AS createdByUserId
            FROM ControlFamilies family
            JOIN family.createdBy creator
            JOIN family.policy policy
            JOIN policy.createdBy policyCreator
            WHERE policy.organization IS NULL
              AND policyCreator.organization IS NULL
              AND creator.organization IS NULL
            """)
    List<DashboardCatalogProjection> findPortalDashboardEntries();

    @Query("""
SELECT COUNT(c)
FROM Control c
WHERE c.controlFamilies.controlFamilyId = :familyId
""")
    long countControlsByFamilyId(Long familyId);
}
