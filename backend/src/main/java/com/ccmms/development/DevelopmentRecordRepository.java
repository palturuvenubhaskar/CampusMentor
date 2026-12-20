package com.ccmms.development;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DevelopmentRecordRepository extends JpaRepository<DevelopmentRecord, UUID> {

    List<DevelopmentRecord> findByStudentIdOrderByCreatedAtDesc(UUID studentId);

    List<DevelopmentRecord> findByStudentIdAndPublishedTrueOrderByCreatedAtDesc(UUID studentId);

    List<DevelopmentRecord> findByClassSectionIdInOrderByCreatedAtDesc(Collection<UUID> classSectionIds);
}
