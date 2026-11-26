package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintUpvote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ComplaintUpvoteRepository extends JpaRepository<ComplaintUpvote, Long> {
    long countByComplaintId(Long complaintId);
    boolean existsByComplaintIdAndUserId(Long complaintId, Long userId);
    Optional<ComplaintUpvote> findByComplaintIdAndUserId(Long complaintId, Long userId);
}
