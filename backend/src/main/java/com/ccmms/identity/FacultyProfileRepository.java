package com.ccmms.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FacultyProfileRepository extends JpaRepository<FacultyProfile, UUID> {

    Optional<FacultyProfile> findByUserId(UUID userId);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    List<FacultyProfile> findByDepartmentId(UUID departmentId);
}
