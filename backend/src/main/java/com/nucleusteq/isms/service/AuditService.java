package com.nucleusteq.isms.service;

import com.nucleusteq.isms.model.AuditLog;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.AuditLogRepository;
import com.nucleusteq.isms.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;
    private final UserRepository userRepository;

    public void log(
            String entityType,
            Long entityId,
            String action,
            String reason,
            Long userId,

            String oldName,
            String newName,

            String oldDescription,
            String newDescription,

            String oldStatus,
            String newStatus
    ){
        if(entityType == null || entityId == null || action == null){
            throw new IllegalArgumentException("Invalid audit log data");
        }

        User user = userRepository.findById(userId)
                .orElse(null);

        AuditLog log = new AuditLog();

        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setAction(action);
        log.setReason(reason);
        log.setPerformedBy(user);

        // Build oldValues map
        Map<String, Object> oldValues = new HashMap<>();
        if (oldName != null) oldValues.put("name", oldName);
        if (oldDescription != null) oldValues.put("description", oldDescription);
        if (oldStatus != null) oldValues.put("status", oldStatus);
        log.setOldValues(!oldValues.isEmpty() ? oldValues : null);

        // Build newValues map
        Map<String, Object> newValues = new HashMap<>();
        if (newName != null) newValues.put("name", newName);
        if (newDescription != null) newValues.put("description", newDescription);
        if (newStatus != null) newValues.put("status", newStatus);
        log.setNewValues(!newValues.isEmpty() ? newValues : null);

        repository.save(log);
    }
}