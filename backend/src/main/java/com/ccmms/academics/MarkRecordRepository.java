package com.ccmms.academics;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarkRecordRepository extends JpaRepository<MarkRecord, UUID> {

    List<MarkRecord> findByExamId(UUID examId);

    List<MarkRecord> findByExamIdIn(Collection<UUID> examIds);

    List<MarkRecord> findByStudentIdAndExamIdIn(UUID studentId, Collection<UUID> examIds);

    Optional<MarkRecord> findByExamIdAndStudentId(UUID examId, UUID studentId);
}
