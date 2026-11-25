package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.StatusHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StatusHistoryRepository extends JpaRepository<StatusHistory, Long> {

    @EntityGraph(attributePaths = {"changedBy"})
    List<StatusHistory> findByProjectControlIdOrderByChangedAtDesc(Long projectControlId);
}
