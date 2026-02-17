package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrustServicesCriteriaRepository
        extends JpaRepository<TrustServicesCriteria, Long> {

    List<TrustServicesCriteria> findByPolicyId(Long policyId);
}