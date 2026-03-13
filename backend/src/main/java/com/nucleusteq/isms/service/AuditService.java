package com.nucleusteq.isms.service;

import com.nucleusteq.isms.model.AuditLog;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.AuditLogRepository;
import com.nucleusteq.isms.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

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

        log.setOldName(oldName);
        log.setNewName(newName);

        log.setOldDescription(oldDescription);
        log.setNewDescription(newDescription);

        log.setOldStatus(oldStatus);
        log.setNewStatus(newStatus);

        repository.save(log);
    }
}