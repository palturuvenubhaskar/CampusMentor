package com.ccmms.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.Role;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.Batch;
import com.ccmms.institution.Branch;
import com.ccmms.institution.Department;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.Semester;
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

class Phase3AttendanceTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";

    private AppUser admin;
    private AppUser hodA;
    private AppUser mentorA;
    private Department deptA;
    private Department deptB;
    private Semester semester;
    private ClassSection classA;
    private ClassSection classB;
    private UUID stuA1Id;
    private UUID stuA2Id;
    private UUID stuB1Id;
    private String stuA1Username;

    @BeforeEach
    void setUp() throws Exception {
        admin = createUserEntity(unique("admin"), PASSWORD, Role.ADMIN, false);
        hodA = createUserEntity(unique("hoda"), PASSWORD, Role.HOD, false);
        mentorA = createUserEntity(unique("mentora"), PASSWORD, Role.CLASS_MENTOR, false);

        deptA = saveDepartment("CS");
        deptB = saveDepartment("EC");
        Branch branchA = saveBranch(deptA, "CSE");
        Branch branchB = saveBranch(deptB, "ECE");
        AcademicYear year = saveAcademicYear("2026-2027");
        semester = saveSemester(year, 3);
        Batch batch = saveBatch("2026-2030");
        classA = saveClass(saveSection(branchA, 2, "A"), semester, batch, "CSE Year 2 Sem 3 A");
        classB = saveClass(saveSection(branchB, 2, "A"), semester, batch, "ECE Year 2 Sem 3 A");

        hodAssignmentRepository.saveAndFlush(new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));

        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        stuA1Username = unique("stua1");
        String stuA1Temp = createStudentViaApi(adminSession, stuA1Username, "ADM-A-1", "Aarav One", classA.getId(), "01", "9111111111", "Secret Addr 1");
        stuA1Id = studentRepository.findByUserId(userRepository.findByUsernameIgnoreCase(stuA1Username).orElseThrow().getId())
                .orElseThrow().getId();

        // Complete forced password change for student A1 so self-service tests work cleanly.
        MockHttpSession stuSession = login(stuA1Username, stuA1Temp);
        postJson("/api/auth/change-password",
                Map.of("currentPassword", stuA1Temp, "newPassword", PASSWORD), stuSession)
                .andExpect(status().isNoContent());

        String stuA2User = unique("stua2");
        createStudentViaApi(adminSession, stuA2User, "ADM-A-2", "Diya Two", classA.getId(), "02", "9222222222", "Secret Addr 2");
        stuA2Id = studentRepository.findByUserId(userRepository.findByUsernameIgnoreCase(stuA2User).orElseThrow().getId())
                .orElseThrow().getId();

        String stuB1User = unique("stub1");
        createStudentViaApi(adminSession, stuB1User, "ADM-B-1", "Rohan Beta", classB.getId(), "01", "9333333333", "Secret Addr B");
        stuB1Id = studentRepository.findByUserId(userRepository.findByUsernameIgnoreCase(stuB1User).orElseThrow().getId())
                .orElseThrow().getId();
    }

    @Test
    void mentorMarksRegisterUpdatesAuditPreservesClearingAndPreventsDuplicates() throws Exception {
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        // Leap year February 2024 has 29 days; Feb 2026 has 28 days.
        getJson("/api/mentor/attendance/register?year=2024&month=2", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daysInMonth").value(29))
                .andExpect(jsonPath("$.students.length()").value(2));
        getJson("/api/mentor/attendance/register?year=2026&month=2", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daysInMonth").value(28));

        // Mark student A1: 3 P, 1 A (75.00%), student A2: 1 P, 1 A (50.00% -> below 75% threshold).
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-02", "status", "P"),
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-03", "status", "P"),
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-04", "status", "P"),
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-05", "status", "A"),
                                Map.of("studentId", stuA2Id.toString(), "date", "2026-03-02", "status", "P"),
                                Map.of("studentId", stuA2Id.toString(), "date", "2026-03-03", "status", "A"))),
                mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[0].stats.officialPercentage").value(75.0))
                .andExpect(jsonPath("$.students[0].stats.belowThreshold").value(false))
                .andExpect(jsonPath("$.students[1].stats.officialPercentage").value(50.0))
                .andExpect(jsonPath("$.students[1].stats.belowThreshold").value(true));

        // Clear one A record back to Not Marked (-) with reason -> record deleted, audit preserved.
        putJson("/api/mentor/attendance/entries", Map.of(
                        "defaultReason", "Corrected entry",
                        "entries", List.of(
                                Map.of("studentId", stuA2Id.toString(), "date", "2026-03-03"))),
                mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[1].stats.presentCount").value(1))
                .andExpect(jsonPath("$.students[1].stats.absentCount").value(0))
                .andExpect(jsonPath("$.students[1].stats.officialPercentage").value(100.0));

        List<AttendanceAudit> audits = attendanceAuditRepository
                .findByClassSectionIdAndAttendanceDateBetweenOrderByChangedAtDesc(
                        classA.getId(), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));
        assertThat(audits).hasSize(7);
        assertThat(audits.get(0).getPreviousStatus()).isEqualTo(AttendanceStatus.A);
        assertThat(audits.get(0).getNewStatus()).isNull();
        assertThat(audits.get(0).getReason()).isEqualTo("Corrected entry");

        // Direct L assignment from register is rejected.
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-06", "status", "L"))),
                mentorSession)
                .andExpect(status().isBadRequest());

        // DB unique constraint prevents duplicate (student, class, date) rows.
        assertThatThrownBy(() -> attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 2), AttendanceStatus.A, mentorA.getId())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void approvedLeaveIsProtectedAndBulkHolidayAndExportRespectScopeAndPrivacy() throws Exception {
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        // Seed an Approved Leave (L) row as leave workflow would.
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 4, 10), AttendanceStatus.L, mentorA.getId()));

        // Bulk mark day as Holiday preserves existing L on student A1 while marking student A2 as H.
        putJson("/api/mentor/attendance/bulk", Map.of(
                        "date", "2026-04-10",
                        "action", "MARK_DAY_HOLIDAY",
                        "reason", "College foundation day"), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[0].statuses['10']").value("L"))
                .andExpect(jsonPath("$.students[1].statuses['10']").value("H"));

        // Overwriting an existing L cell without reason is rejected; with reason succeeds & audits.
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-04-10", "status", "P"))),
                mentorSession)
                .andExpect(status().isBadRequest());

        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-04-10",
                                        "status", "P", "reason", "Student attended despite leave"))),
                mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[0].statuses['10']").value("P"));

        // Excel export produces valid .xlsx and excludes sensitive fields (phone/address).
        MvcResult exportResult = getJson("/api/mentor/attendance/export?year=2026&month=4", mentorSession)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"attendance-2026-04.xlsx\""))
                .andReturn();

        try (Workbook wb = WorkbookFactory.create(
                new ByteArrayInputStream(exportResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(4);
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("Roll No");
            assertThat(header.getCell(2).getStringCellValue()).isEqualTo("Student Name");
            for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                for (int c = 0; c < row.getLastCellNum(); c++) {
                    String cellVal = row.getCell(c) == null ? "" : row.getCell(c).toString();
                    assertThat(cellVal).doesNotContain("9111111111");
                    assertThat(cellVal).doesNotContain("Secret Addr");
                }
            }
        }
    }

    @Test
    void mentorDashboardAndConfigurableThresholdWorkTogether() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        LocalDate today = LocalDate.now();
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", today.toString(), "status", "P"),
                                Map.of("studentId", stuA2Id.toString(), "date", today.minusDays(1).toString(), "status", "P"),
                                Map.of("studentId", stuA2Id.toString(), "date", today.toString(), "status", "A"))),
                mentorSession)
                .andExpect(status().isOk());

        // Default 75%: stuA1 = 100%, stuA2 = 50% (low). Average = 75.00%.
        getJson("/api/mentor/dashboard", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentCount").value(2))
                .andExpect(jsonPath("$.todayMarkedCount").value(2))
                .andExpect(jsonPath("$.todayPresentCount").value(1))
                .andExpect(jsonPath("$.todayAbsentCount").value(1))
                .andExpect(jsonPath("$.thresholdPercent").value(75.0))
                .andExpect(jsonPath("$.averageAttendancePercent").value(75.0))
                .andExpect(jsonPath("$.lowAttendanceStudents.length()").value(1))
                .andExpect(jsonPath("$.lowAttendanceStudents[0].studentId").value(stuA2Id.toString()));

        // Raise semester threshold to 80%, then lower to 40% (D-13).
        putJson("/api/admin/attendance-policy/semester",
                Map.of("semesterId", semester.getId().toString(), "minAttendancePercent", 40.0), adminSession)
                .andExpect(status().isOk());

        getJson("/api/mentor/dashboard", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thresholdPercent").value(40.0))
                .andExpect(jsonPath("$.lowAttendanceStudents.length()").value(0));
    }

    @Test
    void negativeAuthorizationBlocksTamperedClassAndStudentIds() throws Exception {
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession studentSession = login(stuA1Username, PASSWORD);

        // Mentor cannot mutate or view student in unassigned Class B.
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuB1Id.toString(), "date", "2026-03-02", "status", "P"))),
                mentorSession)
                .andExpect(status().isForbidden());
        getJson("/api/mentor/students/" + stuB1Id + "/attendance", mentorSession)
                .andExpect(status().isForbidden());

        // HOD can read Class A / Student A1, rejected on Class B / Student B1, cannot mutate.
        getJson("/api/hod/classes/" + classA.getId() + "/attendance?year=2026&month=3", hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false));
        getJson("/api/hod/classes/" + classB.getId() + "/attendance?year=2026&month=3", hodSession)
                .andExpect(status().isForbidden());
        getJson("/api/hod/students/" + stuB1Id + "/attendance", hodSession)
                .andExpect(status().isForbidden());
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-02", "status", "P"))),
                hodSession)
                .andExpect(status().isForbidden());

        // Student can view own attendance, rejected on tampered classSectionId and mentor/admin endpoints.
        getJson("/api/student/me/attendance?year=2026&month=3", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(stuA1Id.toString()));
        getJson("/api/student/me/attendance?classSectionId=" + classB.getId(), studentSession)
                .andExpect(status().isForbidden());
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", stuA1Id.toString(), "date", "2026-03-02", "status", "P"))),
                studentSession)
                .andExpect(status().isForbidden());
        putJson("/api/admin/attendance-policy/institution",
                Map.of("minAttendancePercent", 50.0), studentSession)
                .andExpect(status().isForbidden());
    }

    private String createStudentViaApi(
            MockHttpSession adminSession,
            String username,
            String admissionNumber,
            String fullName,
            UUID classId,
            String rollNumber,
            String phone,
            String address) throws Exception {
        MvcResult result = postJson("/api/admin/students", Map.of(
                        "username", username,
                        "admissionNumber", admissionNumber,
                        "fullName", fullName,
                        "classSectionId", classId.toString(),
                        "rollNumber", rollNumber,
                        "phone", phone,
                        "address", address), adminSession)
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = readJson(result);
        return node.get("temporaryPassword").asText();
    }
}
