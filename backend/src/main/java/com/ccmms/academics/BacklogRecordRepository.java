package com.ccmms.academics;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BacklogRecordRepository extends JpaRepository<BacklogRecord, UUID> {

    Optional<BacklogRecord> findByStudentIdAndSubjectOfferingId(UUID studentId, UUID subjectOfferingId);

    List<BacklogRecord> findByStudentIdOrderByRecordedAtDesc(UUID studentId);

    List<BacklogRecord> findByClassSectionIdIn(Collection<UUID> classSectionIds);
}
