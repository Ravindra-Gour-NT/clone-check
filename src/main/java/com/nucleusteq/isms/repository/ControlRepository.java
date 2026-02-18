package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ControlRepository extends JpaRepository<Control, Long> {

    Optional<Control> findByControlCode(String controlCode);

    List<Control> findByStatus(Control.ControlStatus status);

    List<Control> findByPolicyPolicyId(Long policyId);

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

}