package com.campusResolve.service;

import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.StudentImportBatchRepository;
import com.campusResolve.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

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
                + "\"Smith, Jane\",R-100,jane@example.test,1234567890,CS,2,HOSTELER,\r\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.csv", "text/csv", csv.getBytes());

        var result = service().validate(file);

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
}
