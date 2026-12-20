package com.ccmms.students;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, UUID> {

    Optional<Student> findByUserId(UUID userId);

    boolean existsByAdmissionNumberIgnoreCase(String admissionNumber);

    List<Student> findAllByOrderByFullNameAsc();
}
