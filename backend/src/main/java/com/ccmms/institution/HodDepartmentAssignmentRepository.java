package com.ccmms.institution;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HodDepartmentAssignmentRepository extends JpaRepository<HodDepartmentAssignment, UUID> {

    Optional<HodDepartmentAssignment> findFirstByDepartmentIdAndEndedAtIsNullOrderByAssignedAtDesc(UUID departmentId);

    Optional<HodDepartmentAssignment> findFirstByHodUserIdAndEndedAtIsNullOrderByAssignedAtDesc(UUID hodUserId);

    List<HodDepartmentAssignment> findByEndedAtIsNull();

    List<HodDepartmentAssignment> findByDepartmentIdOrderByAssignedAtDesc(UUID departmentId);

    List<HodDepartmentAssignment> findAllByOrderByAssignedAtDesc();
}
