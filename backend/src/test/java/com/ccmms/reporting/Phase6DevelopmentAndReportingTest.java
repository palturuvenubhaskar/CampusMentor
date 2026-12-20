package com.ccmms.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.attendance.AttendanceRecord;
import com.ccmms.attendance.AttendanceStatus;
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
import com.ccmms.institution.Subject;
import com.ccmms.support.IntegrationTestSupport;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class Phase6DevelopmentAndReportingTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";
    private static final byte[] SAMPLE_PDF = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n"
            .getBytes(StandardCharsets.US_ASCII);

    private AppUser admin;
    private AppUser hodA;
    private AppUser mentorA;
    private AppUser mentorB;
    private Department deptA;
    private Department deptB;
    private ClassSection classA;
    private ClassSection classB;
    private UUID stuA1Id;
    private UUID stuB1Id;
    private String stuA1Username;
    private String stuB1Username;

    @BeforeEach
    void setUp() throws Exception {
        admin = createUserEntity(unique("admin"), PASSWORD, Role.ADMIN, false);
        hodA = createUserEntity(unique("hoda"), PASSWORD, Role.HOD, false);
        mentorA = createUserEntity(unique("mentora"), PASSWORD, Role.CLASS_MENTOR, false);
        mentorB = createUserEntity(unique("mentorb"), PASSWORD, Role.CLASS_MENTOR, false);

        deptA = saveDepartment("CS");
        deptB = saveDepartment("EC");
        Branch branchA = saveBranch(deptA, "CSE");
        Branch branchB = saveBranch(deptB, "ECE");
        AcademicYear year = saveAcademicYear("2026-2027");
        Semester sem3 = saveSemester(year, 3);
        Batch batch = saveBatch("2026-2030");
        classA = saveClass(saveSection(branchA, 2, "A"), sem3, batch, "CSE Year 2 Sem 3 A");
        classB = saveClass(saveSection(branchB, 2, "A"), sem3, batch, "ECE Year 2 Sem 3 A");

        hodAssignmentRepository.saveAndFlush(new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classB.getId(), mentorB.getId(), admin.getId()));

        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        stuA1Username = unique("stua1");
        stuA1Id = createStudentAndSetPassword(
                adminSession, stuA1Username, "ADM-R-1", "Aarav Report", classA.getId(), "01",
                "9111111111", "Secret Street 42");
        stuB1Username = unique("stub1");
        stuB1Id = createStudentAndSetPassword(
                adminSession, stuB1Username, "ADM-R-B1", "Rohan Beta", classB.getId(), "01",
                "9888888888", "Secret Beta Lane");
    }

    @Test
    void developmentPortfolioEvidenceUploadValidationAndPublishedVisibility() throws Exception {
        MockHttpSession mentorASession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession mentorBSession = login(mentorB.getUsername(), PASSWORD);
        MockHttpSession studentASession = login(stuA1Username, PASSWORD);
        MockHttpSession studentBSession = login(stuB1Username, PASSWORD);

        // Invalid spoofed evidence file rejected
        MockMultipartFile badFile = new MockMultipartFile(
                "evidence", "cert.pdf", "application/pdf", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(withCsrf(multipart("/api/mentor/students/" + stuA1Id + "/development")
                        .file(badFile)
                        .param("category", "CERTIFICATION")
                        .param("title", "AWS Cloud Practitioner")
                        .param("published", "true"))
                .session(mentorASession))
                .andExpect(status().isBadRequest());

        // Mentor creates one PUBLISHED certification + one DRAFT project
        MockMultipartFile certPdf = new MockMultipartFile(
                "evidence", "aws-cert.pdf", "application/pdf", SAMPLE_PDF);
        MvcResult pubRes = mockMvc.perform(withCsrf(multipart("/api/mentor/students/" + stuA1Id + "/development")
                        .file(certPdf)
                        .param("category", "CERTIFICATION")
                        .param("title", "AWS Cloud Practitioner")
                        .param("organization", "Amazon")
                        .param("outcome", "Passed")
                        .param("published", "true"))
                .session(mentorASession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.evidence.filename").value("aws-cert.pdf"))
                .andReturn();
        String pubId = readJson(pubRes).get("id").asText();

        MockMultipartFile draftPdf = new MockMultipartFile(
                "evidence", "draft-notes.pdf", "application/pdf", SAMPLE_PDF);
        MvcResult draftRes = mockMvc.perform(withCsrf(multipart("/api/mentor/students/" + stuA1Id + "/development")
                        .file(draftPdf)
                        .param("category", "PROJECT")
                        .param("title", "Internal Draft Project")
                        .param("published", "false"))
                .session(mentorASession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false))
                .andReturn();
        String draftId = readJson(draftRes).get("id").asText();

        // Mentor sees both (2); Student sees ONLY published (1)!
        getJson("/api/mentor/students/" + stuA1Id + "/development", mentorASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        getJson("/api/student/me/development", studentASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(pubId));

        // Authorized evidence download works for published, blocked for unpublished/other student/other mentor
        mockMvc.perform(get("/api/student/me/development/" + pubId + "/evidence").session(studentASession))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mockMvc.perform(get("/api/student/me/development/" + draftId + "/evidence").session(studentASession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/me/development/" + pubId + "/evidence").session(studentBSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/mentor/development/" + pubId + "/evidence").session(mentorBSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void scopedReportsExcelAndPdfExportsExcludeSensitiveFieldsAndMatchRecords() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession hodASession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession mentorASession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession studentASession = login(stuA1Username, PASSWORD);

        // Attendance for Stu A1: 2P, 1A, 1L, 1H -> D-06 Official % = 2/3 = 66.67% (<75%)
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 2), AttendanceStatus.P, mentorA.getId()));
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 3), AttendanceStatus.P, mentorA.getId()));
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 4), AttendanceStatus.A, mentorA.getId()));
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 5), AttendanceStatus.L, mentorA.getId()));
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 6), AttendanceStatus.H, mentorA.getId()));

        // Verified marks + backlog in CS501 (35/100 -> F, backlog)
        Subject subj = subjectRepository.saveAndFlush(
                new Subject(deptA.getId(), unique("CS501"), "Algorithms", new BigDecimal("4.0")));
        MvcResult offRes = postJson("/api/mentor/academics/offerings",
                Map.of("subjectId", subj.getId().toString()), mentorASession).andReturn();
        String offId = readJson(offRes).get("id").asText();
        MvcResult exRes = postJson("/api/mentor/academics/offerings/" + offId + "/exams",
                Map.of("name", "End Sem", "examType", "SEMESTER_EXAM", "maxMarks", 100.0, "weightagePercent", 100.0),
                mentorASession).andReturn();
        String exId = readJson(exRes).get("id").asText();
        putJson("/api/mentor/academics/exams/" + exId + "/marks", Map.of(
                "entries", List.of(Map.of("studentId", stuA1Id.toString(), "marksObtained", 35.0, "absent", false))),
                mentorASession).andExpect(status().isOk());
        postJson("/api/mentor/academics/exams/" + exId + "/submit", Map.of(), mentorASession)
                .andExpect(status().isOk());
        postJson("/api/hod/academics/exams/" + exId + "/verify", Map.of("remarks", "Verified"), hodASession)
                .andExpect(status().isOk());

        // Mentoring session with private internalNotes (must never appear in reports/exports!)
        postJson("/api/mentor/students/" + stuA1Id + "/mentoring", Map.of(
                "sessionDate", "2026-03-10",
                "meetingType", "IN_PERSON",
                "discussionSummary", "Algorithm support",
                "internalNotes", "PRIVATE_MENTOR_SECRET_NOTE",
                "studentActionPlan", "Revise dynamic programming weekly",
                "shareWithStudent", true,
                "status", "OPEN"), mentorASession)
                .andExpect(status().isOk());

        // Published development record + unpublished draft
        mockMvc.perform(withCsrf(multipart("/api/mentor/students/" + stuA1Id + "/development")
                        .param("category", "INTERNSHIP")
                        .param("title", "Published Backend Intern")
                        .param("organization", "Acme Labs")
                        .param("published", "true"))
                .session(mentorASession)).andExpect(status().isOk());
        mockMvc.perform(withCsrf(multipart("/api/mentor/students/" + stuA1Id + "/development")
                        .param("category", "ACHIEVEMENT")
                        .param("title", "Unpublished Draft Award")
                        .param("published", "false"))
                .session(mentorASession)).andExpect(status().isOk());

        // Mentor Attendance report matches D-06 (66.67%) and contains only Class A
        getJson("/api/mentor/reports/ATTENDANCE", mentorASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0][3]").value("Aarav Report"))
                .andExpect(jsonPath("$.rows[0][8]").value("66.67%"));

        // Mentor Excel & PDF exports across Attendance, Mentoring, and Student Summary parse cleanly and exclude sensitive data
        byte[] attXlsx = mockMvc.perform(get("/api/mentor/reports/ATTENDANCE/excel").session(mentorASession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String attXlsxText = extractWorkbookText(attXlsx);
        assertThat(attXlsxText).contains("Aarav Report").contains("66.67%");
        assertThat(attXlsxText).doesNotContain("9111111111").doesNotContain("Secret Street 42").doesNotContain("Rohan Beta");

        byte[] mentoringPdf = mockMvc.perform(get("/api/mentor/reports/MENTORING_ACTIVITY/pdf").session(mentorASession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String mentoringPdfText = extractPdfText(mentoringPdf);
        assertThat(mentoringPdfText).contains("Revise dynamic programming weekly");
        assertThat(mentoringPdfText).doesNotContain("PRIVATE_MENTOR_SECRET_NOTE").doesNotContain("Secret Street 42");

        // Student Summary PDF & JSON: excludes unpublished award, internal notes, and contact/address
        byte[] stuPdf = mockMvc.perform(get("/api/student/me/reports/summary/pdf").session(studentASession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String stuPdfText = extractPdfText(stuPdf);
        assertThat(stuPdfText).contains("Aarav Report").contains("Published Backend Intern").contains("66.67%");
        assertThat(stuPdfText)
                .doesNotContain("PRIVATE_MENTOR_SECRET_NOTE")
                .doesNotContain("Unpublished Draft Award")
                .doesNotContain("9111111111")
                .doesNotContain("Secret Street 42");

        // Negative scope checks: HOD A blocked from Class B & Student B1; Student blocked from cohort endpoints
        getJson("/api/hod/reports/ATTENDANCE?classSectionId=" + classB.getId(), hodASession)
                .andExpect(status().isForbidden());
        getJson("/api/hod/reports/students/" + stuB1Id + "/summary", hodASession)
                .andExpect(status().isForbidden());
        getJson("/api/mentor/reports/students/" + stuB1Id + "/summary", mentorASession)
                .andExpect(status().isForbidden());
        getJson("/api/mentor/reports/ATTENDANCE", studentASession)
                .andExpect(status().isForbidden());
        getJson("/api/hod/reports/ATTENDANCE", mentorASession)
                .andExpect(status().isForbidden());
        getJson("/api/admin/reports/ATTENDANCE", hodASession)
                .andExpect(status().isForbidden());

        // Admin institution report spans both Class A and Class B, and department filter narrows to Dept A
        getJson("/api/admin/reports/ATTENDANCE", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(2));
        getJson("/api/admin/reports/ATTENDANCE?departmentId=" + deptA.getId(), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0][3]").value("Aarav Report"));
    }

    private static String extractWorkbookText(byte[] bytes) throws Exception {
        StringBuilder sb = new StringBuilder();
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            for (int s = 0; s < wb.getNumberOfSheets(); s++) {
                Sheet sheet = wb.getSheetAt(s);
                for (Row row : sheet) {
                    for (Cell cell : row) {
                        sb.append(fmt.formatCellValue(cell)).append(' ');
                    }
                    sb.append('\n');
                }
            }
        }
        return sb.toString();
    }

    private static String extractPdfText(byte[] bytes) throws Exception {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private UUID createStudentAndSetPassword(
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
        String tempPassword = readJson(result).get("temporaryPassword").asText();

        MockHttpSession stuSession = login(username, tempPassword);
        postJson("/api/auth/change-password",
                Map.of("currentPassword", tempPassword, "newPassword", PASSWORD), stuSession)
                .andExpect(status().isNoContent());

        return studentRepository.findByUserId(
                        userRepository.findByUsernameIgnoreCase(username).orElseThrow().getId())
                .orElseThrow().getId();
    }
}
