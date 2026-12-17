package com.nucleusteq.isms.dto.audit;

import java.util.Map;

public record AuditEvent(
        String entityType,
        Long entityId,
        Long organizationId,
        String action,
        String reason,
        Long actorUserId,
        Map<String, Object> oldValues,
        Map<String, Object> newValues
) {
}
