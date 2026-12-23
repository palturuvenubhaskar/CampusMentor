package com.ccmms.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.academics.BacklogRecordRepository;
import com.ccmms.academics.ExamRepository;
import com.ccmms.academics.MarkAuditRepository;
import com.ccmms.academics.MarkRecordRepository;
import com.ccmms.academics.SemesterResultRepository;
import com.ccmms.academics.SubjectOfferingRepository;
import com.ccmms.attendance.AttendanceAuditRepository;
import com.ccmms.attendance.AttendancePolicyRepository;
import com.ccmms.attendance.AttendanceRecordRepository;
import com.ccmms.audit.AuditLogRepository;
import com.ccmms.classmanagement.ClassMentorAssignmentRepository;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.classmanagement.Section;
import com.ccmms.classmanagement.SectionRepository;
import com.ccmms.development.DevelopmentRecordRepository;
import com.ccmms.files.FileMetadataRepository;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.AppUserRepository;
import com.ccmms.identity.FacultyProfileRepository;
import com.ccmms.identity.PasswordResetTokenRepository;
import com.ccmms.identity.Role;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.AcademicYearRepository;
import com.ccmms.institution.Batch;
import com.ccmms.institution.BatchRepository;
import com.ccmms.institution.Branch;
import com.ccmms.institution.BranchRepository;
import com.ccmms.institution.Department;
import com.ccmms.institution.DepartmentRepository;
import com.ccmms.institution.HodDepartmentAssignmentRepository;
import com.ccmms.institution.Semester;
import com.ccmms.institution.SemesterRepository;
import com.ccmms.institution.SubjectRepository;
import com.ccmms.leave.LeaveAttendanceConflictRepository;
import com.ccmms.leave.LeaveDecisionHistoryRepository;
import com.ccmms.leave.LeaveRequestRepository;
import com.ccmms.mentoring.MentoringSessionRepository;
import com.ccmms.students.GuardianRepository;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public abstract class IntegrationTestSupport {

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected AppUserRepository userRepository;
    @Autowired protected PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired protected FacultyProfileRepository facultyProfileRepository;
    @Autowired protected DepartmentRepository departmentRepository;
    @Autowired protected BranchRepository branchRepository;
    @Autowired protected AcademicYearRepository academicYearRepository;
    @Autowired protected SemesterRepository semesterRepository;
    @Autowired protected BatchRepository batchRepository;
    @Autowired protected SubjectRepository subjectRepository;
    @Autowired protected SectionRepository sectionRepository;
    @Autowired protected ClassSectionRepository classSectionRepository;
    @Autowired protected HodDepartmentAssignmentRepository hodAssignmentRepository;
    @Autowired protected ClassMentorAssignmentRepository mentorAssignmentRepository;
    @Autowired protected AuditLogRepository auditLogRepository;
    @Autowired protected StudentRepository studentRepository;
    @Autowired protected GuardianRepository guardianRepository;
    @Autowired protected StudentEnrollmentRepository studentEnrollmentRepository;
    @Autowired protected AttendanceRecordRepository attendanceRecordRepository;
    @Autowired protected AttendanceAuditRepository attendanceAuditRepository;
    @Autowired protected AttendancePolicyRepository attendancePolicyRepository;
    @Autowired protected FileMetadataRepository fileMetadataRepository;
    @Autowired protected LeaveRequestRepository leaveRequestRepository;
    @Autowired protected LeaveDecisionHistoryRepository leaveDecisionHistoryRepository;
    @Autowired protected LeaveAttendanceConflictRepository leaveAttendanceConflictRepository;
    @Autowired protected SubjectOfferingRepository subjectOfferingRepository;
    @Autowired protected ExamRepository examRepository;
    @Autowired protected MarkRecordRepository markRecordRepository;
    @Autowired protected MarkAuditRepository markAuditRepository;
    @Autowired protected SemesterResultRepository semesterResultRepository;
    @Autowired protected BacklogRecordRepository backlogRecordRepository;
    @Autowired protected MentoringSessionRepository mentoringSessionRepository;
    @Autowired protected DevelopmentRecordRepository developmentRecordRepository;

    protected static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected AppUser createUserEntity(String username, String rawPassword, Role role, boolean mustChangePassword) {
        return createUserEntity(username, rawPassword, role, true, mustChangePassword);
    }

    protected AppUser createUserEntity(
            String username, String rawPassword, Role role, boolean active, boolean mustChangePassword) {
        AppUser user = new AppUser(
                username.toLowerCase(Locale.ROOT),
                passwordEncoder.encode(rawPassword),
                "Test " + role.name() + " " + username,
                null,
                role,
                active,
                mustChangePassword);
        return userRepository.saveAndFlush(user);
    }

    /**
     * Real CSRF transport: the SPA reads the XSRF-TOKEN cookie and sends the same value
     * in the X-XSRF-TOKEN header. Avoids spring-security-test's csrf() post-processor,
     * which mutates the shared CsrfFilter's token repository for the whole test context.
     */
    private String cachedCsrfToken;

    protected String csrfToken() throws Exception {
        if (cachedCsrfToken == null) {
            MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                    .andExpect(status().isOk())
                    .andReturn();
            cachedCsrfToken = readJson(result).get("token").asText();
        }
        return cachedCsrfToken;
    }

    protected MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder builder) throws Exception {
        return builder.header("X-XSRF-TOKEN", csrfToken())
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrfToken()));
    }

    protected MockHttpSession login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(withCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    protected ResultActions getJson(String path, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = get(path);
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder);
    }

    protected ResultActions postJson(String path, Object body, MockHttpSession session) throws Exception {
        return mockMvc.perform(withBody(withCsrf(post(path)), body).session(session));
    }

    protected ResultActions patchJson(String path, Object body, MockHttpSession session) throws Exception {
        return mockMvc.perform(withBody(withCsrf(patch(path)), body).session(session));
    }

    protected ResultActions putJson(String path, Object body, MockHttpSession session) throws Exception {
        return mockMvc.perform(withBody(withCsrf(put(path)), body).session(session));
    }

    protected ResultActions deleteJson(String path, MockHttpSession session) throws Exception {
        return mockMvc.perform(withCsrf(delete(path)).session(session));
    }

    protected ResultActions postJsonNoSession(String path, Object body) throws Exception {
        return mockMvc.perform(withBody(withCsrf(post(path)), body));
    }

    protected ResultActions multipartPost(
            String path, MockMultipartFile file, MockHttpSession session) throws Exception {
        return mockMvc.perform(withCsrf(multipart(path).file(file)).session(session));
    }

    protected JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder builder, Object body)
            throws Exception {
        builder.contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            builder.content(new ObjectMapper().writeValueAsString(body));
        }
        return builder;
    }

    protected Department saveDepartment(String code) {
        return departmentRepository.saveAndFlush(new Department(
                code.toUpperCase(Locale.ROOT), "Department " + code));
    }

    protected Branch saveBranch(Department department, String code) {
        return branchRepository.saveAndFlush(new Branch(
                department.getId(), code.toUpperCase(Locale.ROOT), "Branch " + code));
    }

    protected AcademicYear saveAcademicYear(String name) {
        return academicYearRepository.saveAndFlush(new AcademicYear(
                name, LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31)));
    }

    protected Semester saveSemester(AcademicYear year, int number) {
        return semesterRepository.saveAndFlush(new Semester(year.getId(), number));
    }

    protected Batch saveBatch(String name) {
        return batchRepository.saveAndFlush(new Batch(name, 2026, 2030));
    }

    protected Section saveSection(Branch branch, int yearOfStudy, String name) {
        return sectionRepository.saveAndFlush(new Section(branch.getId(), yearOfStudy, name));
    }

    protected ClassSection saveClass(Section section, Semester semester, Batch batch, String name) {
        return classSectionRepository.saveAndFlush(new ClassSection(
                section.getId(), semester.getId(), batch.getId(), name));
    }
}
