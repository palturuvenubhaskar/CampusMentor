package com.ccmms.students;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.AppUserRepository;
import com.ccmms.identity.CcmmsUserDetailsService;
import com.ccmms.students.StudentDtos.ImportedStudentCredentialDto;
import com.ccmms.students.StudentDtos.StudentImportCommitResultDto;
import com.ccmms.students.StudentDtos.StudentImportPreviewDto;
import com.ccmms.students.StudentDtos.StudentImportRowDto;
import com.ccmms.students.StudentDtos.StudentImportRowStatus;
import com.ccmms.students.StudentService.CreateStudentCommand;
import com.ccmms.students.StudentService.CreateStudentOutcome;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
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
public class StudentImportService {

    static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_DATA_ROWS = 1000;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);
    private static final int MAX_CACHED_PREVIEWS = 50;

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,60}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static final List<String> TEMPLATE_HEADERS = List.of(
            "admission_number",
            "roll_number",
            "full_name",
            "username",
            "date_of_birth",
            "gender",
            "phone",
            "email",
            "address",
            "guardian_name",
            "guardian_relationship",
            "guardian_phone",
            "guardian_email");

    private static final List<String> REQUIRED_HEADERS = List.of(
            "admission_number",
            "roll_number",
            "full_name",
            "username");

    private static final Set<String> KNOWN_HEADERS = Set.copyOf(TEMPLATE_HEADERS);

    private final AccessScopeService accessScopeService;
    private final ClassSectionRepository classSectionRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final AppUserRepository userRepository;
    private final StudentService studentService;
    private final AuditService auditService;

    private final Map<UUID, PendingPreview> previews = new ConcurrentHashMap<>();

    public StudentImportService(
            AccessScopeService accessScopeService,
            ClassSectionRepository classSectionRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            AppUserRepository userRepository,
            StudentService studentService,
            AuditService auditService) {
        this.accessScopeService = accessScopeService;
        this.classSectionRepository = classSectionRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.studentService = studentService;
        this.auditService = auditService;
    }

    public byte[] generateTemplate() {
        accessScopeService.requireAdmin();
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet studentsSheet = workbook.createSheet("Students");
            studentsSheet.createFreezePane(0, 1);

            CellStyle headerStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            headerStyle.setFont(boldFont);

            Row headerRow = studentsSheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(TEMPLATE_HEADERS.get(i));
                cell.setCellStyle(headerStyle);
                studentsSheet.setColumnWidth(i, 22 * 256);
            }

            Sheet instructions = workbook.createSheet("Instructions");
            String[][] docs = {
                    {"Column", "Required", "Format / Notes"},
                    {"admission_number", "Yes", "Unique institution admission ID (max 40 characters)"},
                    {"roll_number", "Yes", "Unique within the selected target class (store as text to keep leading zeros)"},
                    {"full_name", "Yes", "Student full name (max 150 characters)"},
                    {"username", "Yes", "Unique login username, 3-60 characters (letters, digits, dot, underscore, hyphen)"},
                    {"date_of_birth", "No", "YYYY-MM-DD (for example, 2008-04-15), must not be in the future"},
                    {"gender", "No", "Up to 30 characters"},
                    {"phone", "No", "Up to 30 characters"},
                    {"email", "No", "Valid email address (max 200 characters)"},
                    {"address", "No", "Home address (max 500 characters)"},
                    {"guardian_name", "No", "Required if guardian phone or guardian email is provided"},
                    {"guardian_relationship", "No", "For example, Father, Mother, Guardian (defaults to Guardian if omitted)"},
                    {"guardian_phone", "No", "Up to 30 characters"},
                    {"guardian_email", "No", "Valid email address (max 200 characters)"},
            };
            for (int r = 0; r < docs.length; r++) {
                Row row = instructions.createRow(r);
                for (int c = 0; c < docs[r].length; c++) {
                    Cell cell = row.createCell(c);
                    cell.setCellValue(docs[r][c]);
                    if (r == 0) {
                        cell.setCellStyle(headerStyle);
                    }
                }
            }
            instructions.setColumnWidth(0, 24 * 256);
            instructions.setColumnWidth(1, 12 * 256);
            instructions.setColumnWidth(2, 68 * 256);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate student import template", ex);
        }
    }

    @Transactional(readOnly = true)
    public StudentImportPreviewDto preview(UUID classSectionId, MultipartFile file) {
        AppUser actor = accessScopeService.requireAdmin();
        ClassSection classSection = classSectionRepository.findById(classSectionId)
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active target class"));

        byte[] bytes = readAndVerifyUpload(file);
        DataFormatter formatter = new DataFormatter(Locale.ROOT);

        List<String> headerErrors = new ArrayList<>();
        List<ParsedStudentRow> parsedRows = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if (workbook.getNumberOfSheets() == 0) {
                headerErrors.add("Workbook contains no sheets.");
            } else {
                Sheet sheet = workbook.getSheet("Students");
                if (sheet == null) {
                    sheet = workbook.getSheetAt(0);
                }
                Row headerRow = sheet.getRow(sheet.getFirstRowNum());
                if (headerRow == null) {
                    headerErrors.add("Header row is missing.");
                } else {
                    Map<String, Integer> columns = parseHeaders(headerRow, formatter, headerErrors);
                    if (headerErrors.isEmpty()) {
                        int firstDataRow = headerRow.getRowNum() + 1;
                        int lastRow = sheet.getLastRowNum();
                        for (int rowIndex = firstDataRow; rowIndex <= lastRow; rowIndex++) {
                            Row row = sheet.getRow(rowIndex);
                            if (isRowBlank(row, columns.values(), formatter)) {
                                continue;
                            }
                            if (parsedRows.size() >= MAX_DATA_ROWS) {
                                headerErrors.add("Import exceeds the maximum of " + MAX_DATA_ROWS + " rows per file.");
                                break;
                            }
                            parsedRows.add(extractRow(rowIndex + 1, row, columns, formatter));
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
            headerErrors.add("No student rows were found below the header row.");
        }

        List<StudentImportRowDto> validatedDtos = new ArrayList<>();
        List<ValidatedRow> validatedRows = new ArrayList<>();
        int validCount = 0;
        int duplicateCount = 0;
        int errorCount = 0;

        if (headerErrors.isEmpty()) {
            Map<String, Integer> seenAdmissions = new HashMap<>();
            Map<String, Integer> seenRolls = new HashMap<>();
            Map<String, Integer> seenUsernames = new HashMap<>();

            for (ParsedStudentRow parsed : parsedRows) {
                List<String> rowErrors = new ArrayList<>(parsed.cellErrors());
                boolean isDuplicate = false;

                String admission = normalizeUpper(parsed.admissionNumber());
                String roll = normalizeUpper(parsed.rollNumber());
                String username = CcmmsUserDetailsService.normalize(parsed.username());
                String fullName = blankToNull(parsed.fullName());
                String email = blankToNull(parsed.email());
                String phone = blankToNull(parsed.phone());
                String gender = blankToNull(parsed.gender());
                String address = blankToNull(parsed.address());
                String guardianName = blankToNull(parsed.guardianName());
                String guardianRel = blankToNull(parsed.guardianRelationship());
                String guardianPhone = blankToNull(parsed.guardianPhone());
                String guardianEmail = blankToNull(parsed.guardianEmail());

                if (admission == null) {
                    rowErrors.add("admission_number is required.");
                } else {
                    if (admission.length() > 40) {
                        rowErrors.add("admission_number exceeds 40 characters.");
                    }
                    Integer firstRow = seenAdmissions.putIfAbsent(admission, parsed.rowNumber());
                    if (firstRow != null) {
                        isDuplicate = true;
                        rowErrors.add("Duplicate admission_number in spreadsheet (first seen in row " + firstRow + ").");
                    } else if (studentRepository.existsByAdmissionNumberIgnoreCase(admission)) {
                        isDuplicate = true;
                        rowErrors.add("Admission number already exists in the system.");
                    }
                }

                if (roll == null) {
                    rowErrors.add("roll_number is required.");
                } else {
                    if (roll.length() > 40) {
                        rowErrors.add("roll_number exceeds 40 characters.");
                    }
                    Integer firstRow = seenRolls.putIfAbsent(roll, parsed.rowNumber());
                    if (firstRow != null) {
                        isDuplicate = true;
                        rowErrors.add("Duplicate roll_number in spreadsheet (first seen in row " + firstRow + ").");
                    } else if (enrollmentRepository.existsByClassSectionIdAndRollNumberIgnoreCaseAndEndedAtIsNull(
                            classSection.getId(), roll)) {
                        isDuplicate = true;
                        rowErrors.add("Roll number is already assigned in the target class.");
                    }
                }

                if (fullName == null) {
                    rowErrors.add("full_name is required.");
                } else if (fullName.length() > 150) {
                    rowErrors.add("full_name exceeds 150 characters.");
                }

                if (username.isEmpty()) {
                    rowErrors.add("username is required.");
                } else {
                    if (!USERNAME_PATTERN.matcher(username).matches()) {
                        rowErrors.add("username must be 3-60 characters (letters, digits, dot, underscore, hyphen).");
                    }
                    Integer firstRow = seenUsernames.putIfAbsent(username, parsed.rowNumber());
                    if (firstRow != null) {
                        isDuplicate = true;
                        rowErrors.add("Duplicate username in spreadsheet (first seen in row " + firstRow + ").");
                    } else if (userRepository.existsByUsernameIgnoreCase(username)) {
                        isDuplicate = true;
                        rowErrors.add("Username is already in use.");
                    }
                }

                LocalDate dob = parsed.parsedDateOfBirth();
                if (dob != null) {
                    if (dob.isAfter(LocalDate.now())) {
                        rowErrors.add("date_of_birth cannot be in the future.");
                    } else if (dob.getYear() < 1900) {
                        rowErrors.add("date_of_birth must be in or after 1900.");
                    }
                }
                if (gender != null && gender.length() > 30) {
                    rowErrors.add("gender exceeds 30 characters.");
                }
                if (phone != null && phone.length() > 30) {
                    rowErrors.add("phone exceeds 30 characters.");
                }
                if (email != null) {
                    if (email.length() > 200 || !EMAIL_PATTERN.matcher(email).matches()) {
                        rowErrors.add("email is not a valid email address.");
                    }
                }
                if (address != null && address.length() > 500) {
                    rowErrors.add("address exceeds 500 characters.");
                }
                if (guardianName != null && guardianName.length() > 150) {
                    rowErrors.add("guardian_name exceeds 150 characters.");
                }
                if (guardianRel != null && guardianRel.length() > 50) {
                    rowErrors.add("guardian_relationship exceeds 50 characters.");
                }
                if (guardianPhone != null && guardianPhone.length() > 30) {
                    rowErrors.add("guardian_phone exceeds 30 characters.");
                }
                if (guardianEmail != null && (guardianEmail.length() > 200 || !EMAIL_PATTERN.matcher(guardianEmail).matches())) {
                    rowErrors.add("guardian_email is not a valid email address.");
                }
                if (guardianName == null && (guardianPhone != null || guardianEmail != null)) {
                    rowErrors.add("guardian_name is required when guardian contact fields are provided.");
                }

                StudentImportRowStatus status;
                if (isDuplicate) {
                    status = StudentImportRowStatus.DUPLICATE;
                    duplicateCount++;
                } else if (!rowErrors.isEmpty()) {
                    status = StudentImportRowStatus.ERROR;
                    errorCount++;
                } else {
                    status = StudentImportRowStatus.VALID;
                    validCount++;
                }

                validatedDtos.add(new StudentImportRowDto(
                        parsed.rowNumber(),
                        admission == null ? "" : admission,
                        roll == null ? "" : roll,
                        fullName == null ? "" : fullName,
                        username,
                        email,
                        phone,
                        parsed.rawDateOfBirth(),
                        gender,
                        guardianName,
                        status,
                        rowErrors));

                if (status == StudentImportRowStatus.VALID) {
                    validatedRows.add(new ValidatedRow(new CreateStudentCommand(
                            username,
                            admission,
                            fullName,
                            classSection.getId(),
                            roll,
                            dob,
                            gender,
                            phone,
                            email,
                            address,
                            true,
                            guardianName,
                            guardianRel,
                            guardianPhone,
                            guardianEmail)));
                }
            }
        }

        boolean canCommit = headerErrors.isEmpty()
                && !validatedRows.isEmpty()
                && duplicateCount == 0
                && errorCount == 0;

        pruneExpiredPreviews();
        UUID previewId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plus(PREVIEW_TTL);
        if (previews.size() >= MAX_CACHED_PREVIEWS) {
            previews.clear();
        }
        previews.put(previewId, new PendingPreview(
                previewId, actor.getId(), classSection.getId(), classSection.getName(),
                validatedRows, canCommit, expiresAt));

        return new StudentImportPreviewDto(
                previewId,
                classSection.getId(),
                classSection.getName(),
                validatedDtos.size(),
                validCount,
                duplicateCount,
                errorCount,
                canCommit,
                headerErrors,
                validatedDtos,
                expiresAt);
    }

    @Transactional
    public StudentImportCommitResultDto commit(UUID previewId) {
        AppUser actor = accessScopeService.requireAdmin();
        PendingPreview pending = previews.get(previewId);
        if (pending == null || !pending.actorUserId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Import preview not found or expired");
        }
        if (pending.expiresAt().isBefore(Instant.now())) {
            previews.remove(previewId);
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Import preview expired. Upload the file again to preview.");
        }
        if (!pending.canCommit()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This preview contains errors or duplicates and cannot be committed. Fix the spreadsheet and upload again.");
        }
        previews.remove(previewId);

        ClassSection classSection = classSectionRepository.findById(pending.classSectionId())
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Target class is no longer active"));

        List<ImportedStudentCredentialDto> created = new ArrayList<>();
        List<String> admissionNumbers = new ArrayList<>();
        for (ValidatedRow row : pending.rows()) {
            CreateStudentOutcome outcome = studentService.createStudentInternal(row.command(), actor, false);
            created.add(new ImportedStudentCredentialDto(
                    outcome.student().getId(),
                    outcome.student().getAdmissionNumber(),
                    outcome.enrollment().getRollNumber(),
                    outcome.student().getFullName(),
                    outcome.user().getUsername(),
                    outcome.temporaryPassword()));
            admissionNumbers.add(outcome.student().getAdmissionNumber());
        }

        auditService.record(
                "STUDENT_BULK_IMPORTED",
                "CLASS_SECTION",
                classSection.getId().toString(),
                null,
                AuditStates.map(
                        "classSectionId", classSection.getId(),
                        "createdCount", created.size(),
                        "admissionNumbers", admissionNumbers),
                "Imported " + created.size() + " students from Excel");

        return new StudentImportCommitResultDto(
                classSection.getId(),
                classSection.getName(),
                created.size(),
                0,
                0,
                created);
    }

    private static byte[] readAndVerifyUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a non-empty .xlsx file to upload");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Uploaded file exceeds the 5 MB limit");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .xlsx Excel workbooks are accepted");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded file");
        }
        if (bytes.length < 4
                || bytes[0] != 0x50
                || bytes[1] != 0x4B
                || bytes[2] != 0x03
                || bytes[3] != 0x04) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "File contents do not match a valid .xlsx Excel workbook");
        }
        return bytes;
    }

    private static Map<String, Integer> parseHeaders(
            Row headerRow, DataFormatter formatter, List<String> headerErrors) {
        Map<String, Integer> columns = new LinkedHashMap<>();
        int lastCell = Math.max(headerRow.getLastCellNum(), 0);
        for (int c = 0; c < lastCell; c++) {
            Cell cell = headerRow.getCell(c);
            if (cell == null) {
                continue;
            }
            if (cell.getCellType() == CellType.FORMULA) {
                headerErrors.add("Header column " + (c + 1) + " contains a formula instead of text.");
                continue;
            }
            String raw = formatter.formatCellValue(cell).trim();
            if (raw.isEmpty()) {
                continue;
            }
            String normalized = normalizeHeader(raw);
            if (!KNOWN_HEADERS.contains(normalized)) {
                headerErrors.add("Unrecognized column header '" + raw + "'. Download the template to see expected columns.");
                continue;
            }
            if (columns.containsKey(normalized)) {
                headerErrors.add("Duplicate column header '" + normalized + "'.");
                continue;
            }
            columns.put(normalized, c);
        }
        for (String required : REQUIRED_HEADERS) {
            if (!columns.containsKey(required)) {
                headerErrors.add("Missing required column header '" + required + "'.");
            }
        }
        return columns;
    }

    private static String normalizeHeader(String raw) {
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        if (cleaned.endsWith("*")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        return cleaned.replaceAll("[\\s-]+", "_");
    }

    private static boolean isRowBlank(Row row, Iterable<Integer> cols, DataFormatter formatter) {
        if (row == null) {
            return true;
        }
        for (int col : cols) {
            Cell cell = row.getCell(col);
            if (cell != null) {
                if (cell.getCellType() == CellType.FORMULA) {
                    return false;
                }
                if (!formatter.formatCellValue(cell).trim().isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static ParsedStudentRow extractRow(
            int rowNumber, Row row, Map<String, Integer> columns, DataFormatter formatter) {
        List<String> cellErrors = new ArrayList<>();
        String admissionNumber = readTextCell(row, columns.get("admission_number"), "admission_number", formatter, cellErrors);
        String rollNumber = readTextCell(row, columns.get("roll_number"), "roll_number", formatter, cellErrors);
        String fullName = readTextCell(row, columns.get("full_name"), "full_name", formatter, cellErrors);
        String username = readTextCell(row, columns.get("username"), "username", formatter, cellErrors);
        String gender = readTextCell(row, columns.get("gender"), "gender", formatter, cellErrors);
        String phone = readTextCell(row, columns.get("phone"), "phone", formatter, cellErrors);
        String email = readTextCell(row, columns.get("email"), "email", formatter, cellErrors);
        String address = readTextCell(row, columns.get("address"), "address", formatter, cellErrors);
        String guardianName = readTextCell(row, columns.get("guardian_name"), "guardian_name", formatter, cellErrors);
        String guardianRelationship = readTextCell(
                row, columns.get("guardian_relationship"), "guardian_relationship", formatter, cellErrors);
        String guardianPhone = readTextCell(row, columns.get("guardian_phone"), "guardian_phone", formatter, cellErrors);
        String guardianEmail = readTextCell(row, columns.get("guardian_email"), "guardian_email", formatter, cellErrors);

        DateCellResult dob = readDateCell(row, columns.get("date_of_birth"), formatter, cellErrors);

        return new ParsedStudentRow(
                rowNumber,
                admissionNumber,
                rollNumber,
                fullName,
                username,
                dob.raw(),
                dob.parsed(),
                gender,
                phone,
                email,
                address,
                guardianName,
                guardianRelationship,
                guardianPhone,
                guardianEmail,
                cellErrors);
    }

    private static String readTextCell(
            Row row, Integer colIndex, String columnName, DataFormatter formatter, List<String> errors) {
        if (colIndex == null || row == null) {
            return null;
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.FORMULA) {
            errors.add("Column '" + columnName + "' contains a formula; replace it with a plain value.");
            return null;
        }
        if (cell.getCellType() == CellType.ERROR) {
            errors.add("Column '" + columnName + "' contains an Excel error value.");
            return null;
        }
        String text = formatter.formatCellValue(cell).trim();
        return text.isEmpty() ? null : text;
    }

    private static DateCellResult readDateCell(
            Row row, Integer colIndex, DataFormatter formatter, List<String> errors) {
        if (colIndex == null || row == null) {
            return new DateCellResult(null, null);
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            return new DateCellResult(null, null);
        }
        if (cell.getCellType() == CellType.FORMULA) {
            errors.add("Column 'date_of_birth' contains a formula; replace it with a YYYY-MM-DD value.");
            return new DateCellResult(null, null);
        }
        if (cell.getCellType() == CellType.ERROR) {
            errors.add("Column 'date_of_birth' contains an Excel error value.");
            return new DateCellResult(null, null);
        }
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
            return new DateCellResult(date.toString(), date);
        }
        String raw = formatter.formatCellValue(cell).trim();
        if (raw.isEmpty()) {
            return new DateCellResult(null, null);
        }
        try {
            LocalDate date = LocalDate.parse(raw);
            return new DateCellResult(raw, date);
        } catch (DateTimeParseException ex) {
            errors.add("date_of_birth '" + raw + "' must use YYYY-MM-DD format.");
            return new DateCellResult(raw, null);
        }
    }

    private void pruneExpiredPreviews() {
        Instant now = Instant.now();
        previews.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
    }

    private static String normalizeUpper(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record DateCellResult(String raw, LocalDate parsed) {
    }

    private record ParsedStudentRow(
            int rowNumber,
            String admissionNumber,
            String rollNumber,
            String fullName,
            String username,
            String rawDateOfBirth,
            LocalDate parsedDateOfBirth,
            String gender,
            String phone,
            String email,
            String address,
            String guardianName,
            String guardianRelationship,
            String guardianPhone,
            String guardianEmail,
            List<String> cellErrors) {
    }

    private record ValidatedRow(CreateStudentCommand command) {
    }

    private record PendingPreview(
            UUID previewId,
            UUID actorUserId,
            UUID classSectionId,
            String classSectionName,
            List<ValidatedRow> rows,
            boolean canCommit,
            Instant expiresAt) {
    }
}
