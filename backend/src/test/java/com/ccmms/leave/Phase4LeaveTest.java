package com.ccmms.leave;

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
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class Phase4LeaveTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";
    private static final byte[] SAMPLE_PDF = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n"
            .getBytes(StandardCharsets.US_ASCII);

    private AppUser admin;
    private AppUser hodA;
    private AppUser mentorA;
    private AppUser mentorB;
    private ClassSection classA;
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
        Semester semester = saveSemester(year, 3);
        Batch batch = saveBatch("2026-2030");
        classA = saveClass(saveSection(branchA, 2, "A"), semester, batch, "CSE Year 2 Sem 3 A");
        classB = saveClass(saveSection(branchB, 2, "A"), semester, batch, "ECE Year 2 Sem 3 A");

        hodAssignmentRepository.saveAndFlush(new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classB.getId(), mentorB.getId(), admin.getId()));

        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        stuA1Username = unique("stua1");
        stuA1Id = createStudentAndSetPassword(adminSession, stuA1Username, "ADM-L-1", "Aarav Leave", classA.getId(), "01");

        stuB1Username = unique("stub1");
        createStudentAndSetPassword(adminSession, stuB1Username, "ADM-L-B1", "Rohan Other", classB.getId(), "01");
    }

    @Test
    void studentValidationMagicBytesOverlapAndPendingWithdrawal() throws Exception {
        MockHttpSession studentSession = login(stuA1Username, PASSWORD);

        // Date validation: endDate < startDate rejected
        mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .param("startDate", "2026-04-10")
                        .param("endDate", "2026-04-08")
                        .param("reason", "Family travel"))
                .session(studentSession))
                .andExpect(status().isBadRequest());

        // File security: spoofed PDF header rejected even with .pdf extension and application/pdf browser header
        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "attachment",
                "medical.pdf",
                "application/pdf",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .file(spoofedPdf)
                        .param("startDate", "2026-04-08")
                        .param("endDate", "2026-04-10")
                        .param("reason", "Medical leave"))
                .session(studentSession))
                .andExpect(status().isBadRequest());

        // Valid leave with real PDF attachment
        MockMultipartFile validPdf = new MockMultipartFile(
                "attachment",
                "medical-note.pdf",
                "application/octet-stream",
                SAMPLE_PDF);
        MvcResult created = mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .file(validPdf)
                        .param("startDate", "2026-04-08")
                        .param("endDate", "2026-04-10")
                        .param("reason", "Medical rest"))
                .session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.dayCount").value(3))
                .andExpect(jsonPath("$.supportingDocument.filename").value("medical-note.pdf"))
                .andExpect(jsonPath("$.supportingDocument.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.history[0].action").value("SUBMITTED"))
                .andReturn();

        UUID leaveId = UUID.fromString(readJson(created).get("id").asText());

        // Pending request does not modify attendance
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdOrderByAttendanceDateAsc(
                stuA1Id, classA.getId())).isEmpty();

        // Overlapping pending request blocked with 409 Conflict
        mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .param("startDate", "2026-04-09")
                        .param("endDate", "2026-04-11")
                        .param("reason", "Duplicate"))
                .session(studentSession))
                .andExpect(status().isConflict());

        // Student can download own private attachment
        mockMvc.perform(get("/api/student/me/leave-requests/" + leaveId + "/attachment").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")));

        // Withdraw pending request -> CANCELLED, unblocks overlapping resubmission
        postJson("/api/student/me/leave-requests/" + leaveId + "/cancel",
                Map.of("reason", "Plans changed"), studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.history.length()").value(2));

        // Now student can re-submit those dates
        mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .param("startDate", "2026-04-08")
                        .param("endDate", "2026-04-09")
                        .param("reason", "Resubmitted leave"))
                .session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void mentorReviewHolidayPreservationAndD07ConflictResolution() throws Exception {
        MockHttpSession studentSession = login(stuA1Username, PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        // Pre-mark March 2 = P, March 3 = H (Holiday), March 5 = A; March 4 remains Not Marked.
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 2), AttendanceStatus.P, mentorA.getId()));
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 3), AttendanceStatus.H, mentorA.getId()));
        attendanceRecordRepository.saveAndFlush(new AttendanceRecord(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 5), AttendanceStatus.A, mentorA.getId()));

        // Submit and reject first request (never modifies attendance, requires remarks)
        MvcResult rejectedReq = mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .param("startDate", "2026-03-02")
                        .param("endDate", "2026-03-05")
                        .param("reason", "Initial request"))
                .session(studentSession))
                .andExpect(status().isOk())
                .andReturn();
        UUID rejectedId = UUID.fromString(readJson(rejectedReq).get("id").asText());

        // Dashboard pending count shows 1
        getJson("/api/mentor/dashboard", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingLeaveCount").value(1));

        postJson("/api/mentor/leave-requests/" + rejectedId + "/reject",
                Map.of("remarks", "Missing prior notice"), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewerRemarks").value("Missing prior notice"));

        // Invalid transition: cannot approve a rejected leave request
        postJson("/api/mentor/leave-requests/" + rejectedId + "/approve",
                Map.of("remarks", "Try again"), mentorSession)
                .andExpect(status().isConflict());

        // Re-submit valid request for March 2..5
        MvcResult validReq = mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .param("startDate", "2026-03-02")
                        .param("endDate", "2026-03-05")
                        .param("reason", "Confirmed fever"))
                .session(studentSession))
                .andExpect(status().isOk())
                .andReturn();
        UUID approveId = UUID.fromString(readJson(validReq).get("id").asText());

        // Approve leave:
        // - March 4 (unmarked) -> L
        // - March 3 (H) -> preserved as H without conflict
        // - March 2 (P) and March 5 (A) -> preserved intact and flagged as PENDING D-07 conflicts!
        MvcResult approved = postJson("/api/mentor/leave-requests/" + approveId + "/approve",
                Map.of("remarks", "Get well soon"), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.conflicts.length()").value(2))
                .andExpect(jsonPath("$.conflicts[0].conflictDate").value("2026-03-02"))
                .andExpect(jsonPath("$.conflicts[0].existingStatus").value("P"))
                .andExpect(jsonPath("$.conflicts[0].resolution").value("PENDING"))
                .andExpect(jsonPath("$.conflicts[1].conflictDate").value("2026-03-05"))
                .andExpect(jsonPath("$.conflicts[1].existingStatus").value("A"))
                .andReturn();

        JsonNode approvedJson = readJson(approved);
        String conflictMar2 = approvedJson.get("conflicts").get(0).get("id").asText();
        String conflictMar5 = approvedJson.get("conflicts").get(1).get("id").asText();

        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 2)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.P);
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 3)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.H);
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 4)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.L);
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 5)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.A);

        // Resolve March 2 conflict -> REPLACE_WITH_L (reason required)
        postJson("/api/mentor/leave-requests/" + approveId + "/conflicts/" + conflictMar2 + "/resolve",
                Map.of("resolution", "REPLACE_WITH_L", "reason", "Marked P before doctor certificate"),
                mentorSession)
                .andExpect(status().isOk());
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 2)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.L);

        // Resolve March 5 conflict -> KEEP_EXISTING
        postJson("/api/mentor/leave-requests/" + approveId + "/conflicts/" + conflictMar5 + "/resolve",
                Map.of("resolution", "KEEP_EXISTING", "reason", "Morning exam absence stands"),
                mentorSession)
                .andExpect(status().isOk());
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 3, 5)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.A);

        // Resolving again -> 409 Conflict
        postJson("/api/mentor/leave-requests/" + approveId + "/conflicts/" + conflictMar5 + "/resolve",
                Map.of("resolution", "REPLACE_WITH_L", "reason", "Re-resolve"),
                mentorSession)
                .andExpect(status().isConflict());

        // Official attendance register reflects L on Mar 2 & Mar 4, H on Mar 3, A on Mar 5
        getJson("/api/mentor/attendance/register?year=2026&month=3", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[0].statuses['2']").value("L"))
                .andExpect(jsonPath("$.students[0].statuses['3']").value("H"))
                .andExpect(jsonPath("$.students[0].statuses['4']").value("L"))
                .andExpect(jsonPath("$.students[0].statuses['5']").value("A"));
    }

    @Test
    void approvedDateAdjustmentAndReversalAuditTrail() throws Exception {
        MockHttpSession studentSession = login(stuA1Username, PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        // Submit & approve May 4..6
        MvcResult created = mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .param("startDate", "2026-05-04")
                        .param("endDate", "2026-05-06")
                        .param("reason", "Conference"))
                .session(studentSession))
                .andExpect(status().isOk())
                .andReturn();
        UUID leaveId = UUID.fromString(readJson(created).get("id").asText());

        postJson("/api/mentor/leave-requests/" + leaveId + "/approve",
                Map.of("remarks", "Approved"), mentorSession)
                .andExpect(status().isOk());

        // Adjust dates to May 5..7 (May 4 L removed; May 7 L added)
        putJson("/api/mentor/leave-requests/" + leaveId + "/dates",
                Map.of("startDate", "2026-05-05", "endDate", "2026-05-07", "reason", "Schedule shifted by 1 day"),
                mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value("2026-05-05"))
                .andExpect(jsonPath("$.endDate").value("2026-05-07"));

        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 5, 4))).isEmpty();
        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdAndAttendanceDate(
                stuA1Id, classA.getId(), LocalDate.of(2026, 5, 7)).orElseThrow().getStatus())
                .isEqualTo(AttendanceStatus.L);

        // Reverse approved leave -> removes L on May 5..7, preserves approval decision history, records reversal audit
        postJson("/api/mentor/leave-requests/" + leaveId + "/reverse",
                Map.of("reason", "Conference cancelled"), mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.reviewedByUsername").value(mentorA.getUsername()))
                .andExpect(jsonPath("$.cancelledByUsername").value(mentorA.getUsername()))
                .andExpect(jsonPath("$.cancellationReason").value("Conference cancelled"));

        assertThat(attendanceRecordRepository.findByStudentIdAndClassSectionIdOrderByAttendanceDateAsc(
                stuA1Id, classA.getId())).isEmpty();
        assertThat(attendanceAuditRepository.findByClassSectionIdAndAttendanceDateBetweenOrderByChangedAtDesc(
                classA.getId(), LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31)))
                .hasSizeGreaterThanOrEqualTo(6);
    }

    @Test
    void negativeAuthorizationAndPrivateAttachmentIsolation() throws Exception {
        MockHttpSession studentASession = login(stuA1Username, PASSWORD);
        MockHttpSession studentBSession = login(stuB1Username, PASSWORD);
        MockHttpSession mentorASession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession mentorBSession = login(mentorB.getUsername(), PASSWORD);
        MockHttpSession hodASession = login(hodA.getUsername(), PASSWORD);

        MockMultipartFile validPdf = new MockMultipartFile(
                "attachment", "private-letter.pdf", "application/pdf", SAMPLE_PDF);
        MvcResult created = mockMvc.perform(withCsrf(multipart("/api/student/me/leave-requests")
                        .file(validPdf)
                        .param("startDate", "2026-06-10")
                        .param("endDate", "2026-06-11")
                        .param("reason", "Confidential medical checkup"))
                .session(studentASession))
                .andExpect(status().isOk())
                .andReturn();
        UUID leaveAId = UUID.fromString(readJson(created).get("id").asText());

        // Student B cannot withdraw or download Student A's attachment
        postJson("/api/student/me/leave-requests/" + leaveAId + "/cancel",
                Map.of("reason", "Tamper"), studentBSession)
                .andExpect(status().isForbidden());
        getJson("/api/student/me/leave-requests/" + leaveAId + "/attachment", studentBSession)
                .andExpect(status().isForbidden());

        // Student A cannot approve own request
        postJson("/api/mentor/leave-requests/" + leaveAId + "/approve",
                Map.of("remarks", "Self-approve"), studentASession)
                .andExpect(status().isForbidden());

        // Unassigned Mentor B (Class B) cannot view/approve/reject/download Class A leave
        postJson("/api/mentor/leave-requests/" + leaveAId + "/approve",
                Map.of("remarks", "Wrong mentor"), mentorBSession)
                .andExpect(status().isForbidden());
        postJson("/api/mentor/leave-requests/" + leaveAId + "/reject",
                Map.of("remarks", "Wrong mentor"), mentorBSession)
                .andExpect(status().isForbidden());
        getJson("/api/mentor/leave-requests/" + leaveAId + "/attachment", mentorBSession)
                .andExpect(status().isForbidden());

        // HOD A can read Class A leave requests & attachment, rejected on Class B, cannot approve/reject
        getJson("/api/hod/leave-requests", hodASession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(leaveAId.toString()));
        getJson("/api/hod/leave-requests/" + leaveAId + "/attachment", hodASession)
                .andExpect(status().isOk());
        getJson("/api/hod/leave-requests?classSectionId=" + classB.getId(), hodASession)
                .andExpect(status().isForbidden());
        postJson("/api/mentor/leave-requests/" + leaveAId + "/approve",
                Map.of("remarks", "HOD cannot decide"), hodASession)
                .andExpect(status().isForbidden());

        // Mentor A can download private attachment for assigned Class A
        getJson("/api/mentor/leave-requests/" + leaveAId + "/attachment", mentorASession)
                .andExpect(status().isOk());

        // Unauthenticated download blocked
        getJson("/api/mentor/leave-requests/" + leaveAId + "/attachment", null)
                .andExpect(status().isUnauthorized());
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
