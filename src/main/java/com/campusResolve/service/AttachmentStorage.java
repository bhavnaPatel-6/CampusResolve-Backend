package com.campusResolve.service;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

public interface AttachmentStorage {
    void put(String storageKey, byte[] content, String contentType) throws IOException;
    String downloadUrl(String storageKey, Long attachmentId);
    Optional<byte[]> readLocal(String storageKey) throws IOException;
    Instant downloadUrlExpiresAt();
}
