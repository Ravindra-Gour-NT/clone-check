package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}