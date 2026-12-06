package com.campusResolve.dto;

import com.campusResolve.enums.Priority;
import com.campusResolve.enums.ComplaintRoutingType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateComplaintRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 5000) String description,
        @NotNull Long categoryId,
        Long locationId,
        @Size(max = 30) String busNumber,
        @Size(max = 100) String route,
        @Size(max = 100) String stop,
        Priority priority,
        boolean shared,
        ComplaintRoutingType routingType) {

    public CreateComplaintRequest(String title, String description, Long categoryId, Long locationId,
                                  String busNumber, String route, String stop, Priority priority) {
        this(title, description, categoryId, locationId, busNumber, route, stop, priority, false, null);
    }

    public CreateComplaintRequest(String title, String description, Long categoryId, Long locationId,
                                  String busNumber, String route, String stop, Priority priority,
                                  boolean shared) {
        this(title, description, categoryId, locationId, busNumber, route, stop, priority, shared, null);
    }
}