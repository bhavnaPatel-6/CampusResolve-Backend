package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplaintAttachmentRepository extends JpaRepository<ComplaintAttachment, Long> {
    long countByComplaintIdAndDeletedAtIsNull(Long complaintId);
    List<ComplaintAttachment> findByComplaintIdAndDeletedAtIsNullOrderByCreatedAtAsc(Long complaintId);
    Optional<ComplaintAttachment> findByIdAndDeletedAtIsNull(Long id);
}
