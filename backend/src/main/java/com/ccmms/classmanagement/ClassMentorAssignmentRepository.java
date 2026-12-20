package com.ccmms.classmanagement;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassMentorAssignmentRepository extends JpaRepository<ClassMentorAssignment, UUID> {

    Optional<ClassMentorAssignment> findFirstByClassSectionIdAndEndedAtIsNullOrderByAssignedAtDesc(UUID classSectionId);

    Optional<ClassMentorAssignment> findFirstByMentorUserIdAndEndedAtIsNullOrderByAssignedAtDesc(UUID mentorUserId);

    List<ClassMentorAssignment> findByEndedAtIsNull();

    List<ClassMentorAssignment> findByClassSectionIdOrderByAssignedAtDesc(UUID classSectionId);

    List<ClassMentorAssignment> findAllByOrderByAssignedAtDesc();
}
