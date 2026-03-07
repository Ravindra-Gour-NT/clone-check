package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlEvidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ControlEvidenceRepository extends JpaRepository<ControlEvidence, Long> {

    List<ControlEvidence> findByControlControlIdOrderByTypeAscSortOrderAsc(Long controlId);

    void deleteByControlControlId(Long controlId);
}
