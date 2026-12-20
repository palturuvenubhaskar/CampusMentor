package com.ccmms.academics;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterResultRepository extends JpaRepository<SemesterResult, UUID> {

    Optional<SemesterResult> findByStudentIdAndClassSectionId(UUID studentId, UUID classSectionId);

    List<SemesterResult> findByStudentId(UUID studentId);

    List<SemesterResult> findByClassSectionIdIn(Collection<UUID> classSectionIds);
}
