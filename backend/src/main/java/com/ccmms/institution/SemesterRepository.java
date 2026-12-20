package com.ccmms.institution;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterRepository extends JpaRepository<Semester, UUID> {

    List<Semester> findAllByOrderByAcademicYearIdAscNumberAsc();

    List<Semester> findByAcademicYearIdOrderByNumberAsc(UUID academicYearId);

    boolean existsByAcademicYearIdAndNumber(UUID academicYearId, int number);

    boolean existsByAcademicYearIdAndNumberAndIdNot(UUID academicYearId, int number, UUID id);

    long countByActiveTrue();
}
