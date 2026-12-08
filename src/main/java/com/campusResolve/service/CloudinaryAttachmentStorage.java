package com.campusResolve.service;

import com.cloudinary.Cloudinary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "cloudinary")
public class CloudinaryAttachmentStorage implements AttachmentStorage {

    private final Cloudinary cloudinary;

    public CloudinaryAttachmentStorage(
            @Value("${app.storage.cloudinary.cloud-name}") String cloudName,
            @Value("${app.storage.cloudinary.api-key}") String apiKey,
            @Value("${app.storage.cloudinary.api-secret}") String apiSecret) {
        if (cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            throw new IllegalStateException(
                    "CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET "
                            + "must be configured when Cloudinary storage is enabled");
        }
        this.cloudinary = new Cloudinary(Map.of(
                "cloud_name", cloudName,
                "api_key", apiKey,
                "api_secret", apiSecret,
                "secure", true));
    }

    @Override
    public void put(String storageKey, byte[] content, String contentType) throws IOException {
        String publicId = publicId(storageKey);
        String format = fileExtension(storageKey);
        Map<String, Object> options = Map.of(
                "public_id", publicId,
                "resource_type", "image",
                "type", "authenticated",
                "format", format,
                "overwrite", false,
                "unique_filename", false,
                "use_filename", false);
        cloudinary.uploader().upload(content, options);
    }

    @Override
    public String downloadUrl(String storageKey, Long attachmentId) {
        return cloudinary.url()
                .secure(true)
                .type("authenticated")
                .signed(true)
                .resourceType("image")
                .format(fileExtension(storageKey))
                .generate(publicId(storageKey));
    }

    @Override
    public Optional<byte[]> readLocal(String storageKey) {
        return Optional.empty();
    }

    @Override
    public Instant downloadUrlExpiresAt() {
        return null;
    }

    private String publicId(String storageKey) {
        String normalized = storageKey.replace('\\', '/');
        int extensionSeparator = normalized.lastIndexOf('.');
        if (extensionSeparator <= normalized.lastIndexOf('/')) {
            throw new IllegalArgumentException("Attachment storage key must include an image extension");
        }
        return normalized.substring(0, extensionSeparator);
    }

    private String fileExtension(String storageKey) {
        String normalized = storageKey.replace('\\', '/');
        int extensionSeparator = normalized.lastIndexOf('.');
        if (extensionSeparator <= normalized.lastIndexOf('/')) {
            throw new IllegalArgumentException("Attachment storage key must include an image extension");
        }
        return normalized.substring(extensionSeparator + 1);
    }
}
