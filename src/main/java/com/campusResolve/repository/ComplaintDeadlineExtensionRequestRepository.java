package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintDeadlineExtensionRequest;
import com.campusResolve.enums.WorkflowRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ComplaintDeadlineExtensionRequestRepository
        extends JpaRepository<ComplaintDeadlineExtensionRequest, Long> {
    List<ComplaintDeadlineExtensionRequest> findByStatusOrderByCreatedAtAsc(WorkflowRequestStatus status);
    boolean existsByComplaintIdAndStatus(Long complaintId, WorkflowRequestStatus status);
}
