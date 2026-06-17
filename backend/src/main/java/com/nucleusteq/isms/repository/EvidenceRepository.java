package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    List<Evidence> findAllByProjectControlId(Long projectControlId);
}
