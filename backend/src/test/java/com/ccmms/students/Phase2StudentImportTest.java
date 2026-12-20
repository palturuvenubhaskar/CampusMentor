package com.ccmms.students;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.audit.AuditLog;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.Role;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.Batch;
import com.ccmms.institution.Branch;
import com.ccmms.institution.Department;
import com.ccmms.institution.Semester;
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class Phase2StudentImportTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";
    private static final String XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private AppUser admin;
    private AppUser mentor;
    private ClassSection classSection;

    @BeforeEach
    void setUp() {
        admin = createUserEntity(unique("admin"), PASSWORD, Role.ADMIN, false);
        mentor = createUserEntity(unique("mentor"), PASSWORD, Role.CLASS_MENTOR, false);

        Department dept = saveDepartment("CS");
        Branch branch = saveBranch(dept, "CSE");
        AcademicYear year = saveAcademicYear("2026-2027");
        Semester semester = saveSemester(year, 1);
        Batch batch = saveBatch("2026-2030");
        classSection = saveClass(saveSection(branch, 1, "A"), semester, batch, "CSE Year 1 Sem 1 A");
    }

    @Test
    void templateDownloadRequiresAdminAndProducesDocumentedWorkbook() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentor.getUsername(), PASSWORD);

        getJson("/api/admin/students/import/template", mentorSession).andExpect(status().isForbidden());

        MvcResult result = getJson("/api/admin/students/import/template", adminSession)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"student-import-template.xlsx\""))
                .andReturn();

        try (Workbook wb = WorkbookFactory.create(
                new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            assertThat(wb.getSheet("Students")).isNotNull();
            assertThat(wb.getSheet("Instructions")).isNotNull();
            Row header = wb.getSheet("Students").getRow(0);
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("admission_number");
            assertThat(header.getCell(1).getStringCellValue()).isEqualTo("roll_number");
            assertThat(header.getCell(2).getStringCellValue()).isEqualTo("full_name");
            assertThat(header.getCell(3).getStringCellValue()).isEqualTo("username");
        }
    }

    @Test
    void validWorkbookPreviewsAndCommitsOnceWithAuditAndNoPasswordsInAudit() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        String user1 = unique("imp1");
        String user2 = unique("imp2");

        byte[] xlsx = buildWorkbook(
                List.of("admission_number", "roll_number", "full_name", "username",
                        "date_of_birth", "email", "guardian_name", "guardian_relationship"),
                List.of(
                        List.of("ADM-IMP-01", "001", "Kiran Patel", user1,
                                "2008-03-10", "kiran@example.test", "Meena Patel", "Mother"),
                        List.of("ADM-IMP-02", "002", "Divya Nair", user2,
                                "2008-07-21", "divya@example.test", "Suresh Nair", "Father")));

        MockMultipartFile file = new MockMultipartFile("file", "students.xlsx", XLSX_MIME, xlsx);
        MvcResult previewResult = multipartPost(
                        "/api/admin/students/import/preview?classSectionId=" + classSection.getId(),
                        file, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.validCount").value(2))
                .andExpect(jsonPath("$.errorCount").value(0))
                .andExpect(jsonPath("$.duplicateCount").value(0))
                .andExpect(jsonPath("$.canCommit").value(true))
                .andReturn();

        // Preview never writes live student records.
        assertThat(studentRepository.existsByAdmissionNumberIgnoreCase("ADM-IMP-01")).isFalse();

        String previewId = readJson(previewResult).get("previewId").asText();
        MvcResult commitResult = postJson(
                        "/api/admin/students/import/" + previewId + "/commit", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(2))
                .andExpect(jsonPath("$.skippedCount").value(0))
                .andExpect(jsonPath("$.failedCount").value(0))
                .andExpect(jsonPath("$.createdStudents.length()").value(2))
                .andExpect(jsonPath("$.createdStudents[0].rollNumber").value("001"))
                .andExpect(jsonPath("$.createdStudents[0].temporaryPassword").isNotEmpty())
                .andReturn();

        assertThat(studentRepository.existsByAdmissionNumberIgnoreCase("ADM-IMP-01")).isTrue();
        assertThat(studentRepository.existsByAdmissionNumberIgnoreCase("ADM-IMP-02")).isTrue();

        // Single-use preview cannot be committed twice.
        postJson("/api/admin/students/import/" + previewId + "/commit", null, adminSession)
                .andExpect(status().isNotFound());

        JsonNode commitNode = readJson(commitResult);
        String tempPass = commitNode.get("createdStudents").get(0).get("temporaryPassword").asText();
        List<AuditLog> logs = auditLogRepository.findTop200ByOrderByCreatedAtDesc();
        assertThat(logs).extracting(AuditLog::getAction).contains("STUDENT_BULK_IMPORTED");
        assertThat(logs).allSatisfy(log -> {
            if (log.getAfterState() != null) {
                assertThat(log.getAfterState()).doesNotContain(tempPass);
            }
        });
    }

    @Test
    void missingHeadersDuplicatesAndInvalidRowsBlockCommitAndReportPerRow() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);

        // 1. Missing required header
        byte[] badHeaderXlsx = buildWorkbook(
                List.of("admission_number", "full_name", "unknown_col"),
                List.of(List.of("ADM-X-1", "Test Student", "foo")));
        MockMultipartFile badHeaderFile =
                new MockMultipartFile("file", "bad-headers.xlsx", XLSX_MIME, badHeaderXlsx);

        String badHeaderPreviewId = readJson(multipartPost(
                        "/api/admin/students/import/preview?classSectionId=" + classSection.getId(),
                        badHeaderFile, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCommit").value(false))
                .andExpect(jsonPath("$.headerErrors.length()").value(3))
                .andReturn()).get("previewId").asText();

        postJson("/api/admin/students/import/" + badHeaderPreviewId + "/commit", null, adminSession)
                .andExpect(status().isBadRequest());

        // 2. Existing student in DB + in-file duplicates + bad row format
        postJson("/api/admin/students", Map.of(
                        "username", "existinguser",
                        "admissionNumber", "ADM-EXIST-01",
                        "fullName", "Existing Student",
                        "classSectionId", classSection.getId().toString(),
                        "rollNumber", "010"), adminSession)
                .andExpect(status().isCreated());

        byte[] invalidRowsXlsx = buildWorkbook(
                List.of("admission_number", "roll_number", "full_name", "username", "date_of_birth", "email"),
                List.of(
                        List.of("ADM-NEW-01", "011", "Valid Row", unique("validu"), "2008-01-05", "ok@example.test"),
                        List.of("ADM-EXIST-01", "012", "Dup Admission", unique("dupadm"), "2008-01-05", "d1@example.test"),
                        List.of("ADM-NEW-03", "011", "Dup Roll In File", unique("duproll"), "2008-01-05", "d2@example.test"),
                        List.of("ADM-NEW-04", "014", "Bad Date Email", "x", "not-a-date", "bad-email")));

        MockMultipartFile invalidFile =
                new MockMultipartFile("file", "mixed.xlsx", XLSX_MIME, invalidRowsXlsx);

        MvcResult mixedPreview = multipartPost(
                        "/api/admin/students/import/preview?classSectionId=" + classSection.getId(),
                        invalidFile, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(4))
                .andExpect(jsonPath("$.validCount").value(1))
                .andExpect(jsonPath("$.duplicateCount").value(2))
                .andExpect(jsonPath("$.errorCount").value(1))
                .andExpect(jsonPath("$.canCommit").value(false))
                .andExpect(jsonPath("$.rows[1].status").value("DUPLICATE"))
                .andExpect(jsonPath("$.rows[2].status").value("DUPLICATE"))
                .andExpect(jsonPath("$.rows[3].status").value("ERROR"))
                .andReturn();

        String mixedPreviewId = readJson(mixedPreview).get("previewId").asText();
        postJson("/api/admin/students/import/" + mixedPreviewId + "/commit", null, adminSession)
                .andExpect(status().isBadRequest());

        // Nothing silently committed, not even the 1 valid row.
        assertThat(studentRepository.existsByAdmissionNumberIgnoreCase("ADM-NEW-01")).isFalse();
    }

    @Test
    void rejectsSpoofedNonXlsxFileAndFormulaCells() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);

        MockMultipartFile spoofed = new MockMultipartFile(
                "file", "fake.xlsx", XLSX_MIME, "not,an,excel,file".getBytes(StandardCharsets.UTF_8));
        multipartPost("/api/admin/students/import/preview?classSectionId=" + classSection.getId(),
                spoofed, adminSession)
                .andExpect(status().isBadRequest());

        byte[] formulaBytes;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("admission_number");
            header.createCell(1).setCellValue("roll_number");
            header.createCell(2).setCellValue("full_name");
            header.createCell(3).setCellValue("username");
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("ADM-F-1");
            row.createCell(1).setCellValue("020");
            row.createCell(2).setCellFormula("1+1");
            row.createCell(3).setCellValue(unique("formula"));
            wb.write(out);
            formulaBytes = out.toByteArray();
        }

        MockMultipartFile formulaFile = new MockMultipartFile("file", "formula.xlsx", XLSX_MIME, formulaBytes);
        multipartPost("/api/admin/students/import/preview?classSectionId=" + classSection.getId(),
                formulaFile, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCommit").value(false))
                .andExpect(jsonPath("$.errorCount").value(1))
                .andExpect(jsonPath("$.rows[0].status").value("ERROR"));
    }

    private static byte[] buildWorkbook(List<String> headers, List<List<String>> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < headers.size(); c++) {
                headerRow.createCell(c).setCellValue(headers.get(c));
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<String> values = rows.get(r);
                for (int c = 0; c < values.size(); c++) {
                    row.createCell(c).setCellValue(values.get(c));
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
