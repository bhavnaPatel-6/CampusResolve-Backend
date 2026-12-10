package com.campusResolve.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "student_import_batches")
public class StudentImportBatch {

    @Id
    @Column(length = 40)
    private String id;

    @Column(nullable = false)
    private int totalProcessed;

    @Column(nullable = false)
    private int importedCount;

    @Column(nullable = false)
    private int failedCount;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String errorCsv;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected StudentImportBatch() {}

    public StudentImportBatch(String id, int totalProcessed, int importedCount,
                              int failedCount, String errorCsv) {
        this.id = id;
        this.totalProcessed = totalProcessed;
        this.importedCount = importedCount;
        this.failedCount = failedCount;
        this.errorCsv = errorCsv;
    }

    public String getId() { return id; }
    public String getErrorCsv() { return errorCsv; }
    public int getTotalProcessed() { return totalProcessed; }
    public int getImportedCount() { return importedCount; }
    public int getFailedCount() { return failedCount; }
    public Instant getCreatedAt() { return createdAt; }
}
