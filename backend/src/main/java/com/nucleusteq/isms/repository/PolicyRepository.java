package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Policy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
    Optional<Policy> findByNameAndVersion(String name, String version);
}