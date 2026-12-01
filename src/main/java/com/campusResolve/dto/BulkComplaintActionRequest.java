package com.campusResolve.dto;

import com.campusResolve.enums.Priority;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BulkComplaintActionRequest(
        @NotEmpty @Size(max = 100) List<Long> complaintIds,
        Action action,
        Long assigneeId,
        Priority priority,
        String note) {
    public enum Action { ASSIGN, CHANGE_PRIORITY }
}
