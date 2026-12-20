package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceDtos.AttendancePolicyResponse;
import com.ccmms.attendance.AttendanceDtos.SemesterPolicyOverrideDto;
import com.ccmms.attendance.AttendanceDtos.UpdateInstitutionPolicyRequest;
import com.ccmms.attendance.AttendanceDtos.UpdateSemesterPolicyRequest;
import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.AcademicYearRepository;
import com.ccmms.institution.Semester;
import com.ccmms.institution.SemesterRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AttendancePolicyService {

    private final AttendancePolicyRepository policyRepository;
    private final SemesterRepository semesterRepository;
    private final AcademicYearRepository academicYearRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;

    public AttendancePolicyService(
            AttendancePolicyRepository policyRepository,
            SemesterRepository semesterRepository,
            AcademicYearRepository academicYearRepository,
            AccessScopeService accessScopeService,
            AuditService auditService) {
        this.policyRepository = policyRepository;
        this.semesterRepository = semesterRepository;
        this.academicYearRepository = academicYearRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public BigDecimal resolveThresholdForSemester(UUID semesterId) {
        if (semesterId != null) {
            var override = policyRepository.findBySemesterId(semesterId);
            if (override.isPresent()) {
                return override.get().getMinAttendancePercent();
            }
        }
        return policyRepository.findFirstBySemesterIdIsNull()
                .map(AttendancePolicy::getMinAttendancePercent)
                .orElse(AttendanceCalculator.DEFAULT_THRESHOLD);
    }

    @Transactional(readOnly = true)
    public AttendancePolicyResponse getPolicy() {
        accessScopeService.requireAdmin();
        AttendancePolicy institution = policyRepository.findFirstBySemesterIdIsNull().orElse(null);
        BigDecimal instPercent = institution == null
                ? AttendanceCalculator.DEFAULT_THRESHOLD
                : institution.getMinAttendancePercent();

        Map<UUID, Semester> semesters = semesterRepository.findAll().stream()
                .collect(Collectors.toMap(Semester::getId, Function.identity()));
        Map<UUID, AcademicYear> years = academicYearRepository.findAll().stream()
                .collect(Collectors.toMap(AcademicYear::getId, Function.identity()));

        List<SemesterPolicyOverrideDto> overrides = policyRepository.findBySemesterIdIsNotNull().stream()
                .map(policy -> {
                    Semester semester = semesters.get(policy.getSemesterId());
                    AcademicYear year = semester == null ? null : years.get(semester.getAcademicYearId());
                    return new SemesterPolicyOverrideDto(
                            policy.getSemesterId(),
                            year == null ? null : year.getName(),
                            semester == null ? 0 : semester.getNumber(),
                            policy.getMinAttendancePercent(),
                            policy.getUpdatedAt());
                })
                .sorted((a, b) -> {
                    String ya = a.academicYearName() == null ? "" : a.academicYearName();
                    String yb = b.academicYearName() == null ? "" : b.academicYearName();
                    int cmp = yb.compareTo(ya);
                    return cmp != 0 ? cmp : Integer.compare(a.semesterNumber(), b.semesterNumber());
                })
                .toList();

        return new AttendancePolicyResponse(
                instPercent,
                institution == null ? null : institution.getUpdatedAt(),
                overrides);
    }

    @Transactional
    public AttendancePolicyResponse updateInstitutionPolicy(UpdateInstitutionPolicyRequest request) {
        AppUser actor = accessScopeService.requireAdmin();
        BigDecimal nextPercent = request.minAttendancePercent().setScale(2, RoundingMode.HALF_UP);
        AttendancePolicy policy = policyRepository.findFirstBySemesterIdIsNull()
                .orElseGet(() -> new AttendancePolicy(null, AttendanceCalculator.DEFAULT_THRESHOLD, actor.getId()));
        BigDecimal beforePercent = policy.getId() == null ? null : policy.getMinAttendancePercent();
        policy.updateThreshold(nextPercent, actor.getId());
        policyRepository.save(policy);

        auditService.record(
                "ATTENDANCE_POLICY_UPDATED", "ATTENDANCE_POLICY", "INSTITUTION",
                AuditStates.map("minAttendancePercent", beforePercent),
                AuditStates.map("minAttendancePercent", nextPercent),
                "Institution attendance threshold updated by administrator");
        return getPolicy();
    }

    @Transactional
    public AttendancePolicyResponse updateSemesterPolicy(UpdateSemesterPolicyRequest request) {
        AppUser actor = accessScopeService.requireAdmin();
        Semester semester = semesterRepository.findById(request.semesterId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Semester not found"));
        AttendancePolicy existing = policyRepository.findBySemesterId(semester.getId()).orElse(null);
        BigDecimal beforePercent = existing == null ? null : existing.getMinAttendancePercent();

        if (request.minAttendancePercent() == null) {
            if (existing != null) {
                policyRepository.delete(existing);
                auditService.record(
                        "ATTENDANCE_POLICY_UPDATED", "SEMESTER", semester.getId().toString(),
                        AuditStates.map("minAttendancePercent", beforePercent),
                        AuditStates.map("minAttendancePercent", null),
                        "Cleared semester attendance threshold override");
            }
            return getPolicy();
        }

        BigDecimal nextPercent = request.minAttendancePercent().setScale(2, RoundingMode.HALF_UP);
        AttendancePolicy policy = existing == null
                ? new AttendancePolicy(semester.getId(), nextPercent, actor.getId())
                : existing;
        policy.updateThreshold(nextPercent, actor.getId());
        policyRepository.save(policy);

        auditService.record(
                "ATTENDANCE_POLICY_UPDATED", "SEMESTER", semester.getId().toString(),
                AuditStates.map("minAttendancePercent", beforePercent),
                AuditStates.map("minAttendancePercent", nextPercent),
                "Semester attendance threshold updated by administrator");
        return getPolicy();
    }
}
