package com.ccmms.students;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentEnrollmentRepository extends JpaRepository<StudentEnrollment, UUID> {

    Optional<StudentEnrollment> findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(UUID studentId);

    List<StudentEnrollment> findByStudentIdOrderByStartedAtDesc(UUID studentId);

    List<StudentEnrollment> findByEndedAtIsNull();

    List<StudentEnrollment> findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(UUID classSectionId);

    List<StudentEnrollment> findByClassSectionIdInAndEndedAtIsNullOrderByRollNumberAsc(
            Collection<UUID> classSectionIds);

    boolean existsByClassSectionIdAndRollNumberIgnoreCaseAndEndedAtIsNull(UUID classSectionId, String rollNumber);
}
