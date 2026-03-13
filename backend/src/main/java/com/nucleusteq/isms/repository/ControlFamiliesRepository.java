package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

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
SELECT COUNT(c)
FROM Control c
WHERE c.controlFamilies.controlFamilyId = :familyId
""")
    long countControlsByFamilyId(Long familyId);
}
