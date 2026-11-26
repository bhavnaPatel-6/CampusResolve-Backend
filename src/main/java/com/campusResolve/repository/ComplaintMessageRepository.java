package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintMessage;
import com.campusResolve.enums.MessageVisibility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintMessageRepository extends JpaRepository<ComplaintMessage, Long> {
    List<ComplaintMessage> findByComplaintIdOrderByCreatedAtAsc(Long complaintId);
    List<ComplaintMessage> findByComplaintIdAndVisibilityOrderByCreatedAtAsc(Long complaintId,
                                                                             MessageVisibility visibility);
}