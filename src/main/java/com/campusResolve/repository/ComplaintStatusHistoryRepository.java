package com.campusResolve.repository;

import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.enums.ComplaintStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface ComplaintStatusHistoryRepository extends JpaRepository<ComplaintStatusHistory, Long> {
    List<ComplaintStatusHistory> findByComplaintIdOrderByCreatedAtAsc(Long complaintId);
    Optional<ComplaintStatusHistory> findTopByComplaintIdAndToStatusOrderByCreatedAtDesc(
            Long complaintId, ComplaintStatus toStatus);
    Page<ComplaintStatusHistory> findAllByOrderByCreatedAtDesc(Pageable pageable);
    long countByToStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            ComplaintStatus toStatus, Instant from, Instant until);

    @Query("""
            select count(h) from ComplaintStatusHistory h
            where h.toStatus = :toStatus
              and h.createdAt >= :from and h.createdAt < :until
              and (:departmentId is null or h.complaint.department.id = :departmentId)
            """)
    long countByToStatusAndDateRangeAndDepartment(
            @Param("toStatus") ComplaintStatus toStatus,
            @Param("from") Instant from,
            @Param("until") Instant until,
            @Param("departmentId") Long departmentId);

    @Query("select h from ComplaintStatusHistory h where h.complaint.department.id = :departmentId order by h.createdAt desc")
    Page<ComplaintStatusHistory> findByDepartmentId(@Param("departmentId") Long departmentId, Pageable pageable);

    @Query("""
            select h from ComplaintStatusHistory h
            where h.complaint.department.restricted = false
              and h.complaint.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR
            order by h.createdAt desc
            """)
    Page<ComplaintStatusHistory> findForUnrestrictedDepartments(Pageable pageable);

    @Query("""
            select h from ComplaintStatusHistory h
            where (h.complaint.department.restricted = false
                   and h.complaint.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR)
               or (h.complaint.routingType = com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD
                   and h.complaint.department.id in :departmentIds)
            order by h.createdAt desc
            """)
    Page<ComplaintStatusHistory> findForDepartmentAdmin(@Param("departmentIds") java.util.Collection<Long> departmentIds,
                                                        Pageable pageable);
}