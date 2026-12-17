package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.audit.AuditEvent;
import com.nucleusteq.isms.exceptionhandler.AuditLogWriteException;
import com.nucleusteq.isms.model.AuditLog;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.AuditLogRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;
    private final UserRepository userRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            String entityType,
            Long entityId,
            Long organizationId,
            String action,
            String reason,
            Map<String, Object> oldValues,
            Map<String, Object> newValues
    ) {
        record(new AuditEvent(entityType, entityId, organizationId, action, reason, null,
                oldValues, newValues));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEvent event) {
        Objects.requireNonNull(event, "Audit event is required");
        if (event.entityType() == null || event.entityType().isBlank()
                || event.entityId() == null
                || event.action() == null || event.action().isBlank()) {
            throw new IllegalArgumentException("Invalid audit log data");
        }

        Long actorUserId = event.actorUserId() != null
                ? event.actorUserId()
                : AuthorizationContextHolder.getCurrentUserId();
        User actor = actorUserId == null
                ? null
                : userRepository.findById(actorUserId).orElse(null);

        AuditLog log = new AuditLog();
        log.setEntityType(event.entityType());
        log.setEntityId(event.entityId());
        log.setOrganizationId(event.organizationId() != null
                ? event.organizationId()
                : actor != null && actor.getOrganization() != null
                  ? actor.getOrganization().getId()
                  : null);
        log.setAction(event.action());
        log.setReason(event.reason());
        log.setPerformedBy(actor);
        log.setOldValues(event.oldValues());
        log.setNewValues(event.newValues());

        // Flush pending entity changes before inserting the audit row so entity-level
        // DataIntegrityViolationExceptions are not masked as AuditLogWriteException (500).
        repository.flush();
        try {
            repository.saveAndFlush(log);
        } catch (DataAccessException exception) {
            throw new AuditLogWriteException("Could not persist audit log record", exception);
        }
    }

    public static Map<String, Object> values(Object... entries) {
        if (entries.length % 2 != 0) {
            throw new IllegalArgumentException("Audit values must be key/value pairs");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < entries.length; i += 2) {
            values.put(Objects.toString(entries[i]), entries[i + 1]);
        }
        return values;
    }

    @Transactional(propagation = Propagation.MANDATORY)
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
    ) {
        if (entityType == null || entityId == null || action == null) {
            throw new IllegalArgumentException("Invalid audit log data");
        }

        Map<String, Object> oldValues = new HashMap<>();
        if (oldName != null) oldValues.put("name", oldName);
        if (oldDescription != null) oldValues.put("description", oldDescription);
        if (oldStatus != null) oldValues.put("status", oldStatus);
        Map<String, Object> newValues = new HashMap<>();
        if (newName != null) newValues.put("name", newName);
        if (newDescription != null) newValues.put("description", newDescription);
        if (newStatus != null) newValues.put("status", newStatus);

        User actor = userId == null ? null : userRepository.findById(userId).orElse(null);
        Long organizationId = actor != null && actor.getOrganization() != null
                ? actor.getOrganization().getId()
                : null;
        record(new AuditEvent(entityType, entityId, organizationId, action, reason, userId,
                oldValues.isEmpty() ? null : oldValues,
                newValues.isEmpty() ? null : newValues));
    }
}