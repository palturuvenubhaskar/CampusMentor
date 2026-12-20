package com.ccmms.attendance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    List<AttendanceRecord> findByClassSectionIdAndAttendanceDateBetween(
            UUID classSectionId, LocalDate startDate, LocalDate endDate);

    List<AttendanceRecord> findByClassSectionIdAndAttendanceDate(UUID classSectionId, LocalDate attendanceDate);

    List<AttendanceRecord> findByClassSectionId(UUID classSectionId);

    List<AttendanceRecord> findByClassSectionIdIn(Collection<UUID> classSectionIds);

    List<AttendanceRecord> findByStudentIdAndClassSectionIdOrderByAttendanceDateAsc(
            UUID studentId, UUID classSectionId);

    List<AttendanceRecord> findByStudentIdAndClassSectionIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
            UUID studentId, UUID classSectionId, LocalDate startDate, LocalDate endDate);

    Optional<AttendanceRecord> findByStudentIdAndClassSectionIdAndAttendanceDate(
            UUID studentId, UUID classSectionId, LocalDate attendanceDate);

    List<AttendanceRecord> findByClassSectionIdAndStudentIdInAndAttendanceDateBetween(
            UUID classSectionId, Collection<UUID> studentIds, LocalDate startDate, LocalDate endDate);
}
