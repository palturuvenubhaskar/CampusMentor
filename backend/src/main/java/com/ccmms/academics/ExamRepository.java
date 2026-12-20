package com.ccmms.academics;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamRepository extends JpaRepository<Exam, UUID> {

    List<Exam> findBySubjectOfferingIdOrderByCreatedAtAsc(UUID subjectOfferingId);

    List<Exam> findBySubjectOfferingIdInOrderByCreatedAtAsc(Collection<UUID> offeringIds);

    boolean existsBySubjectOfferingIdAndNameIgnoreCase(UUID subjectOfferingId, String name);
}
