package com.campusResolve.dto;

import java.util.List;

public record StudentImportRowError(int rowNumber, String rollNumber, String email, List<String> errors) {
}
