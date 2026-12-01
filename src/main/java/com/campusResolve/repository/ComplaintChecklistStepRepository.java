package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintChecklistStep;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ComplaintChecklistStepRepository extends JpaRepository<ComplaintChecklistStep, Long> {
    List<ComplaintChecklistStep> findByComplaintIdOrderByDisplayOrderAsc(Long complaintId);
    long countByComplaintIdAndCompletedAtIsNull(Long complaintId);
}
