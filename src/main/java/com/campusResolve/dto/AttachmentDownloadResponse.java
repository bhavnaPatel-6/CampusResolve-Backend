package com.campusResolve.dto;

import java.time.Instant;

public record AttachmentDownloadResponse(String downloadUrl, Instant expiresAt) {
}
