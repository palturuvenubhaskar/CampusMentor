package com.ccmms.mentoring;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentoringActionItemRepository extends JpaRepository<MentoringActionItem, UUID> {

    List<MentoringActionItem> findBySessionIdInOrderByCreatedAtAsc(Collection<UUID> sessionIds);
}
