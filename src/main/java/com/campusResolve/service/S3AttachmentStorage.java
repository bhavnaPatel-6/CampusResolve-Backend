package com.campusResolve.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
public class S3AttachmentStorage implements AttachmentStorage {

    private static final Duration URL_TTL = Duration.ofMinutes(5);

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;

    public S3AttachmentStorage(S3Client s3Client, S3Presigner s3Presigner,
                               @Value("${app.storage.s3.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket;
        if (bucket.isBlank()) {
            throw new IllegalStateException("AWS_S3_BUCKET must be configured when S3 storage is enabled");
        }
    }

    @Override
    public void put(String storageKey, byte[] content, String contentType) {
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(storageKey)
                        .contentType(contentType)
                        .build(),
                RequestBody.fromBytes(content));
    }

    @Override
    public String downloadUrl(String storageKey, Long attachmentId) {
        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(storageKey)
                .responseContentDisposition("attachment")
                .build();
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(URL_TTL)
                .getObjectRequest(getRequest)
                .build();
        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public Optional<byte[]> readLocal(String storageKey) throws IOException {
        return Optional.empty();
    }

    @Override
    public Instant downloadUrlExpiresAt() {
        return Instant.now().plus(URL_TTL);
    }
}
