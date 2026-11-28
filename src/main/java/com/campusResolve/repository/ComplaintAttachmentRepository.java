package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface ComplaintAttachmentRepository extends JpaRepository<ComplaintAttachment, Long> {
    long countByComplaintIdAndDeletedAtIsNull(Long complaintId);
    long countByComplaintIdAndPurposeAndDeletedAtIsNull(Long complaintId, String purpose);
    long countByComplaintIdAndPurposeAndCreatedAtGreaterThanEqualAndDeletedAtIsNull(
            Long complaintId, String purpose, Instant createdAt);
    List<ComplaintAttachment> findByComplaintIdAndDeletedAtIsNullOrderByCreatedAtAsc(Long complaintId);
    Optional<ComplaintAttachment> findByIdAndDeletedAtIsNull(Long id);
}
