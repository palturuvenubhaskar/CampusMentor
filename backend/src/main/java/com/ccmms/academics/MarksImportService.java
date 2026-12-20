package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.MarkEntryInput;
import com.ccmms.academics.AcademicsDtos.MarksImportCommitResultDto;
import com.ccmms.academics.AcademicsDtos.MarksImportPreviewDto;
import com.ccmms.academics.AcademicsDtos.MarksImportRowDto;
import com.ccmms.academics.AcademicsDtos.MarksImportRowStatus;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentRepository;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MarksImportService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_DATA_ROWS = 1000;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);

    private static final List<String> TEMPLATE_HEADERS = List.of(
            "roll_number",
            "admission_number",
            "student_name",
            "marks_obtained",
            "absent",
            "remarks");
    private static final List<String> REQUIRED_HEADERS = List.of("roll_number", "marks_obtained");
    private static final Set<String> KNOWN_HEADERS = Set.copyOf(TEMPLATE_HEADERS);

    private final AccessScopeService accessScopeService;
    private final AcademicsService academicsService;
    private final StudentRepository studentRepository;

    private final Map<UUID, CachedMarksPreview> previewCache = new ConcurrentHashMap<>();

    public MarksImportService(
            AccessScopeService accessScopeService,
            AcademicsService academicsService,
            StudentRepository studentRepository) {
        this.accessScopeService = accessScopeService;
        this.academicsService = academicsService;
        this.studentRepository = studentRepository;
    }

    @Transactional(readOnly = true)
    public byte[] generateTemplate(UUID examId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = academicsService.findExam(examId);
        SubjectOffering offering = academicsService.findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        List<StudentEnrollment> roster = academicsService.activeRoster(offering.getClassSectionId());
        Map<UUID, Student> students = studentRepository.findAllById(
                        roster.stream().map(StudentEnrollment::getStudentId).toList())
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));

        try (Workbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Marks");
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);

            Row header = sheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.size(); i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(TEMPLATE_HEADERS.get(i));
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 20 * 256);
            }

            int r = 1;
            for (StudentEnrollment enrollment : roster) {
                Student s = students.get(enrollment.getStudentId());
                if (s == null || !s.isActive()) {
                    continue;
                }
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(enrollment.getRollNumber());
                row.createCell(1).setCellValue(s.getAdmissionNumber());
                row.createCell(2).setCellValue(s.getFullName());
                row.createCell(3).setCellValue("");
                row.createCell(4).setCellValue("NO");
                row.createCell(5).setCellValue("");
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not build marks import template", ex);
        }
    }

    @Transactional(readOnly = true)
    public MarksImportPreviewDto preview(UUID examId, MultipartFile file) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = academicsService.findExam(examId);
        SubjectOffering offering = academicsService.findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (!AcademicsService.isEditable(exam)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Exam marks are " + exam.getVerificationStatus() + "; reopen to Draft before importing");
        }

        byte[] bytes = readAndVerifyUpload(file);
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        List<String> headerErrors = new ArrayList<>();
        List<ParsedMarkRow> parsedRows = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if (workbook.getNumberOfSheets() == 0) {
                headerErrors.add("Workbook contains no sheets.");
            } else {
                Sheet sheet = workbook.getSheet("Marks");
                if (sheet == null) {
                    sheet = workbook.getSheetAt(0);
                }
                Row headerRow = sheet.getRow(sheet.getFirstRowNum());
                if (headerRow == null) {
                    headerErrors.add("Header row is missing.");
                } else {
                    Map<String, Integer> columns = parseHeaders(headerRow, formatter, headerErrors);
                    if (headerErrors.isEmpty()) {
                        int first = headerRow.getRowNum() + 1;
                        for (int idx = first; idx <= sheet.getLastRowNum(); idx++) {
                            Row row = sheet.getRow(idx);
                            if (isRowBlank(row, columns.values(), formatter)) {
                                continue;
                            }
                            if (parsedRows.size() >= MAX_DATA_ROWS) {
                                headerErrors.add("Import exceeds the maximum of " + MAX_DATA_ROWS + " rows.");
                                break;
                            }
                            parsedRows.add(extractRow(idx + 1, row, columns, formatter));
                        }
                    }
                }
            }
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Could not read Excel file. Upload a valid .xlsx workbook.");
        }

        if (headerErrors.isEmpty() && parsedRows.isEmpty()) {
            headerErrors.add("No data rows were found below the header row.");
        }

        List<StudentEnrollment> roster = academicsService.activeRoster(offering.getClassSectionId());
        Map<UUID, Student> students = studentRepository.findAllById(
                        roster.stream().map(StudentEnrollment::getStudentId).toList())
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<String, StudentEnrollment> byRoll = new HashMap<>();
        for (StudentEnrollment e : roster) {
            Student s = students.get(e.getStudentId());
            if (s != null && s.isActive()) {
                byRoll.put(e.getRollNumber().trim().toLowerCase(Locale.ROOT), e);
            }
        }

        List<MarksImportRowDto> rowDtos = new ArrayList<>();
        List<MarkEntryInput> validatedInputs = new ArrayList<>();
        Map<String, Integer> seenRolls = new HashMap<>();
        int validCount = 0;
        int duplicateCount = 0;
        int errorCount = 0;

        if (headerErrors.isEmpty()) {
            for (ParsedMarkRow parsed : parsedRows) {
                List<String> errors = new ArrayList<>(parsed.cellErrors());
                boolean isDuplicate = false;

                String rollKey = parsed.rollNumber().toLowerCase(Locale.ROOT);
                StudentEnrollment matched = null;
                Student matchedStudent = null;

                if (parsed.rollNumber().isBlank()) {
                    errors.add("roll_number is required.");
                } else {
                    Integer prevRow = seenRolls.putIfAbsent(rollKey, parsed.rowNumber());
                    if (prevRow != null) {
                        isDuplicate = true;
                        errors.add("Duplicate roll_number '" + parsed.rollNumber() + "' (first seen on row " + prevRow + ").");
                    } else {
                        matched = byRoll.get(rollKey);
                        if (matched == null) {
                            errors.add("No active student with roll_number '" + parsed.rollNumber() + "' in this class.");
                        } else {
                            matchedStudent = students.get(matched.getStudentId());
                            if (!parsed.admissionNumber().isBlank()
                                    && matchedStudent != null
                                    && !matchedStudent.getAdmissionNumber().equalsIgnoreCase(parsed.admissionNumber())) {
                                errors.add("admission_number does not match student on roster ("
                                        + matchedStudent.getAdmissionNumber() + ").");
                            }
                        }
                    }
                }

                BigDecimal parsedMarks = null;
                boolean absent = false;
                if (!parsed.absentRaw().isBlank()) {
                    String normalized = parsed.absentRaw().trim().toUpperCase(Locale.ROOT);
                    if (normalized.equals("YES") || normalized.equals("TRUE") || normalized.equals("1") || normalized.equals("Y")) {
                        absent = true;
                    } else if (!normalized.equals("NO") && !normalized.equals("FALSE") && !normalized.equals("0") && !normalized.equals("N")) {
                        errors.add("absent must be YES or NO.");
                    }
                }

                if (!absent) {
                    if (parsed.marksRaw().isBlank()) {
                        errors.add("marks_obtained is required unless absent is YES.");
                    } else {
                        try {
                            parsedMarks = new BigDecimal(parsed.marksRaw().trim());
                            if (parsedMarks.compareTo(BigDecimal.ZERO) < 0
                                    || parsedMarks.compareTo(exam.getMaxMarks()) > 0) {
                                errors.add("marks_obtained must be between 0 and " + exam.getMaxMarks() + ".");
                            }
                        } catch (NumberFormatException ex) {
                            errors.add("marks_obtained must be a valid number.");
                        }
                    }
                }

                MarksImportRowStatus status;
                if (errors.isEmpty() && matched != null) {
                    status = MarksImportRowStatus.VALID;
                    validCount++;
                    validatedInputs.add(new MarkEntryInput(
                            matched.getStudentId(),
                            parsedMarks,
                            absent,
                            parsed.remarks().isBlank() ? null : parsed.remarks()));
                } else if (isDuplicate) {
                    status = MarksImportRowStatus.DUPLICATE;
                    duplicateCount++;
                } else {
                    status = MarksImportRowStatus.ERROR;
                    errorCount++;
                }

                rowDtos.add(new MarksImportRowDto(
                        parsed.rowNumber(),
                        parsed.rollNumber(),
                        parsed.admissionNumber(),
                        matchedStudent == null ? "" : matchedStudent.getFullName(),
                        parsedMarks,
                        absent,
                        parsed.remarks(),
                        status,
                        errors));
            }
        }

        boolean canCommit = headerErrors.isEmpty()
                && validCount > 0
                && duplicateCount == 0
                && errorCount == 0;

        purgeExpiredPreviews();
        UUID previewId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plus(PREVIEW_TTL);
        if (canCommit) {
            previewCache.put(previewId, new CachedMarksPreview(
                    previewId,
                    mentor.getId(),
                    exam.getId(),
                    offering.getClassSectionId(),
                    validatedInputs,
                    expiresAt));
        }

        return new MarksImportPreviewDto(
                previewId,
                exam.getId(),
                exam.getName(),
                exam.getMaxMarks(),
                rowDtos.size(),
                validCount,
                duplicateCount,
                errorCount,
                canCommit,
                headerErrors,
                rowDtos,
                expiresAt);
    }

    @Transactional
    public MarksImportCommitResultDto commit(UUID previewId) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();

        CachedMarksPreview cached = previewCache.get(previewId);
        if (cached == null || cached.expiresAt().isBefore(Instant.now())) {
            previewCache.remove(previewId);
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Marks import preview expired or not found; preview again.");
        }
        if (!cached.actorUserId().equals(mentor.getId())
                || !cached.classSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        Exam exam = academicsService.findExam(cached.examId());
        if (!AcademicsService.isEditable(exam)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Exam is no longer editable (" + exam.getVerificationStatus() + ")");
        }

        Set<UUID> enrolledIds = academicsService.activeRoster(cached.classSectionId()).stream()
                .map(StudentEnrollment::getStudentId)
                .collect(Collectors.toSet());

        academicsService.applyMarkUpdates(
                exam,
                enrolledIds,
                cached.entries(),
                mentor,
                "Excel marks import (" + cached.entries().size() + " rows)");

        previewCache.remove(previewId);
        return new MarksImportCommitResultDto(exam.getId(), exam.getName(), cached.entries().size());
    }

    private static byte[] readAndVerifyUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an .xlsx file to upload");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Excel file exceeds the 5 MB limit");
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload an .xlsx Excel workbook");
        }
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid .xlsx workbook format");
            }
            return bytes;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded file");
        }
    }

    private static Map<String, Integer> parseHeaders(
            Row headerRow, DataFormatter formatter, List<String> headerErrors) {
        Map<String, Integer> columns = new LinkedHashMap<>();
        for (int c = 0; c < headerRow.getLastCellNum(); c++) {
            String raw = readCellString(headerRow.getCell(c), formatter, null);
            String normalized = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
            if (normalized.isEmpty()) {
                continue;
            }
            if (!KNOWN_HEADERS.contains(normalized)) {
                headerErrors.add("Unknown column header '" + raw + "'. Expected: " + String.join(", ", TEMPLATE_HEADERS));
            } else if (columns.containsKey(normalized)) {
                headerErrors.add("Duplicate column header '" + normalized + "'.");
            } else {
                columns.put(normalized, c);
            }
        }
        for (String required : REQUIRED_HEADERS) {
            if (!columns.containsKey(required)) {
                headerErrors.add("Missing required column header '" + required + "'.");
            }
        }
        return columns;
    }

    private static ParsedMarkRow extractRow(
            int rowNumber, Row row, Map<String, Integer> columns, DataFormatter formatter) {
        List<String> cellErrors = new ArrayList<>();
        String roll = getCol(row, columns.get("roll_number"), formatter, cellErrors);
        String admission = getCol(row, columns.get("admission_number"), formatter, cellErrors);
        String marks = getCol(row, columns.get("marks_obtained"), formatter, cellErrors);
        String absent = getCol(row, columns.get("absent"), formatter, cellErrors);
        String remarks = getCol(row, columns.get("remarks"), formatter, cellErrors);
        return new ParsedMarkRow(rowNumber, roll, admission, marks, absent, remarks, cellErrors);
    }

    private static String getCol(
            Row row, Integer colIdx, DataFormatter formatter, List<String> cellErrors) {
        if (colIdx == null) {
            return "";
        }
        return readCellString(row.getCell(colIdx), formatter, cellErrors);
    }

    private static String readCellString(Cell cell, DataFormatter formatter, List<String> cellErrors) {
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.FORMULA) {
            if (cellErrors != null) {
                cellErrors.add("Formula cells are not allowed; paste plain values only.");
            }
            return "";
        }
        return formatter.formatCellValue(cell).trim();
    }

    private static boolean isRowBlank(
            Row row, Iterable<Integer> colIndices, DataFormatter formatter) {
        if (row == null) {
            return true;
        }
        for (Integer idx : colIndices) {
            Cell cell = row.getCell(idx);
            if (cell != null && cell.getCellType() != CellType.BLANK
                    && !formatter.formatCellValue(cell).trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void purgeExpiredPreviews() {
        Instant now = Instant.now();
        previewCache.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
    }

    private record ParsedMarkRow(
            int rowNumber,
            String rollNumber,
            String admissionNumber,
            String marksRaw,
            String absentRaw,
            String remarks,
            List<String> cellErrors) {
    }

    private record CachedMarksPreview(
            UUID previewId,
            UUID actorUserId,
            UUID examId,
            UUID classSectionId,
            List<MarkEntryInput> entries,
            Instant expiresAt) {
    }
}
