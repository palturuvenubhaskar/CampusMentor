package com.ccmms.academics;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarkAuditRepository extends JpaRepository<MarkAudit, UUID> {

    List<MarkAudit> findByExamIdOrderByChangedAtDesc(UUID examId);

    List<MarkAudit> findByStudentIdOrderByChangedAtDesc(UUID studentId);
}
