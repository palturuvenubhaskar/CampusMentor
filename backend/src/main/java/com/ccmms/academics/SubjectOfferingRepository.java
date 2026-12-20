package com.ccmms.academics;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectOfferingRepository extends JpaRepository<SubjectOffering, UUID> {

    List<SubjectOffering> findByClassSectionIdOrderByCreatedAtAsc(UUID classSectionId);

    List<SubjectOffering> findByClassSectionIdInOrderByCreatedAtAsc(Collection<UUID> classSectionIds);

    boolean existsByClassSectionIdAndSubjectId(UUID classSectionId, UUID subjectId);
}
