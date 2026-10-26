package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Policy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
    Optional<Policy> findByNameAndVersion(String name, String version);

    @Query("SELECT DISTINCT p FROM Policy p LEFT JOIN FETCH p.createdBy LEFT JOIN FETCH p.updatedBy LEFT JOIN FETCH p.controls")
    List<Policy> findAllWithAssociations();

    @Query("SELECT DISTINCT p FROM Policy p LEFT JOIN FETCH p.createdBy LEFT JOIN FETCH p.updatedBy LEFT JOIN FETCH p.controls WHERE p.policyId = :id")
    Optional<Policy> findByIdWithAssociations(@Param("id") Long id);
}