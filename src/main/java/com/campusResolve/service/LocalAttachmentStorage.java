package com.campusResolve.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalAttachmentStorage implements AttachmentStorage {

    private final Path root;
    private final String baseUrl;

    public LocalAttachmentStorage(@Value("${app.storage.local-directory:uploads}") String directory,
                                  @Value("${app.storage.local-base-url:http://localhost:8080}") String baseUrl) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @Override
    public void put(String storageKey, byte[] content, String contentType) throws IOException {
        Path target = resolve(storageKey);
        Files.createDirectories(target.getParent());
        Files.write(target, content);
    }

    @Override
    public String downloadUrl(String storageKey, Long attachmentId) {
        return baseUrl + "/api/v1/attachments/" + attachmentId + "/file";
    }

    @Override
    public Optional<byte[]> readLocal(String storageKey) throws IOException {
        Path target = resolve(storageKey);
        if (!Files.isRegularFile(target)) {
            return Optional.empty();
        }
        return Optional.of(Files.readAllBytes(target));
    }

    @Override
    public Instant downloadUrlExpiresAt() {
        return null;
    }

    private Path resolve(String storageKey) {
        Path target = root.resolve(storageKey).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid attachment storage key");
        }
        return target;
    }
}
