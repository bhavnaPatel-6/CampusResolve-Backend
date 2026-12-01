package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintPin;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ComplaintPinRepository extends JpaRepository<ComplaintPin, Long> {
    boolean existsByComplaintIdAndUserId(Long complaintId, Long userId);
    Optional<ComplaintPin> findByComplaintIdAndUserId(Long complaintId, Long userId);
    List<ComplaintPin> findByUserIdOrderByCreatedAtDesc(Long userId);
}
