package com.ccmms.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceAuditRepository extends JpaRepository<AttendanceAudit, UUID> {

    List<AttendanceAudit> findByClassSectionIdAndAttendanceDateBetweenOrderByChangedAtDesc(
            UUID classSectionId, LocalDate startDate, LocalDate endDate);

    List<AttendanceAudit> findTop200ByClassSectionIdOrderByChangedAtDesc(UUID classSectionId);

    List<AttendanceAudit> findTop200ByStudentIdAndClassSectionIdOrderByChangedAtDesc(
            UUID studentId, UUID classSectionId);
}
