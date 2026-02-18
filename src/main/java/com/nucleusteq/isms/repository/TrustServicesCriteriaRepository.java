package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustServicesCriteriaRepository
        extends JpaRepository<TrustServicesCriteria, Long> {

    // Get all criteria for a policy
    List<TrustServicesCriteria> findByPolicy(Policy policy);

    // Get all criteria using policyId
    List<TrustServicesCriteria> findByPolicyPolicyId(Long policyId);

}