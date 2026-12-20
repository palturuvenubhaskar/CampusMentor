package com.ccmms.hardening;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.Section;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.Role;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.Batch;
import com.ccmms.institution.Branch;
import com.ccmms.institution.Department;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.Semester;
import com.ccmms.institution.Subject;
import com.ccmms.students.Guardian;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class Phase7HardeningAndE2ETest extends IntegrationTestSupport {

    @Test
    void realisticSixtyStudentRegisterPerformanceSecurityHeadersAndPilotMetrics() throws Exception {
        AppUser admin = createUserEntity(unique("adm7"), "StrongPass123", Role.ADMIN, false);
        AppUser mentor = createUserEntity(unique("men7"), "StrongPass123", Role.CLASS_MENTOR, false);

        Department dept = saveDepartment(unique("d7"));
        Branch branch = saveBranch(dept, unique("b7"));
        AcademicYear year = saveAcademicYear(unique("2026-27"));
        Semester sem = saveSemester(year, 1);
        Batch batch = saveBatch(unique("Batch7"));
        Section section = saveSection(branch, 1, "A");
        ClassSection classSection = saveClass(section, sem, batch, "CSE-1A-" + unique("c"));
        mentorAssignmentRepository.saveAndFlush(
                new ClassMentorAssignment(classSection.getId(), mentor.getId(), admin.getId()));

        List<UUID> studentIds = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            String suffix = String.format("%02d", i) + "-" + UUID.randomUUID().toString().substring(0, 6);
            AppUser stuUser = createUserEntity("stu7_" + suffix, "StrongPass123", Role.STUDENT, false);
            Student student = i <= 30
                    ? new Student(
                            stuUser.getId(),
                            "ADM7-" + suffix,
                            "Student " + i,
                            LocalDate.of(2007, 1, 15),
                            null,
                            "9876543210",
                            "student" + suffix + "@college.edu",
                            null,
                            true)
                    : new Student(stuUser.getId(), "ADM7-" + suffix, "Student " + i, null, null, null, null, null, true);
            studentRepository.save(student);
            if (i <= 30) {
                guardianRepository.save(new Guardian(
                        student.getId(), "Guardian " + i, "Parent", "9876500000", null, true));
            }
            studentEnrollmentRepository.save(new StudentEnrollment(
                    student.getId(), classSection.getId(), String.format("%03d", i), admin.getId()));
            studentIds.add(student.getId());
        }
        studentRepository.flush();
        guardianRepository.flush();
        studentEnrollmentRepository.flush();

        // Mark 20 days x 60 students = 1,200 daily entries via HTTP PUT
        List<Map<String, Object>> entries = new ArrayList<>(1200);
        for (int day = 1; day <= 20; day++) {
            String dateStr = String.format("2026-08-%02d", day);
            for (int s = 0; s < studentIds.size(); s++) {
                entries.add(Map.of(
                        "studentId", studentIds.get(s).toString(),
                        "date", dateStr,
                        "status", (s + day) % 7 == 0 ? "A" : "P"));
            }
        }

        MockHttpSession mentorSession = login(mentor.getUsername(), "StrongPass123");
        MockHttpSession adminSession = login(admin.getUsername(), "StrongPass123");

        long saveStartMs = System.currentTimeMillis();
        putJson("/api/mentor/attendance/entries", Map.of("entries", entries), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students.length()").value(60));
        long saveElapsedMs = System.currentTimeMillis() - saveStartMs;

        long fetchStartMs = System.currentTimeMillis();
        getJson("/api/mentor/attendance/register?year=2026&month=8", mentorSession)
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(jsonPath("$.students.length()").value(60));
        long fetchElapsedMs = System.currentTimeMillis() - fetchStartMs;

        assertThat(saveElapsedMs).isLessThan(5_000L);
        assertThat(fetchElapsedMs).isLessThan(2_000L);

        // Pilot metrics API returns real PostgreSQL aggregates for PRD section 9
        getJson("/api/admin/pilot-metrics", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeStudents").value(org.hamcrest.Matchers.greaterThanOrEqualTo(60)))
                .andExpect(jsonPath("$.profilesWithCoreData").value(org.hamcrest.Matchers.greaterThanOrEqualTo(30)))
                .andExpect(jsonPath("$.totalAttendanceEntries").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1200)))
                .andExpect(jsonPath("$.auditLogCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(0)));
    }

    @Test
    void securityChecklistAndDeactivatedSessionInvalidation() throws Exception {
        AppUser admin = createUserEntity(unique("admSec"), "StrongPass123", Role.ADMIN, false);
        AppUser hodA = createUserEntity(unique("hodA"), "StrongPass123", Role.HOD, false);
        AppUser mentorA = createUserEntity(unique("menA"), "StrongPass123", Role.CLASS_MENTOR, false);
        AppUser mentorB = createUserEntity(unique("menB"), "StrongPass123", Role.CLASS_MENTOR, false);
        AppUser stuAUser = createUserEntity(unique("stuA"), "StrongPass123", Role.STUDENT, false);
        AppUser stuBUser = createUserEntity(unique("stuB"), "StrongPass123", Role.STUDENT, false);

        Department deptA = saveDepartment(unique("dA"));
        Department deptB = saveDepartment(unique("dB"));
        hodAssignmentRepository.saveAndFlush(
                new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));

        Branch branchA = saveBranch(deptA, unique("bA"));
        Branch branchB = saveBranch(deptB, unique("bB"));
        AcademicYear year = saveAcademicYear(unique("2026-27"));
        Semester sem = saveSemester(year, 1);
        Batch batch = saveBatch(unique("BSec"));
        Section secA = saveSection(branchA, 1, "A");
        Section secB = saveSection(branchB, 1, "B");
        ClassSection classA = saveClass(secA, sem, batch, "ClassA-" + unique("c"));
        ClassSection classB = saveClass(secB, sem, batch, "ClassB-" + unique("c"));
        mentorAssignmentRepository.saveAndFlush(
                new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(
                new ClassMentorAssignment(classB.getId(), mentorB.getId(), admin.getId()));

        Student stuA = studentRepository.saveAndFlush(
                new Student(stuAUser.getId(), unique("ADMA"), "Student A", null, null, null, null, null, true));
        Student stuB = studentRepository.saveAndFlush(
                new Student(stuBUser.getId(), unique("ADMB"), "Student B", null, null, null, null, null, true));
        studentEnrollmentRepository.saveAndFlush(
                new StudentEnrollment(stuA.getId(), classA.getId(), "A01", admin.getId()));
        studentEnrollmentRepository.saveAndFlush(
                new StudentEnrollment(stuB.getId(), classB.getId(), "B01", admin.getId()));

        MockHttpSession adminSession = login(admin.getUsername(), "StrongPass123");
        MockHttpSession hodASession = login(hodA.getUsername(), "StrongPass123");
        MockHttpSession mentorASession = login(mentorA.getUsername(), "StrongPass123");
        MockHttpSession stuASession = login(stuAUser.getUsername(), "StrongPass123");
        MockHttpSession stuBSession = login(stuBUser.getUsername(), "StrongPass123");

        // Student A submits leave with a valid PDF attachment
        byte[] pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n"
                .getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile medicalPdf = new MockMultipartFile(
                "attachment", "medical.pdf", "application/pdf", pdfBytes);
        MvcResult leaveRes = mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .file(medicalPdf)
                        .param("startDate", "2026-09-10")
                        .param("endDate", "2026-09-11")
                        .param("reason", "Medical rest"))
                        .session(stuASession))
                .andExpect(status().isOk())
                .andReturn();
        UUID leaveId = UUID.fromString(readJson(leaveRes).get("id").asText());

        // 1. Mentor cannot access unassigned Class B or Student B
        getJson("/api/mentor/students/" + stuB.getId(), mentorASession).andExpect(status().isForbidden());
        getJson("/api/mentor/leave-requests/" + leaveId + "/attachment", login(mentorB.getUsername(), "StrongPass123"))
                .andExpect(status().isForbidden());

        // 2. HOD A cannot access Dept B class
        getJson("/api/hod/classes/" + classB.getId() + "/attendance?year=2026&month=9", hodASession)
                .andExpect(status().isForbidden());
        getJson("/api/hod/students/" + stuB.getId(), hodASession)
                .andExpect(status().isForbidden());

        // 3. Student B cannot access Student A leave document or records; Student A cannot self-approve or edit attendance/profile
        getJson("/api/student/me/leave-requests/" + leaveId + "/attachment", stuBSession)
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/me/leave-requests/" + leaveId + "/attachment"))
                .andExpect(status().isUnauthorized());
        postJson("/api/mentor/leave-requests/" + leaveId + "/approve", Map.of("remarks", "self"), stuASession)
                .andExpect(status().isForbidden());
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(Map.of("studentId", stuA.getId().toString(), "date", "2026-09-01", "status", "P"))),
                stuASession)
                .andExpect(status().isForbidden());
        patchJson("/api/admin/students/" + stuA.getId(), Map.of("fullName", "Hacked"), stuASession)
                .andExpect(status().isForbidden());

        // 4. Pilot metrics recorded non-zero forbidden access count during these boundary tests
        JsonNode metrics = readJson(getJson("/api/admin/pilot-metrics", adminSession)
                .andExpect(status().isOk())
                .andReturn());
        assertThat(metrics.get("forbiddenAccessCount").asLong()).isGreaterThan(0L);

        // 5. Deactivating Mentor A immediately invalidates Mentor A's active session on the very next request
        postJson("/api/admin/users/" + mentorA.getId() + "/deactivate", null, adminSession)
                .andExpect(status().isOk());
        getJson("/api/mentor/dashboard", mentorASession)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void longitudinalAcademicYearTransitionPreservesHistoricalAttendanceAndMarks() throws Exception {
        AppUser admin = createUserEntity(unique("admLong"), "StrongPass123", Role.ADMIN, false);
        AppUser hod = createUserEntity(unique("hodLong"), "StrongPass123", Role.HOD, false);
        AppUser mentorSem1 = createUserEntity(unique("menS1"), "StrongPass123", Role.CLASS_MENTOR, false);
        AppUser mentorSem2 = createUserEntity(unique("menS2"), "StrongPass123", Role.CLASS_MENTOR, false);

        Department dept = saveDepartment(unique("dLong"));
        hodAssignmentRepository.saveAndFlush(
                new HodDepartmentAssignment(dept.getId(), hod.getId(), admin.getId()));
        Branch branch = saveBranch(dept, unique("bLong"));
        AcademicYear y1 = saveAcademicYear(unique("2026-27"));
        Semester sem1 = saveSemester(y1, 1);
        AcademicYear y2 = saveAcademicYear(unique("2027-28"));
        Semester sem2 = saveSemester(y2, 2);
        Batch batch = saveBatch(unique("BLong"));
        Section sec1 = saveSection(branch, 1, "A");
        Section sec2 = saveSection(branch, 2, "A");
        ClassSection classSem1 = saveClass(sec1, sem1, batch, "CSE-Y1S1-" + unique("c"));
        ClassSection classSem2 = saveClass(sec2, sem2, batch, "CSE-Y2S2-" + unique("c"));

        mentorAssignmentRepository.saveAndFlush(
                new ClassMentorAssignment(classSem1.getId(), mentorSem1.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(
                new ClassMentorAssignment(classSem2.getId(), mentorSem2.getId(), admin.getId()));

        Subject cs101 = subjectRepository.saveAndFlush(
                new Subject(dept.getId(), unique("CS101"), "Programming I", BigDecimal.valueOf(4)));

        MockHttpSession adminSession = login(admin.getUsername(), "StrongPass123");
        MockHttpSession hodSession = login(hod.getUsername(), "StrongPass123");
        MockHttpSession mentor1Session = login(mentorSem1.getUsername(), "StrongPass123");
        MockHttpSession mentor2Session = login(mentorSem2.getUsername(), "StrongPass123");

        // Admin creates student in Sem 1
        String stuUsername = unique("stuLong");
        Map<String, Object> createStudent = new LinkedHashMap<>();
        createStudent.put("username", stuUsername);
        createStudent.put("admissionNumber", unique("ADMLONG"));
        createStudent.put("fullName", "Priya Longitudinal");
        createStudent.put("classSectionId", classSem1.getId().toString());
        createStudent.put("rollNumber", "101");
        createStudent.put("dateOfBirth", "2007-05-12");
        createStudent.put("email", "priya.long@college.edu");
        createStudent.put("phone", "9876512345");
        createStudent.put("guardianName", "Meena Longitudinal");
        createStudent.put("guardianRelationship", "Mother");
        createStudent.put("guardianPhone", "9876512346");

        JsonNode created = readJson(postJson("/api/admin/students", createStudent, adminSession)
                .andExpect(status().isCreated())
                .andReturn());
        UUID studentId = UUID.fromString(created.get("student").get("id").asText());
        String tempPass = created.get("temporaryPassword").asText();

        // Student logs in and changes forced temporary password
        MockHttpSession studentSession = login(stuUsername, tempPass);
        postJson("/api/auth/change-password",
                Map.of("currentPassword", tempPass, "newPassword", "StudentPass999"), studentSession)
                .andExpect(status().isNoContent());

        // Sem 1 attendance (3 Present, 1 Absent => 75.00%)
        putJson("/api/mentor/attendance/entries", Map.of(
                        "entries", List.of(
                                Map.of("studentId", studentId.toString(), "date", "2026-08-03", "status", "P"),
                                Map.of("studentId", studentId.toString(), "date", "2026-08-04", "status", "P"),
                                Map.of("studentId", studentId.toString(), "date", "2026-08-05", "status", "P"),
                                Map.of("studentId", studentId.toString(), "date", "2026-08-06", "status", "A"))),
                mentor1Session)
                .andExpect(status().isOk());

        // Sem 1 offering + exam + marks entered by Mentor 1 and verified by HOD
        JsonNode offering = readJson(postJson("/api/mentor/academics/offerings",
                        Map.of("subjectId", cs101.getId().toString(), "credits", 4), mentor1Session)
                .andExpect(status().isOk())
                .andReturn());
        UUID offeringId = UUID.fromString(offering.get("id").asText());

        JsonNode exam = readJson(postJson("/api/mentor/academics/offerings/" + offeringId + "/exams",
                        Map.of("name", "End Sem", "examType", "SEMESTER_EXAM", "maxMarks", 100, "weightagePercent", 100),
                        mentor1Session)
                .andExpect(status().isOk())
                .andReturn());
        UUID examId = UUID.fromString(exam.get("id").asText());

        putJson("/api/mentor/academics/exams/" + examId + "/marks",
                Map.of("entries", List.of(Map.of("studentId", studentId.toString(), "marksObtained", 85, "absent", false))),
                mentor1Session)
                .andExpect(status().isOk());
        postJson("/api/mentor/academics/exams/" + examId + "/submit", Map.of(), mentor1Session)
                .andExpect(status().isOk());
        postJson("/api/hod/academics/exams/" + examId + "/verify", Map.of("remarks", "Approved Sem 1"), hodSession)
                .andExpect(status().isOk());

        // Academic-year transition: Admin advances student to Sem 2 (immutable D-05 transition)
        postJson("/api/admin/students/" + studentId + "/enrollments",
                        Map.of("classSectionId", classSem2.getId().toString(), "rollNumber", "201",
                                "reason", "Promoted to Year 2 Semester 2"),
                        adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollments.length()").value(2))
                .andExpect(jsonPath("$.currentEnrollment.rollNumber").value("201"));

        // Sem 2 mentor now has scope; Sem 1 mentor is blocked from moving forward or touching Sem 2 student
        getJson("/api/mentor/students/" + studentId, mentor1Session).andExpect(status().isForbidden());
        getJson("/api/mentor/students/" + studentId, mentor2Session).andExpect(status().isOk());

        // Historical Sem 1 attendance (75.00%) and verified Sem 1 SGPA (9.00 for 85%) remain intact for student!
        getJson("/api/student/me/attendance?classSectionId=" + classSem1.getId() + "&year=2026&month=8", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallStats.officialPercentage").value(75.0));

        getJson("/api/student/me/reports/summary", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollments.length()").value(2))
                .andExpect(jsonPath("$.academics.cgpa").value(9.0))
                .andExpect(jsonPath("$.academics.semesters[1].activeEnrollment").value(false))
                .andExpect(jsonPath("$.academics.semesters[1].sgpa").value(9.0));
    }
}
