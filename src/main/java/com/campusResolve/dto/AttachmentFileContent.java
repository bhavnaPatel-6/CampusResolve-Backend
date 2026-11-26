package com.campusResolve.dto;

public record AttachmentFileContent(byte[] content, String contentType, String fileName) {
}
