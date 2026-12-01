package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintReassignmentRequest;
import com.campusResolve.enums.WorkflowRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ComplaintReassignmentRequestRepository
        extends JpaRepository<ComplaintReassignmentRequest, Long> {
    List<ComplaintReassignmentRequest> findByStatusOrderByCreatedAtAsc(WorkflowRequestStatus status);
    boolean existsByComplaintIdAndStatus(Long complaintId, WorkflowRequestStatus status);
}
