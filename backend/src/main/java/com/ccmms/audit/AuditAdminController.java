package com.ccmms.audit;

import com.ccmms.identity.AccessScopeService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit-logs")
public class AuditAdminController {

    private final AuditLogRepository auditLogRepository;
    private final AccessScopeService accessScopeService;

    public AuditAdminController(
            AuditLogRepository auditLogRepository, AccessScopeService accessScopeService) {
        this.auditLogRepository = auditLogRepository;
        this.accessScopeService = accessScopeService;
    }

    @GetMapping
    public List<AuditLogDto> list() {
        accessScopeService.requireAdmin();
        return auditLogRepository.findTop200ByOrderByCreatedAtDesc().stream()
                .map(AuditLogDto::from)
                .toList();
    }
}
