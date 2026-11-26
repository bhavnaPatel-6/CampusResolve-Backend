package com.campusResolve.dto;

import com.campusResolve.entity.ComplaintAttachment;

import java.time.Instant;

public record AttachmentResponse(
        Long id,
        Long complaintId,
        String fileName,
        String contentType,
        long fileSize,
        String purpose,
        Instant createdAt) {

    public static AttachmentResponse from(ComplaintAttachment attachment) {
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getComplaint().getId(),
                attachment.getFileName(),
                attachment.getContentType(),
                attachment.getFileSize(),
                attachment.getPurpose(),
                attachment.getCreatedAt());
    }
}
