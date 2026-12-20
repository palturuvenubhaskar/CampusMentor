package com.ccmms.classmanagement;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SectionRepository extends JpaRepository<Section, UUID> {

    List<Section> findAllByOrderByYearOfStudyAscNameAsc();

    List<Section> findByBranchIdOrderByYearOfStudyAscNameAsc(UUID branchId);

    boolean existsByBranchIdAndYearOfStudyAndNameIgnoreCase(UUID branchId, int yearOfStudy, String name);

    boolean existsByBranchIdAndYearOfStudyAndNameIgnoreCaseAndIdNot(
            UUID branchId, int yearOfStudy, String name, UUID id);

    long countByActiveTrue();
}
