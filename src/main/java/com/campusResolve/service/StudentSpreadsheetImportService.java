package com.campusResolve.service;

import com.campusResolve.dto.*;
import com.campusResolve.entity.Location;
import com.campusResolve.enums.LocationType;
import com.campusResolve.enums.StudentCategory;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.StudentImportBatchRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.entity.StudentImportBatch;
import com.campusResolve.common.AppException;
import org.apache.poi.ss.usermodel.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class StudentSpreadsheetImportService {

    private final LocationRepository locationRepository;
    private final UserRepository userRepository;
    private final StudentImportBatchRepository batchRepository;
    private final StudentImportRowService rowService;
    private final String initialPassword;

    public StudentSpreadsheetImportService(LocationRepository locationRepository,
                                           UserRepository userRepository,
                                           StudentImportBatchRepository batchRepository,
                                           StudentImportRowService rowService,
                                           @Value("${app.student-initial-password:}") String initialPassword) {
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
        this.batchRepository = batchRepository;
        this.rowService = rowService;
        this.initialPassword = initialPassword;
    }

    public StudentImportValidationResponse validate(MultipartFile file) throws IOException {
        return validate(parse(file));
    }

    public StudentImportConfirmResponse confirm(MultipartFile file) throws IOException {
        if (initialPassword == null || initialPassword.length() < 12 || initialPassword.length() > 72) {
            throw new IllegalStateException(
                    "STUDENT_INITIAL_PASSWORD must be configured with 12 to 72 characters");
        }
        ParsedSpreadsheet spreadsheet = parse(file);
        List<ParsedStudent> records = spreadsheet.records();
        StudentImportValidationResponse validation = validate(spreadsheet);
        List<StudentImportRowError> errors = new ArrayList<>(validation.rowErrors());
        int imported = 0;
        for (ParsedStudent record : records) {
            if (validation.missingColumns().size() > 0
                    || errors.stream().anyMatch(error -> error.rowNumber() == record.rowNumber)) {
                continue;
            }
            try {
                rowService.createStudent(record.name, record.rollNumber, record.email,
                        record.mobileNumber, record.branch, record.yearOfStudy, record.category, record.campus);
                imported++;
            } catch (AppException ex) {
                errors.add(new StudentImportRowError(record.rowNumber,
                        record.rollNumber, record.email, List.of(ex.getMessage())));
            } catch (DataIntegrityViolationException ex) {
                errors.add(new StudentImportRowError(record.rowNumber,
                        record.rollNumber, record.email,
                        List.of("A student with this email or roll number already exists")));
            }
        }
        String batchId = "IMPORT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String errorCsv = createErrorCsv(errors);
        int failed = records.size() - imported;
        batchRepository.save(new StudentImportBatch(batchId, records.size(), imported, failed, errorCsv));
        int duplicates = (int) errors.stream()
                .filter(error -> error.errors().stream().anyMatch(message ->
                        message.toLowerCase(Locale.ROOT).contains("duplicate")
                                || message.toLowerCase(Locale.ROOT).contains("already exists")))
                .map(StudentImportRowError::rowNumber)
                .distinct()
                .count();
        StudentImportConfirmResponse response = new StudentImportConfirmResponse(
                batchId, records.size(), imported, failed, duplicates, errors);
        return response;
    }

    public String failedRowsCsv(String batchId) {
        return batchRepository.findById(batchId)
                .orElseThrow(() -> AppException.notFound("IMPORT_BATCH_NOT_FOUND",
                        "Student import batch was not found"))
                .getErrorCsv();
    }

    private StudentImportValidationResponse validate(ParsedSpreadsheet spreadsheet) {
        List<ParsedStudent> records = spreadsheet.records();
        List<StudentImportRowError> errors = new ArrayList<>();
        List<String> missingColumns = missingColumns(spreadsheet.columns());
        if (!missingColumns.isEmpty()) {
            errors.add(new StudentImportRowError(1, null, null,
                    List.of("Missing required columns: " + String.join(", ", missingColumns))));
        }
        int valid = 0;
        Set<String> rolls = new HashSet<>();
        Set<String> emails = new HashSet<>();
        for (ParsedStudent record : records) {
            List<String> rowErrors = validateRecord(record);
            String normalizedRoll = record.rollNumber == null ? null : record.rollNumber.toLowerCase(Locale.ROOT);
            String normalizedEmail = record.email == null ? null : record.email.toLowerCase(Locale.ROOT);
            if (normalizedRoll != null && !normalizedRoll.isBlank()
                    && !rolls.add(normalizedRoll)) rowErrors.add("Duplicate roll number in spreadsheet");
            else if (normalizedRoll != null && !normalizedRoll.isBlank()
                    && userRepository.existsByCollegeId(record.rollNumber)) {
                rowErrors.add("Duplicate roll number");
            }
            if (normalizedEmail != null && !normalizedEmail.isBlank()
                    && !emails.add(normalizedEmail)) rowErrors.add("Duplicate email address in spreadsheet");
            else if (normalizedEmail != null && !normalizedEmail.isBlank()
                    && userRepository.existsByEmail(normalizedEmail)) {
                rowErrors.add("Duplicate email address");
            }
            if (!missingColumns.isEmpty()) rowErrors.add("Required columns are missing");
            if (rowErrors.isEmpty()) valid++;
            else errors.add(new StudentImportRowError(record.rowNumber,
                    record.rollNumber, record.email, rowErrors));
        }
        return new StudentImportValidationResponse(records.size(), valid, records.size() - valid,
                errors, missingColumns);
    }

    private String createErrorCsv(List<StudentImportRowError> errors) {
        StringBuilder csv = new StringBuilder("rowNumber,rollNumber,email,errors\r\n");
        for (StudentImportRowError error : errors) {
            csv.append(error.rowNumber()).append(',')
                    .append(csvCell(error.rollNumber())).append(',')
                    .append(csvCell(error.email())).append(',')
                    .append(csvCell(String.join(" | ", error.errors()))).append("\r\n");
        }
        return csv.toString();
    }

    private String csvCell(String value) {
        if (value == null) return "";
        if (value.matches("^[\\s]*[=+\\-@].*")) value = "'" + value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private List<String> validateRecord(ParsedStudent record) {
        List<String> errors = new ArrayList<>();
        if (record.name == null || record.name.isBlank()) errors.add("Student Name is required");
        if (record.rollNumber == null || record.rollNumber.isBlank()) errors.add("Roll Number is required");
        if (record.email == null || record.email.isBlank()) errors.add("Email is required");
        else if (!record.email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) errors.add("Invalid email address");
        if (record.branch == null || record.branch.isBlank()) errors.add("Degree & Branch is required");
        if (record.yearOfStudy == null || record.yearOfStudy.isBlank()) errors.add("Academic Year is required");
        if (record.category == null) errors.add("Invalid or missing Student Category");
        if (record.campus == null || record.campus.isBlank()) errors.add("Campus is required");
        else if (findCampus(record.campus) == null) errors.add("Invalid campus");
        return errors;
    }

    private Location findCampus(String campusName) {
        if (campusName == null || campusName.isBlank()) {
            return null;
        }
        String normalizedName = campusName.trim();
        for (Location location : locationRepository.findAll()) {
            if (location != null && location.isActive()
                    && location.getType() == LocationType.CAMPUS
                    && location.getName().equalsIgnoreCase(normalizedName)) {
                return location;
            }
        }
        return null;
    }

    private ParsedSpreadsheet parse(MultipartFile file) throws IOException {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (name.endsWith(".csv")) {
            return parseCsv(file);
        }
        if (name.endsWith(".xlsx")) {
            return parseXlsx(file);
        }
        throw AppException.badRequest("INVALID_IMPORT_FILE",
                "Only .xlsx and .csv student import files are allowed");
    }

    private ParsedSpreadsheet parseCsv(MultipartFile file) throws IOException {
        List<ParsedStudent> records = new ArrayList<>();
        String csv = new String(file.getBytes(), StandardCharsets.UTF_8);
        if (!csv.isEmpty() && csv.charAt(0) == '\uFEFF') csv = csv.substring(1);
        List<List<String>> rows = parseCsvRecords(csv);
        if (rows.isEmpty()) return new ParsedSpreadsheet(records, Map.of());
        Map<String, Integer> columns = headerColumns(rows.get(0));
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            boolean blank = true;
            for (String value : row) {
                if (value != null && !value.isBlank()) {
                    blank = false;
                    break;
                }
            }
            if (blank) continue;
            records.add(parsedRow(row, columns, i + 1));
        }
        return new ParsedSpreadsheet(records, columns);
    }

    private ParsedSpreadsheet parseXlsx(MultipartFile file) throws IOException {
        List<ParsedStudent> records = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) return new ParsedSpreadsheet(records, Map.of());
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            if (header == null) return new ParsedSpreadsheet(records, Map.of());
            Map<String, Integer> columns = new LinkedHashMap<>();
            DataFormatter formatter = new DataFormatter();
            for (Cell cell : header) {
                columns.put(canonicalHeader(formatter.formatCellValue(cell)), cell.getColumnIndex());
            }
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                records.add(parsedRow(row, columns, i + 1));
            }
            return new ParsedSpreadsheet(records, columns);
        }
    }

    private Map<String, Integer> headerColumns(List<String> headers) {
        Map<String, Integer> columns = new LinkedHashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            columns.put(canonicalHeader(headers.get(i)), i);
        }
        return columns;
    }

    private String canonicalHeader(String value) {
        String header = normalizeHeader(value);
        return switch (header) {
            case "enrollment number", "enrolment number" -> "roll number";
            case "degree & branch", "degree and branch" -> "branch";
            case "phone number", "phone" -> "mobile number";
            case "last name", "surname" -> "last name";
            case "name" -> "student name";
            default -> header;
        };
    }

    private String normalizeHeader(String header) {
        String normalized = header == null ? "" : header.trim().toLowerCase(Locale.ROOT)
                .replace("_", " ").replace("-", " ")
                .replaceAll("\\s+", " ");
        return normalized.equals("year of study") ? "academic year" : normalized;
    }

    private ParsedStudent parsedRow(List<String> values, Map<String, Integer> columns, int rowNumber) {
        return new ParsedStudent(rowNumber,
                studentName(values, columns),
                value(values, columns, "roll number"),
                value(values, columns, "email"),
                value(values, columns, "mobile number"),
                value(values, columns, "branch"),
                value(values, columns, "academic year"),
                value(values, columns, "campus"),
                category(value(values, columns, "student category")));
    }

    private ParsedStudent parsedRow(Row row, Map<String, Integer> columns, int rowNumber) {
        return new ParsedStudent(rowNumber,
                studentName(row, columns),
                xlsxValue(row, columns, "roll number"),
                xlsxValue(row, columns, "email"),
                xlsxValue(row, columns, "mobile number"),
                xlsxValue(row, columns, "branch"),
                xlsxValue(row, columns, "academic year"),
                xlsxValue(row, columns, "campus"),
                category(xlsxValue(row, columns, "student category")));
    }

    private String value(List<String> values, Map<String, Integer> columns, String header) {
        Integer index = columns.get(header);
        return index == null || index >= values.size() ? null : trim(values.get(index));
    }

    private String studentName(List<String> values, Map<String, Integer> columns) {
        String combined = value(values, columns, "student name");
        if (combined != null && !combined.isBlank()) return combined;
        return joinName(value(values, columns, "first name"),
                value(values, columns, "middle name"), value(values, columns, "last name"));
    }

    private String studentName(Row row, Map<String, Integer> columns) {
        String combined = xlsxValue(row, columns, "student name");
        if (combined != null && !combined.isBlank()) return combined;
        return joinName(xlsxValue(row, columns, "first name"),
                xlsxValue(row, columns, "middle name"), xlsxValue(row, columns, "last name"));
    }

    private String joinName(String first, String middle, String last) {
        return java.util.stream.Stream.of(first, middle, last)
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private String xlsxValue(Row row, Map<String, Integer> columns, String header) {
        Integer index = columns.get(header);
        if (index == null) return null;
        Cell cell = row.getCell(index);
        if (cell == null) return null;
        if (cell.getCellType() == CellType.STRING) return trim(cell.getStringCellValue());
        if (cell.getCellType() == CellType.NUMERIC) return trim(new DataFormatter().formatCellValue(cell));
        if (cell.getCellType() == CellType.BOOLEAN) return String.valueOf(cell.getBooleanCellValue());
        return null;
    }

    private StudentCategory category(String value) {
        if (value == null) return null;
        try {
            return StudentCategory.valueOf(value.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private List<String> missingColumns(Map<String, Integer> columns) {
        List<String> missing = new ArrayList<>();
        if (!columns.containsKey("student name")
                && !(columns.containsKey("first name") && columns.containsKey("last name"))) {
            missing.add("student name (or first name and last name)");
        }
        for (String column : List.of("roll number", "email", "branch", "academic year",
                "student category", "campus")) {
            if (!columns.containsKey(column)) missing.add(column);
        }
        return missing;
    }

    private List<List<String>> parseCsvRecords(String csv) {
        List<List<String>> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < csv.length(); i++) {
            char current = csv.charAt(i);
            if (quoted) {
                if (current == '"' && i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    field.append(current);
                }
            } else if (current == '"' && field.length() == 0) {
                quoted = true;
            } else if (current == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (current == '\r' || current == '\n') {
                row.add(field.toString());
                field.setLength(0);
                records.add(row);
                row = new ArrayList<>();
                if (current == '\r' && i + 1 < csv.length() && csv.charAt(i + 1) == '\n') i++;
            } else {
                field.append(current);
            }
        }
        if (quoted) {
            throw AppException.badRequest("INVALID_CSV", "The CSV file contains an unterminated quoted field");
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            records.add(row);
        }
        return records;
    }

    private record ParsedSpreadsheet(List<ParsedStudent> records, Map<String, Integer> columns) {}

    private record ParsedStudent(int rowNumber, String name, String rollNumber, String email,
                                 String mobileNumber, String branch, String yearOfStudy,
                                 String campus, StudentCategory category) {}
}
