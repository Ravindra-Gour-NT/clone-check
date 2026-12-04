package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

@Repository
public interface TrustServicesCriteriaRepository
        extends JpaRepository<TrustServicesCriteria, Long> {

    List<TrustServicesCriteria> findByPolicy_PolicyId(Long policyId);

    @Query("SELECT DISTINCT t FROM TrustServicesCriteria t LEFT JOIN FETCH t.policy LEFT JOIN FETCH t.createdBy LEFT JOIN FETCH t.updatedBy")
    List<TrustServicesCriteria> findAllWithAssociations();

    @Query("SELECT DISTINCT t FROM TrustServicesCriteria t LEFT JOIN FETCH t.policy LEFT JOIN FETCH t.createdBy LEFT JOIN FETCH t.updatedBy WHERE t.policy.policyId = :policyId")
    List<TrustServicesCriteria> findByPolicyIdWithAssociations(@Param("policyId") Long policyId);

    @Query("SELECT DISTINCT t FROM TrustServicesCriteria t LEFT JOIN FETCH t.policy LEFT JOIN FETCH t.createdBy LEFT JOIN FETCH t.updatedBy WHERE t.trustServicesCriteriaId = :id")
    Optional<TrustServicesCriteria> findByIdWithAssociations(@Param("id") Long id);

    @Query("SELECT DISTINCT t FROM TrustServicesCriteria t LEFT JOIN FETCH t.policy LEFT JOIN FETCH t.createdBy LEFT JOIN FETCH t.updatedBy WHERE t.trustServicesCriteriaId IN :ids")
    List<TrustServicesCriteria> findByIdsWithAssociations(@Param("ids") Collection<Long> ids);

    @Query("SELECT DISTINCT t FROM TrustServicesCriteria t LEFT JOIN FETCH t.policy LEFT JOIN FETCH t.createdBy LEFT JOIN FETCH t.updatedBy WHERE t.policy.policyId IN :policyIds")
    List<TrustServicesCriteria> findByPolicyIdsWithAssociations(@Param("policyIds") Collection<Long> policyIds);
}