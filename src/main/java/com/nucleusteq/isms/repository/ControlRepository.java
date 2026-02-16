package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

// Control Repository
@Repository
public interface ControlRepository extends JpaRepository<Control, Long> {
    Optional<Control> findByControlCode(String controlCode);
    List<Control> findByFramework(Framework framework);
    List<Control> findByStatus(Control.ControlStatus status);
    List<Control> findByFrameworkFrameworkId(Long frameworkId);
    List<Control> findByTrustServicesCriteria(TrustServicesCriteria trustServicesCriteria);
    List<Control> findByControlGroup(ControlGroup controlGroup);
    List<Control> findByIsActive(Boolean isActive);
    
    @Query("SELECT c FROM Control c WHERE c.framework.frameworkId = :frameworkId AND c.isActive = true")
    List<Control> findActiveControlsByFramework(@Param("frameworkId") Long frameworkId);
    
    @Query("SELECT c FROM Control c WHERE LOWER(c.controlCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(c.controlStatement) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Control> searchControls(@Param("keyword") String keyword);
}