package com.ccmms.audit;

import com.ccmms.identity.CcmmsUserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(String action, String targetType, String targetId,
                       Object before, Object after, String reason) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        CcmmsUserPrincipal actor = authentication != null
                && authentication.getPrincipal() instanceof CcmmsUserPrincipal principal
                ? principal : null;
        auditLogRepository.save(new AuditLog(
                actor == null ? null : actor.userId(),
                actor == null ? null : actor.username(),
                action,
                targetType,
                targetId,
                toJson(before),
                toJson(after),
                reason));
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize audit state", ex);
        }
    }
}
