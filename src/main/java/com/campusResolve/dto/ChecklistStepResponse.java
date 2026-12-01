package com.campusResolve.dto;

import com.campusResolve.entity.CategoryChecklistItem;
import com.campusResolve.entity.ComplaintChecklistStep;
import java.time.Instant;

public record ChecklistStepResponse(Long id, String label, int order, boolean completed,
                                    Instant completedAt, String completedBy) {
    public static ChecklistStepResponse from(ComplaintChecklistStep step) {
        return new ChecklistStepResponse(step.getId(), step.getLabel(), step.getDisplayOrder(),
                step.isCompleted(), step.getCompletedAt(),
                step.getCompletedBy() == null ? null : step.getCompletedBy().getName());
    }

    public static ChecklistStepResponse from(CategoryChecklistItem item) {
        return new ChecklistStepResponse(item.getId(), item.getLabel(), item.getDisplayOrder(),
                false, null, null);
    }
}
