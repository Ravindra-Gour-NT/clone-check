package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.EvidenceFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EvidenceFileRepository extends JpaRepository<EvidenceFile, Long> {

    List<EvidenceFile> findByControlEvidenceIdOrderByCreatedAtDesc(Long controlEvidenceId);

    Optional<EvidenceFile> findTopByControlEvidenceIdOrderByCreatedAtDesc(Long controlEvidenceId);

    void deleteByControlEvidenceId(Long controlEvidenceId);
}
