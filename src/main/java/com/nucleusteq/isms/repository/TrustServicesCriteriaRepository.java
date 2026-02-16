package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.model.Framework;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

// Trust Services Criteria Repository
@Repository
public interface TrustServicesCriteriaRepository extends JpaRepository<TrustServicesCriteria, Long> {
    List<TrustServicesCriteria> findByFramework(Framework framework);
    List<TrustServicesCriteria> findByFrameworkFrameworkId(Long frameworkId);
}