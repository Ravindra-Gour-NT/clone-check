package com.nucleusteq.isms.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import com.nucleusteq.isms.model.ControlFamily;

public interface ControlFamilyRepository
        extends JpaRepository<ControlFamily, Long> {

    boolean existsByPolicyIdAndName(Long policyId, String name);
}