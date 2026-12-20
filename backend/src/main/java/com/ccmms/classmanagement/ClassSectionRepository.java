package com.ccmms.classmanagement;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassSectionRepository extends JpaRepository<ClassSection, UUID> {

    List<ClassSection> findAllByOrderByNameAsc();

    List<ClassSection> findBySemesterIdOrderByNameAsc(UUID semesterId);

    boolean existsBySectionIdAndSemesterIdAndBatchId(UUID sectionId, UUID semesterId, UUID batchId);

    boolean existsBySectionIdAndSemesterIdAndBatchIdAndIdNot(
            UUID sectionId, UUID semesterId, UUID batchId, UUID id);

    long countByActiveTrue();
}
