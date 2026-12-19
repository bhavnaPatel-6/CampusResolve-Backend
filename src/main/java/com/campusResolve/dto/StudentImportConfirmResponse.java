package com.campusResolve.dto;

import java.util.List;

public record StudentImportConfirmResponse(
        String batchId,
        int totalProcessed,
        int importedCount,
        int failedCount,
        int duplicateCount,
        List<StudentImportRowError> rowErrors) {
}
