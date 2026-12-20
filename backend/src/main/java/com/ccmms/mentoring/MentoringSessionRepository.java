package com.ccmms.mentoring;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentoringSessionRepository extends JpaRepository<MentoringSession, UUID> {

    List<MentoringSession> findByClassSectionIdOrderBySessionDateDescCreatedAtDesc(UUID classSectionId);

    List<MentoringSession> findByClassSectionIdInOrderBySessionDateDescCreatedAtDesc(
            Collection<UUID> classSectionIds);

    List<MentoringSession> findByStudentIdOrderBySessionDateDescCreatedAtDesc(UUID studentId);

    List<MentoringSession> findByStudentIdAndShareWithStudentTrueOrderBySessionDateDescCreatedAtDesc(
            UUID studentId);

    long countByClassSectionIdAndStatusNotAndFollowUpDateIsNotNull(
            UUID classSectionId, MentoringStatus excludedStatus);
}
