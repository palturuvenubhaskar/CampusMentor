package com.ccmms.academics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import com.ccmms.institution.Subject;
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class Phase5AcademicsAndMentoringTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";

    private AppUser admin;
    private AppUser hodA;
    private AppUser mentorA;
    private AppUser mentorB;
    private Subject subject1;
    private Subject subject2;
    private ClassSection classA;
    private ClassSection classASem4;
    private ClassSection classB;
    private UUID stuA1Id;
    private String stuA1Username;
    private String stuB1Username;

    @BeforeEach
    void setUp() throws Exception {
        admin = createUserEntity(unique("admin"), PASSWORD, Role.ADMIN, false);
        hodA = createUserEntity(unique("hoda"), PASSWORD, Role.HOD, false);
        mentorA = createUserEntity(unique("mentora"), PASSWORD, Role.CLASS_MENTOR, false);
        mentorB = createUserEntity(unique("mentorb"), PASSWORD, Role.CLASS_MENTOR, false);

        Department deptA = saveDepartment("CS");
        Department deptB = saveDepartment("EC");
        Branch branchA = saveBranch(deptA, "CSE");
        Branch branchB = saveBranch(deptB, "ECE");
        AcademicYear year = saveAcademicYear("2026-2027");
        Semester sem3 = saveSemester(year, 3);
        Semester sem4 = saveSemester(year, 4);
        Batch batch = saveBatch("2026-2030");
        var secA = saveSection(branchA, 2, "A");
        classA = saveClass(secA, sem3, batch, "CSE Year 2 Sem 3 A");
        classASem4 = saveClass(secA, sem4, batch, "CSE Year 2 Sem 4 A");
        classB = saveClass(saveSection(branchB, 2, "A"), sem3, batch, "ECE Year 2 Sem 3 A");

        hodAssignmentRepository.saveAndFlush(new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classB.getId(), mentorB.getId(), admin.getId()));

        subject1 = subjectRepository.saveAndFlush(new Subject(deptA.getId(), unique("CS301"), "Data Structures", new BigDecimal("4.0")));
        subject2 = subjectRepository.saveAndFlush(new Subject(deptA.getId(), unique("CS302"), "Operating Systems", new BigDecimal("2.0")));

        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        stuA1Username = unique("stua1");
        stuA1Id = createStudentAndSetPassword(adminSession, stuA1Username, "ADM-P5-1", "Aarav Academics", classA.getId(), "01");
        createStudentAndSetPassword(adminSession, unique("stua2"), "ADM-P5-2", "Diya Second", classA.getId(), "02");

        stuB1Username = unique("stub1");
        createStudentAndSetPassword(adminSession, stuB1Username, "ADM-P5-B1", "Rohan Beta", classB.getId(), "01");
    }

    @Test
    void customGradingPolicyVerificationFlowUnpublishedVisibilityAndHistoryPreserved() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession studentSession = login(stuA1Username, PASSWORD);

        // D-14: Admin configures custom grading rules (pass 50%, 5-point scale)
        putJson("/api/admin/grading-policy", Map.of(
                "passMinimumPercentage", 50.0,
                "creditWeighted", true,
                "roundingScale", 2,
                "roundingMode", "HALF_UP",
                "bands", List.of(
                        Map.of("letterGrade", "HD", "gradePoint", 5.0, "minPercentage", 80.0, "maxPercentage", 100.0, "passing", true),
                        Map.of("letterGrade", "PS", "gradePoint", 3.0, "minPercentage", 50.0, "maxPercentage", 79.99, "passing", true),
                        Map.of("letterGrade", "NN", "gradePoint", 0.0, "minPercentage", 0.0, "maxPercentage", 49.99, "passing", false))),
                adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passMinimumPercentage").value(50.0))
                .andExpect(jsonPath("$.bands.length()").value(3));

        // D-08: Mentor creates offerings for assigned class from master subjects
        MvcResult off1Res = postJson("/api/mentor/academics/offerings",
                Map.of("subjectId", subject1.getId().toString()), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credits").value(4.0))
                .andReturn();
        UUID off1Id = UUID.fromString(readJson(off1Res).get("id").asText());

        MvcResult off2Res = postJson("/api/mentor/academics/offerings",
                Map.of("subjectId", subject2.getId().toString()), mentorSession)
                .andExpect(status().isOk())
                .andReturn();
        UUID off2Id = UUID.fromString(readJson(off2Res).get("id").asText());

        // Mentor creates exams
        MvcResult ex1Res = postJson("/api/mentor/academics/offerings/" + off1Id + "/exams",
                Map.of("name", "End Semester", "examType", "SEMESTER_EXAM", "maxMarks", 100.0, "weightagePercent", 100.0),
                mentorSession)
                .andExpect(status().isOk())
                .andReturn();
        UUID ex1Id = UUID.fromString(readJson(ex1Res).get("id").asText());

        MvcResult ex2Res = postJson("/api/mentor/academics/offerings/" + off2Id + "/exams",
                Map.of("name", "End Semester", "examType", "SEMESTER_EXAM", "maxMarks", 100.0, "weightagePercent", 100.0),
                mentorSession)
                .andExpect(status().isOk())
                .andReturn();
        UUID ex2Id = UUID.fromString(readJson(ex2Res).get("id").asText());

        // Mentor enters marks: 85 in CS301 (HD=5.0), 45 in CS302 (fails 50% -> NN=0.0 backlog)
        putJson("/api/mentor/academics/exams/" + ex1Id + "/marks", Map.of(
                "entries", List.of(Map.of("studentId", stuA1Id.toString(), "marksObtained", 85.0, "absent", false)),
                "reason", "Initial script valuation"), mentorSession)
                .andExpect(status().isOk());
        putJson("/api/mentor/academics/exams/" + ex2Id + "/marks", Map.of(
                "entries", List.of(Map.of("studentId", stuA1Id.toString(), "marksObtained", 45.0, "absent", false)),
                "reason", "Initial script valuation"), mentorSession)
                .andExpect(status().isOk());

        // Marks audit recorded
        getJson("/api/mentor/academics/exams/" + ex1Id + "/audit", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].newMarks").value(85.0))
                .andExpect(jsonPath("$[0].reason").value("Initial script valuation"));

        // While DRAFT: unpublished marks must be hidden from student!
        getJson("/api/student/me/academics", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cgpa").isEmpty())
                .andExpect(jsonPath("$.semesters[0].subjects[0].evaluated").value(false))
                .andExpect(jsonPath("$.semesters[0].subjects[0].exams.length()").value(0));

        // Submit -> HOD returns ex1 with remarks -> still hidden from student -> Mentor fixes -> Submit -> HOD verifies
        postJson("/api/mentor/academics/exams/" + ex1Id + "/submit", Map.of(), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("SUBMITTED"));
        postJson("/api/hod/academics/exams/" + ex1Id + "/return",
                Map.of("remarks", "Recheck Q4 total"), hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("RETURNED"));

        // Still hidden from student when RETURNED
        getJson("/api/student/me/academics", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semesters[0].subjects[0].evaluated").value(false));

        // Mentor updates score to 88, re-submits both exams, HOD verifies both without editing values (D-04)
        putJson("/api/mentor/academics/exams/" + ex1Id + "/marks", Map.of(
                "entries", List.of(Map.of("studentId", stuA1Id.toString(), "marksObtained", 88.0, "absent", false)),
                "reason", "Q4 recount +3"), mentorSession)
                .andExpect(status().isOk());
        postJson("/api/mentor/academics/exams/" + ex1Id + "/submit", Map.of(), mentorSession)
                .andExpect(status().isOk());
        postJson("/api/mentor/academics/exams/" + ex2Id + "/submit", Map.of(), mentorSession)
                .andExpect(status().isOk());
        postJson("/api/hod/academics/exams/" + ex1Id + "/verify", Map.of("remarks", "Verified"), hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));
        postJson("/api/hod/academics/exams/" + ex2Id + "/verify", Map.of("remarks", "Verified"), hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        // Student now sees verified grades using custom policy: (4*5.0 + 2*0.0)/6 = 3.33, 1 OPEN backlog
        getJson("/api/student/me/academics", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cgpa").value(3.33))
                .andExpect(jsonPath("$.earnedCredits").value(4.0))
                .andExpect(jsonPath("$.openBacklogCount").value(1))
                .andExpect(jsonPath("$.semesters[0].subjects[0].letterGrade").value("HD"))
                .andExpect(jsonPath("$.semesters[0].subjects[1].letterGrade").value("NN"))
                .andExpect(jsonPath("$.backlogs[0].status").value("OPEN"));

        // D-05 longitudinal history: move student to Sem 4; Sem 3 verified marks & SGPA remain intact!
        postJson("/api/admin/students/" + stuA1Id + "/enrollments", Map.of(
                "classSectionId", classASem4.getId().toString(),
                "rollNumber", "01",
                "reason", "Promoted to Semester 4"), adminSession)
                .andExpect(status().isOk());

        getJson("/api/student/me/academics", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semesters.length()").value(2))
                .andExpect(jsonPath("$.semesters[1].sgpa").value(3.33))
                .andExpect(jsonPath("$.cgpa").value(3.33));
    }

    @Test
    void excelMarksImportValidationDuplicatesAndCommitAudit() throws Exception {
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        MvcResult offRes = postJson("/api/mentor/academics/offerings",
                Map.of("subjectId", subject1.getId().toString()), mentorSession)
                .andExpect(status().isOk())
                .andReturn();
        UUID offId = UUID.fromString(readJson(offRes).get("id").asText());

        MvcResult exRes = postJson("/api/mentor/academics/offerings/" + offId + "/exams",
                Map.of("name", "Midterm 1", "examType", "INTERNAL", "maxMarks", 30.0, "weightagePercent", 30.0),
                mentorSession)
                .andExpect(status().isOk())
                .andReturn();
        UUID examId = UUID.fromString(readJson(exRes).get("id").asText());

        // Template download succeeds
        mockMvc.perform(get("/api/mentor/academics/exams/" + examId + "/import/template").session(mentorSession))
                .andExpect(status().isOk());

        // Invalid spreadsheet: duplicate roll '01', over-max marks (35 > 30) on '02'
        byte[] invalidXlsx = buildMarksWorkbook(List.of(
                new String[]{"01", "25", "NO", "Good"},
                new String[]{"01", "24", "NO", "Duplicate"},
                new String[]{"02", "35", "NO", "Too high"}));
        MockMultipartFile invalidFile = new MockMultipartFile(
                "file", "marks.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", invalidXlsx);

        mockMvc.perform(withCsrf(multipart("/api/mentor/academics/exams/" + examId + "/import/preview")
                        .file(invalidFile)).session(mentorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCommit").value(false))
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.errorCount").value(1));

        // Valid spreadsheet
        byte[] validXlsx = buildMarksWorkbook(List.of(
                new String[]{"01", "26.5", "NO", "Well written"},
                new String[]{"02", "", "YES", "Medical absent"}));
        MockMultipartFile validFile = new MockMultipartFile(
                "file", "marks-valid.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", validXlsx);

        MvcResult previewRes = mockMvc.perform(withCsrf(multipart("/api/mentor/academics/exams/" + examId + "/import/preview")
                        .file(validFile)).session(mentorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCommit").value(true))
                .andExpect(jsonPath("$.validCount").value(2))
                .andReturn();
        String previewId = readJson(previewRes).get("previewId").asText();

        postJson("/api/mentor/academics/imports/" + previewId + "/commit", Map.of(), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.savedCount").value(2));

        getJson("/api/mentor/academics/exams/" + examId + "/marks", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].marksObtained").value(26.5))
                .andExpect(jsonPath("$.rows[1].absent").value(true));
        assertThat(markAuditRepository.findByExamIdOrderByChangedAtDesc(examId)).hasSize(2);
    }

    @Test
    void mentoringPrivacyIsolationFollowUpCountAndNegativeAuthz() throws Exception {
        MockHttpSession mentorASession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession mentorBSession = login(mentorB.getUsername(), PASSWORD);
        MockHttpSession hodASession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession studentASession = login(stuA1Username, PASSWORD);
        MockHttpSession studentBSession = login(stuB1Username, PASSWORD);

        // Mentor creates shared session with private internalNotes + action item + followUpDate
        MvcResult sessRes = postJson("/api/mentor/students/" + stuA1Id + "/mentoring", Map.of(
                "sessionDate", "2026-03-15",
                "meetingType", "IN_PERSON",
                "discussionSummary", "Reviewed midterm progress",
                "internalNotes", "CONFIDENTIAL: Student stressed about family finances",
                "studentActionPlan", "Complete 3 practice sets this week",
                "shareWithStudent", true,
                "followUpDate", LocalDate.now().plusDays(5).toString(),
                "status", "OPEN",
                "actionItems", List.of(Map.of("title", "Solve lab sheet 2", "dueDate", LocalDate.now().plusDays(3).toString()))),
                mentorASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.internalNotes").value("CONFIDENTIAL: Student stressed about family finances"))
                .andReturn();
        String sessionId = readJson(sessRes).get("id").asText();

        // Also create a hidden session (shareWithStudent = false)
        postJson("/api/mentor/students/" + stuA1Id + "/mentoring", Map.of(
                "sessionDate", "2026-03-16",
                "meetingType", "PHONE",
                "discussionSummary", "Private faculty coordination",
                "internalNotes", "Internal disciplinary alert",
                "shareWithStudent", false,
                "status", "IN_PROGRESS",
                "actionItems", List.of()),
                mentorASession)
                .andExpect(status().isOk());

        // Mentor dashboard reflects real upcomingFollowUpCount (1 scheduled open session)
        getJson("/api/mentor/dashboard", mentorASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upcomingFollowUpCount").value(1));

        // Student sees ONLY shared session, NEVER sees internalNotes or hidden session!
        MvcResult studentMentoring = getJson("/api/student/me/mentoring", studentASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].studentActionPlan").value("Complete 3 practice sets this week"))
                .andReturn();
        String studentPayload = studentMentoring.getResponse().getContentAsString();
        assertThat(studentPayload).doesNotContain("CONFIDENTIAL");
        assertThat(studentPayload).doesNotContain("internalNotes");
        assertThat(studentPayload).doesNotContain("Internal disciplinary alert");

        // HOD A can view Class A mentoring (including private notes for supervision)
        getJson("/api/hod/mentoring", hodASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Negative authorization tests across Mentor B, HOD A, Student A/B
        getJson("/api/mentor/students/" + stuA1Id + "/academics", mentorBSession).andExpect(status().isForbidden());
        getJson("/api/mentor/students/" + stuA1Id + "/mentoring", mentorBSession).andExpect(status().isForbidden());
        postJson("/api/mentor/students/" + stuA1Id + "/mentoring", Map.of(
                "sessionDate", "2026-03-20",
                "meetingType", "IN_PERSON",
                "discussionSummary", "Tamper",
                "shareWithStudent", false), mentorBSession)
                .andExpect(status().isForbidden());
        putJson("/api/mentor/mentoring/" + sessionId, Map.of(
                "sessionDate", "2026-03-15",
                "meetingType", "IN_PERSON",
                "discussionSummary", "Tamper",
                "shareWithStudent", false,
                "status", "COMPLETED"), mentorBSession)
                .andExpect(status().isForbidden());

        // Student cannot alter grading policy, create offerings, or enter marks
        putJson("/api/admin/grading-policy", Map.of(
                "passMinimumPercentage", 10.0,
                "creditWeighted", true,
                "roundingScale", 2,
                "roundingMode", "HALF_UP",
                "bands", List.of(
                        Map.of("letterGrade", "P", "gradePoint", 10.0, "minPercentage", 10.0, "maxPercentage", 100.0, "passing", true),
                        Map.of("letterGrade", "F", "gradePoint", 0.0, "minPercentage", 0.0, "maxPercentage", 9.99, "passing", false))),
                studentASession)
                .andExpect(status().isForbidden());
        postJson("/api/mentor/academics/offerings",
                Map.of("subjectId", subject1.getId().toString()), studentASession)
                .andExpect(status().isForbidden());
        getJson("/api/hod/mentoring?classSectionId=" + classB.getId(), hodASession)
                .andExpect(status().isForbidden());
        // Student B sees empty own mentoring (isolated from Student A)
        getJson("/api/student/me/mentoring", studentBSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private byte[] buildMarksWorkbook(List<String[]> rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Marks");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("roll_number");
            header.createCell(1).setCellValue("marks_obtained");
            header.createCell(2).setCellValue("absent");
            header.createCell(3).setCellValue("remarks");
            int idx = 1;
            for (String[] r : rows) {
                Row row = sheet.createRow(idx++);
                for (int c = 0; c < r.length; c++) {
                    row.createCell(c).setCellValue(r[c]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private UUID createStudentAndSetPassword(
            MockHttpSession adminSession,
            String username,
            String admissionNumber,
            String fullName,
            UUID classId,
            String rollNumber) throws Exception {
        MvcResult result = postJson("/api/admin/students", Map.of(
                        "username", username,
                        "admissionNumber", admissionNumber,
                        "fullName", fullName,
                        "classSectionId", classId.toString(),
                        "rollNumber", rollNumber), adminSession)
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
