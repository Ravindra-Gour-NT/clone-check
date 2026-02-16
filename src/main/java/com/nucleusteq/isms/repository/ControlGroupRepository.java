package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

// Control Group Repository
@Repository
public interface ControlGroupRepository extends JpaRepository<ControlGroup, Long> {
    List<ControlGroup> findByFramework(Framework framework);
    List<ControlGroup> findByFrameworkFrameworkId(Long frameworkId);
    List<ControlGroup> findByTrustServicesCriteria(TrustServicesCriteria trustServicesCriteria);
}