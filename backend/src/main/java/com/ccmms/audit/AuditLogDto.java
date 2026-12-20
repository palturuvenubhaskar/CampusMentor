package com.ccmms.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditLogDto(
        UUID id,
        String actorUsername,
        String action,
        String targetType,
        String targetId,
        String beforeState,
        String afterState,
        String reason,
        Instant createdAt
) {
    public static AuditLogDto from(AuditLog log) {
        return new AuditLogDto(
                log.getId(),
                log.getActorUsername(),
                log.getAction(),
                log.getTargetType(),
                log.getTargetId(),
                log.getBeforeState(),
                log.getAfterState(),
                log.getReason(),
                log.getCreatedAt());
    }
}
