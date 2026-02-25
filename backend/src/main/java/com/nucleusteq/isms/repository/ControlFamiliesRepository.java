package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
