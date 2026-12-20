package com.ccmms.leave;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveDecisionHistoryRepository extends JpaRepository<LeaveDecisionHistory, UUID> {

    List<LeaveDecisionHistory> findByLeaveRequestIdInOrderByActedAtAsc(Collection<UUID> leaveRequestIds);

    List<LeaveDecisionHistory> findByLeaveRequestIdOrderByActedAtAsc(UUID leaveRequestId);
}
