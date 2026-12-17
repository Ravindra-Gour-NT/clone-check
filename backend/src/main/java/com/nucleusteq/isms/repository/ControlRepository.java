package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface ControlRepository extends JpaRepository<Control, Long> {

    Optional<Control> findByControlCode(String controlCode);

    Optional<Control> findByControlCodeAndOrganization_Id(String controlCode, Long organizationId);

    @Query("""
        SELECT DISTINCT c FROM Control c
        LEFT JOIN FETCH c.policy
        LEFT JOIN FETCH c.controlFamilies
        LEFT JOIN FETCH c.trustServicesCriteria
        WHERE c.controlCode IN :codes
          AND c.organization.id = :organizationId
          AND c.isDeleted = false
        """)
    List<Control> findByControlCodesAndOrganizationIdWithAssociations(
            @Param("codes") Collection<String> codes,
            @Param("organizationId") Long organizationId);

    Optional<Control> findByControlCodeAndOrganizationIsNull(String controlCode);

    Optional<Control> findBySourceControl_ControlIdAndOrganization_Id(
            Long sourceControlId, Long organizationId);

    boolean existsByControlCodeAndSourceControlIsNull(String controlCode);

    List<Control> findByStatus(Control.ControlStatus status);

    List<Control> findByPolicyPolicyId(Long policyId);

    @Query("SELECT DISTINCT c FROM Control c LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria WHERE c.policy.policyId = :policyId")
    List<Control> findByPolicyPolicyIdWithAssociations(@Param("policyId") Long policyId);

    @Query("SELECT DISTINCT c FROM Control c LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria LEFT JOIN FETCH c.departmentScopes WHERE c.policy.policyId IN :policyIds AND c.isDeleted = false")
    List<Control> findByPolicyIdsWithAssociations(@Param("policyIds") Collection<Long> policyIds);

    @Query("""
        SELECT DISTINCT c FROM Control c
        LEFT JOIN FETCH c.policy
        LEFT JOIN FETCH c.controlFamilies
        LEFT JOIN FETCH c.trustServicesCriteria
        LEFT JOIN FETCH c.createdBy
        JOIN FETCH c.departmentScopes scopedDepartment
        WHERE scopedDepartment.id IN :departmentIds
          AND c.isDeleted = false
        """)
    List<Control> findByDepartmentScopesWithAssociations(
            @Param("departmentIds") Collection<Long> departmentIds);

    @Query("""
        SELECT DISTINCT c FROM Control c
        LEFT JOIN FETCH c.policy
        LEFT JOIN FETCH c.controlFamilies
        LEFT JOIN FETCH c.trustServicesCriteria
        LEFT JOIN FETCH c.createdBy
        LEFT JOIN FETCH c.departmentScopes
        WHERE c.createdBy.organization.id = :organizationId
        AND c.policy.policyId IN :policyIds
        AND c.departmentScopes IS EMPTY
        AND c.isDeleted = false
        """)
    List<Control> findOrganizationCreatedControlsByPolicyIdsWithAssociations(
            @Param("organizationId") Long organizationId,
            @Param("policyIds") Collection<Long> policyIds);

    @Query("SELECT DISTINCT c FROM Control c LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria LEFT JOIN FETCH c.departmentScopes WHERE c.controlCode IN :codes")
    List<Control> findByControlCodesWithAssociations(@Param("codes") Collection<String> codes);

    List<Control> findByTrustServicesCriteria(
            TrustServicesCriteria trustServicesCriteria);

    List<Control> findByControlFamilies(
            ControlFamilies controlFamilies);

    List<Control> findByIsActive(Boolean isActive);

    // Filter by policy + status
    List<Control> findByPolicyPolicyIdAndStatus(Long policyId, Control.ControlStatus status);

    // Filter by family
    List<Control> findByControlFamiliesControlFamilyId(Long familyId);

    // Filter by criteria
    List<Control> findByTrustServicesCriteriaTrustServicesCriteriaId(Long criteriaId);

    // Filter by active + policy
    List<Control> findByPolicyPolicyIdAndIsActive(Long policyId, Boolean isActive);

    @Query("""
        SELECT c
        FROM Control c
        WHERE c.policy.policyId = :policyId
        AND c.isActive = true
    """)
    List<Control> findActiveControlsByPolicy(
            @Param("policyId") Long policyId
    );

    // Search API
    @Query("""
        SELECT c
        FROM Control c
        WHERE LOWER(c.controlCode)
        LIKE LOWER(CONCAT('%', :keyword, '%'))
        OR LOWER(c.controlStatement)
        LIKE LOWER(CONCAT('%', :keyword, '%'))
    """)
    List<Control> searchControls(
            @Param("keyword") String keyword
    );

    @Query("""
        SELECT DISTINCT c FROM Control c
        LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria
        WHERE LOWER(c.controlCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
        OR LOWER(c.controlStatement) LIKE LOWER(CONCAT('%', :keyword, '%'))
    """)
    List<Control> searchControlsWithAssociations(@Param("keyword") String keyword);

    @Query("SELECT DISTINCT c FROM Control c LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria WHERE c.status = :status")
    List<Control> findByStatusWithAssociations(@Param("status") Control.ControlStatus status);

    /** Load all controls with policy, family and TSC fetched in one query to avoid N+1. */
    @Query("SELECT DISTINCT c FROM Control c LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria LEFT JOIN FETCH c.departmentScopes")
    List<Control> findAllWithAssociations();

    @Query("""
        SELECT DISTINCT
            c.controlId AS controlId,
            c.controlCode AS controlCode,
            c.isActive AS isActive,
            p.policyId AS policyId,
            family.controlFamilyId AS familyId,
            criteria.trustServicesCriteriaId AS criteriaId
        FROM Control c
        LEFT JOIN c.policy p
        LEFT JOIN c.controlFamilies family
        LEFT JOIN c.trustServicesCriteria criteria
        WHERE c.departmentScopes IS EMPTY
          AND c.isDeleted = false
          AND c.createdBy.organization IS NULL
          AND (p IS NULL OR (p.organization IS NULL AND p.createdBy.organization IS NULL))
        """)
    List<DashboardControlProjection> findPortalDashboardRows();

    @Query("""
        SELECT DISTINCT
            c.controlId AS controlId,
            c.controlCode AS controlCode,
            c.isActive AS isActive,
            p.policyId AS policyId,
            family.controlFamilyId AS familyId,
            criteria.trustServicesCriteriaId AS criteriaId
        FROM Control c
        LEFT JOIN c.policy p
        LEFT JOIN c.controlFamilies family
        LEFT JOIN c.trustServicesCriteria criteria
        WHERE p.policyId IN :policyIds
          AND c.departmentScopes IS EMPTY
          AND c.isDeleted = false
        """)
    List<DashboardControlProjection> findDashboardRowsByPolicyIds(
            @Param("policyIds") Collection<Long> policyIds);

    @Query("""
        SELECT DISTINCT
            c.controlId AS controlId,
            c.controlCode AS controlCode,
            c.isActive AS isActive,
            p.policyId AS policyId,
            family.controlFamilyId AS familyId,
            criteria.trustServicesCriteriaId AS criteriaId
        FROM Control c
        LEFT JOIN c.policy p
        LEFT JOIN c.controlFamilies family
        LEFT JOIN c.trustServicesCriteria criteria
        WHERE c.controlCode IN :codes
          AND c.departmentScopes IS EMPTY
          AND c.isDeleted = false
        """)
    List<DashboardControlProjection> findDashboardRowsByControlCodes(
            @Param("codes") Collection<String> codes);

    @Query("""
        SELECT DISTINCT
            c.controlId AS controlId,
            c.controlCode AS controlCode,
            c.isActive AS isActive,
            p.policyId AS policyId,
            family.controlFamilyId AS familyId,
            criteria.trustServicesCriteriaId AS criteriaId
        FROM Control c
        LEFT JOIN c.policy p
        LEFT JOIN c.controlFamilies family
        LEFT JOIN c.trustServicesCriteria criteria
        WHERE c.controlCode IN :codes
          AND c.departmentScopes IS EMPTY
          AND c.isDeleted = false
          AND (c.organization.id = :organizationId
               OR (c.organization IS NULL AND NOT EXISTS (
                    SELECT override.controlId FROM Control override
                    WHERE override.controlCode = c.controlCode
                      AND override.organization.id = :organizationId
                      AND override.sourceControl IS NOT NULL
                      AND override.isDeleted = false
               )))
        """)
    List<DashboardControlProjection> findDashboardRowsByOrganizationAndControlCodes(
            @Param("organizationId") Long organizationId,
            @Param("codes") Collection<String> codes);

    @Query("""
        SELECT DISTINCT
            c.controlId AS controlId,
            c.controlCode AS controlCode,
            c.isActive AS isActive,
            p.policyId AS policyId,
            family.controlFamilyId AS familyId,
            criteria.trustServicesCriteriaId AS criteriaId
        FROM Control c
        LEFT JOIN c.policy p
        LEFT JOIN c.controlFamilies family
        LEFT JOIN c.trustServicesCriteria criteria
        JOIN c.departmentScopes scopedDepartment
        WHERE scopedDepartment.id IN :departmentIds
          AND c.isDeleted = false
        """)
    List<DashboardControlProjection> findDashboardRowsByDepartmentIds(
            @Param("departmentIds") Collection<Long> departmentIds);

    @Query("""
        SELECT DISTINCT
            c.controlId AS controlId,
            c.controlCode AS controlCode,
            c.isActive AS isActive,
            p.policyId AS policyId,
            family.controlFamilyId AS familyId,
            criteria.trustServicesCriteriaId AS criteriaId
        FROM Control c
        LEFT JOIN c.policy p
        LEFT JOIN c.controlFamilies family
        LEFT JOIN c.trustServicesCriteria criteria
        WHERE c.createdBy.organization.id = :organizationId
          AND p.policyId IN :policyIds
          AND c.departmentScopes IS EMPTY
          AND c.isDeleted = false
          AND c.sourceControl IS NULL
        """)
    List<DashboardControlProjection> findOrganizationDashboardRows(
            @Param("organizationId") Long organizationId,
            @Param("policyIds") Collection<Long> policyIds);

    @Query("SELECT DISTINCT c FROM Control c LEFT JOIN FETCH c.policy LEFT JOIN FETCH c.controlFamilies LEFT JOIN FETCH c.trustServicesCriteria LEFT JOIN FETCH c.departmentScopes WHERE c.controlId = :id")
    Optional<Control> findByIdWithAssociations(@Param("id") Long id);

    boolean existsByTrustServicesCriteria_TrustServicesCriteriaId(Long trustServicesCriteriaId);

    long countByTrustServicesCriteria_TrustServicesCriteriaId(Long trustServicesCriteriaId);

    @Query("""
SELECT DISTINCT c FROM Control c
LEFT JOIN FETCH c.policy
LEFT JOIN FETCH c.controlFamilies
LEFT JOIN FETCH c.trustServicesCriteria
WHERE (:policyId IS NULL OR c.policy.policyId = :policyId)
AND (:familyId IS NULL OR c.controlFamilies.controlFamilyId = :familyId)
AND (:criteriaId IS NULL OR c.trustServicesCriteria.trustServicesCriteriaId = :criteriaId)
AND (:status IS NULL OR c.status = :status)
AND (:isActive IS NULL OR c.isActive = :isActive)
""")
    List<Control> findControlsWithFilters(
            Long policyId,
            Long familyId,
            Long criteriaId,
            Control.ControlStatus status,
            Boolean isActive
    );
}