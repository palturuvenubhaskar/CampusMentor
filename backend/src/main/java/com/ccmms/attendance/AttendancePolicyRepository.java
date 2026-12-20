package com.ccmms.attendance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendancePolicyRepository extends JpaRepository<AttendancePolicy, UUID> {

    Optional<AttendancePolicy> findFirstBySemesterIdIsNull();

    Optional<AttendancePolicy> findBySemesterId(UUID semesterId);

    List<AttendancePolicy> findBySemesterIdIsNotNull();
}
