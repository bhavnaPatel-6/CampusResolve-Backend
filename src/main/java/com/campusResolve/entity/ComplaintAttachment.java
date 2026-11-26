package com.campusResolve.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "complaint_attachments",
        indexes = @Index(name = "idx_attachment_complaint", columnList = "complaint_id"))
public class ComplaintAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by_id", nullable = false)
    private User uploadedBy;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "storage_key", nullable = false, unique = true, length = 500)
    private String storageKey;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(nullable = false, length = 60)
    private String purpose;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant deletedAt;

    protected ComplaintAttachment() {
    }

    public ComplaintAttachment(Complaint complaint, User uploadedBy, String fileName,
                               String storageKey, String contentType, long fileSize, String purpose) {
        this.complaint = complaint;
        this.uploadedBy = uploadedBy;
        this.fileName = fileName;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.purpose = purpose;
    }

    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public User getUploadedBy() { return uploadedBy; }
    public String getFileName() { return fileName; }
    public String getStorageKey() { return storageKey; }
    public String getContentType() { return contentType; }
    public long getFileSize() { return fileSize; }
    public String getPurpose() { return purpose; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
