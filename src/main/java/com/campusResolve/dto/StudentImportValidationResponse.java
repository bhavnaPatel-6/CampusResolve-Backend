package com.campusResolve.dto;

import java.util.List;

public record StudentImportValidationResponse(
        int totalRecords,
        int validRecords,
        int invalidRecords,
        List<StudentImportRowError> rowErrors,
        List<String> missingColumns) {
}
