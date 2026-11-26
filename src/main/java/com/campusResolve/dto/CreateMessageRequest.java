package com.campusResolve.dto;

import com.campusResolve.enums.MessageVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// visibility na bheji to PUBLIC maani jayegi
public record CreateMessageRequest(@NotBlank @Size(max = 2000) String body, MessageVisibility visibility) {
}