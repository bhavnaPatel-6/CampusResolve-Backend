package com.campusResolve.service;

import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.StudentImportBatchRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.entity.Location;
import com.campusResolve.enums.LocationType;
import com.campusResolve.enums.StudentCategory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudentSpreadsheetImportServiceTest {

    private StudentSpreadsheetImportService service() {
        return new StudentSpreadsheetImportService(
                mock(LocationRepository.class),
                mock(UserRepository.class),
                mock(StudentImportBatchRepository.class),
                mock(StudentImportRowService.class),
                "InitialStudentPassword@123");
    }

    @Test
    void csvValidationPreservesQuotedCommasInStudentNames() throws Exception {
        String csv = "Student Name,Roll Number,Email,Mobile Number,Branch,Academic Year,"
                + "Student Category,Campus\r\n"
                + "\"Smith, Jane\",R-100,jane@example.test,1234567890,CS,2,HOSTELER,SISTec-E\r\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", csv.getBytes());

        var result = serviceWithCampus().validate(file);

        assertEquals(1, result.validRecords());
        assertEquals(0, result.invalidRecords());
        assertTrue(result.rowErrors().isEmpty());
    }

    @Test
    void validationReportsMissingRequiredHeaders() throws Exception {
        String csv = "Student Name,Email\r\nJane,jane@example.test\r\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", csv.getBytes());

        var result = service().validate(file);

        assertEquals(0, result.validRecords());
        assertTrue(result.missingColumns().contains("roll number"));
        assertTrue(result.rowErrors().stream()
                .anyMatch(error -> error.errors().stream().anyMatch(value -> value.contains("Missing required columns"))));
    }

    @Test
    void mobileNumberIsOptionalAndEnrollmentAndDegreeBranchHeadersAreAccepted() throws Exception {
        String csv = "Student Name,Enrollment Number,Email,Degree & Branch,Academic Year,"
                + "Student Category,Campus\r\n"
                + "Jane Doe,000123,jane@example.test,B.Tech - Computer Science,2028,DAY_SCHOLAR,SISTec-E\r\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", csv.getBytes());

        var result = serviceWithCampus().validate(file);

        assertEquals(1, result.validRecords());
        assertEquals(0, result.invalidRecords());
        assertTrue(result.missingColumns().isEmpty());
    }

    @Test
    void firstMiddleLastNameColumnsAreCombinedWhenDisplayNameIsAbsent() throws Exception {
        String csv = "First Name,Middle Name,Last Name,Enrollment Number,Email,Degree and Branch,"
                + "Academic Year,Student Category,Campus\r\n"
                + "Jane,Marie,Doe,000123,jane@example.test,B.Tech - Computer Science,"
                + "2028,DAY_SCHOLAR,SISTec-E\r\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", csv.getBytes());

        var result = serviceWithCampus().validate(file);

        assertEquals(1, result.validRecords());
        assertTrue(result.rowErrors().isEmpty());
    }

    @Test
    void confirmationImportsValidRowsAndReportsDuplicateRows() throws Exception {
        String csv = "Student Name,Enrollment Number,Email,Degree & Branch,Academic Year,"
                + "Student Category,Campus\r\n"
                + "Jane Doe,000123,jane@example.test,B.Tech - Computer Science,2028,DAY_SCHOLAR,SISTec-E\r\n"
                + "Janet Doe,000124,jane@example.test,B.Tech - Computer Science,2028,DAY_SCHOLAR,SISTec-E\r\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", csv.getBytes());
        LocationRepository locations = mock(LocationRepository.class);
        when(locations.findAll()).thenReturn(java.util.List.of(
                new Location("SISTec-E", LocationType.CAMPUS, null)));
        UserRepository users = mock(UserRepository.class);
        StudentImportRowService rowService = mock(StudentImportRowService.class);
        StudentSpreadsheetImportService importService = new StudentSpreadsheetImportService(
                locations, users, mock(StudentImportBatchRepository.class), rowService,
                "InitialStudentPassword@123");

        var result = importService.confirm(file);

        assertEquals(2, result.totalProcessed());
        assertEquals(1, result.importedCount());
        assertEquals(1, result.failedCount());
        assertEquals(1, result.duplicateCount());
        verify(rowService).createStudent("Jane Doe", "000123", "jane@example.test",
                null, "B.Tech - Computer Science", "2028", StudentCategory.DAY_SCHOLAR, "SISTec-E");
    }

    private StudentSpreadsheetImportService serviceWithCampus() {
        LocationRepository locations = mock(LocationRepository.class);
        when(locations.findAll()).thenReturn(java.util.List.of(
                new Location("SISTec-E", LocationType.CAMPUS, null)));
        return new StudentSpreadsheetImportService(locations,
                mock(UserRepository.class),
                mock(StudentImportBatchRepository.class),
                mock(StudentImportRowService.class),
                "InitialStudentPassword@123");
    }
}
