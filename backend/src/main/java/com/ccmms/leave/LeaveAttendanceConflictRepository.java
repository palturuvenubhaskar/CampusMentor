package com.ccmms.leave;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveAttendanceConflictRepository extends JpaRepository<LeaveAttendanceConflict, UUID> {

    List<LeaveAttendanceConflict> findByLeaveRequestIdInOrderByConflictDateAsc(
            Collection<UUID> leaveRequestIds);

    List<LeaveAttendanceConflict> findByLeaveRequestIdOrderByConflictDateAsc(UUID leaveRequestId);

    Optional<LeaveAttendanceConflict> findByIdAndLeaveRequestId(UUID id, UUID leaveRequestId);

    long countByClassSectionIdAndResolution(UUID classSectionId, ConflictResolution resolution);
}
