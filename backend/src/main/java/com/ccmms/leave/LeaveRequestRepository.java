package com.ccmms.leave;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    List<LeaveRequest> findByStudentIdOrderByCreatedAtDesc(UUID studentId);

    List<LeaveRequest> findByClassSectionIdOrderByCreatedAtDesc(UUID classSectionId);

    List<LeaveRequest> findByClassSectionIdAndStatusOrderByCreatedAtDesc(
            UUID classSectionId, LeaveStatus status);

    List<LeaveRequest> findByClassSectionIdInOrderByCreatedAtDesc(Collection<UUID> classSectionIds);

    List<LeaveRequest> findByClassSectionIdInAndStatusOrderByCreatedAtDesc(
            Collection<UUID> classSectionIds, LeaveStatus status);

    long countByClassSectionIdAndStatus(UUID classSectionId, LeaveStatus status);

    @Query("""
            select count(l) > 0 from LeaveRequest l
            where l.studentId = :studentId
              and l.status in :blockingStatuses
              and l.startDate <= :endDate
              and l.endDate >= :startDate
              and (:excludeId is null or l.id <> :excludeId)
            """)
    boolean existsOverlappingRequest(
            @Param("studentId") UUID studentId,
            @Param("blockingStatuses") Collection<LeaveStatus> blockingStatuses,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") UUID excludeId);
}
