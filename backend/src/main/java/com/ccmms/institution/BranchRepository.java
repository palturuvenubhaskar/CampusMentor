package com.ccmms.institution;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, UUID> {

    List<Branch> findAllByOrderByCodeAsc();

    List<Branch> findByDepartmentIdOrderByCodeAsc(UUID departmentId);

    boolean existsByDepartmentIdAndCodeIgnoreCase(UUID departmentId, String code);

    boolean existsByDepartmentIdAndCodeIgnoreCaseAndIdNot(UUID departmentId, String code, UUID id);

    long countByActiveTrue();
}
