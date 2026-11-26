package com.campusResolve.dto;

import com.campusResolve.entity.ComplaintMessage;
import com.campusResolve.enums.MessageVisibility;
import com.campusResolve.enums.Role;

import java.time.Instant;

public record MessageResponse(Long id, String authorName, Role authorRole, String body,
                              MessageVisibility visibility, Instant createdAt) {

    // Transaction ke andar call karna (author lazy hai)
    public static MessageResponse from(ComplaintMessage m) {
        return new MessageResponse(m.getId(), m.getAuthor().getName(), m.getAuthor().getRole(),
                m.getBody(), m.getVisibility(), m.getCreatedAt());
    }
}