package com.campusResolve.repository;

import com.campusResolve.entity.Complaint;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import jakarta.persistence.LockModeType;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    Optional<Complaint> findByTrackingId(String trackingId);
    List<Complaint> findByAssignedSupervisorIsNullAndStatusInOrderByCreatedAtAsc(Collection<ComplaintStatus> statuses);
    List<Complaint> findByAssignedSupervisorIdAndStatusInOrderByCreatedAtAsc(Long userId, Collection<ComplaintStatus> statuses);
    long countByAssignedSupervisorIdAndStatusNotIn(Long userId, Collection<ComplaintStatus> statuses);
    long countByAssignedSupervisorIdAndStatusIn(Long userId, Collection<ComplaintStatus> statuses);
    List<Complaint> findByStatusIn(Collection<ComplaintStatus> statuses);

    @Query("""
            select c from Complaint c
            where c.submittedBy.id = :ownerId
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
            order by c.createdAt desc
            """)
    Page<Complaint> findSubmittedFiltered(@Param("ownerId") Long ownerId,
                                          @Param("status") ComplaintStatus status,
                                          @Param("priority") Priority priority,
                                          Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.assignedSupervisor.id = :supervisorId
              and c.status in :openStatuses
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
              and (:criticalOnly = false or c.priority = com.campusResolve.enums.Priority.CRITICAL)
              and (:overdueOnly = false or
                   (c.firstResponseAt is null and c.responseDueAt <= :now) or
                   c.resolutionDueAt <= :now)
              and (:dueSoonOnly = false or
                   (c.firstResponseAt is null and c.responseDueAt > :now
                    and c.responseDueAt <= :dueBefore) or
                   (c.resolutionDueAt > :now and c.resolutionDueAt <= :dueBefore))
            order by c.createdAt desc
            """)
    Page<Complaint> findSupervisorQueue(@Param("supervisorId") Long supervisorId,
                                        @Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                        @Param("status") ComplaintStatus status,
                                        @Param("priority") Priority priority,
                                        @Param("criticalOnly") boolean criticalOnly,
                                        @Param("overdueOnly") boolean overdueOnly,
                                        @Param("dueSoonOnly") boolean dueSoonOnly,
                                        @Param("now") Instant now,
                                        @Param("dueBefore") Instant dueBefore,
                                        Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.shared = true
              and c.submittedBy.campus.id = :campusId
              and c.department.restricted = false
              and c.category.restricted = false
              and c.status not in (
                  com.campusResolve.enums.ComplaintStatus.CANCELLED,
                  com.campusResolve.enums.ComplaintStatus.REJECTED,
                  com.campusResolve.enums.ComplaintStatus.ADMIN_REVIEW,
                  com.campusResolve.enums.ComplaintStatus.APPEAL_PENDING)
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
            order by c.createdAt desc
            """)
    Page<Complaint> findSharedByCampus(@Param("campusId") Long campusId,
                                       @Param("status") ComplaintStatus status,
                                       @Param("priority") Priority priority,
                                       Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.submittedBy.campus.id = :campusId
              and c.submittedBy.id <> :ownerId
              and c.category.id = :categoryId
              and (:locationId is null or c.location.id = :locationId)
              and c.status in :openStatuses
              and c.createdAt >= :createdAfter
              and c.shared = true
              and c.department.restricted = false
              and c.category.restricted = false
            order by c.createdAt desc
            """)
    List<Complaint> findDuplicateCandidates(@Param("campusId") Long campusId,
                                            @Param("ownerId") Long ownerId,
                                            @Param("categoryId") Long categoryId,
                                            @Param("locationId") Long locationId,
                                            @Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                            @Param("createdAfter") Instant createdAfter,
                                            PageRequest pageRequest);

    @Query("""
            select c from Complaint c
            where c.assignedSupervisor is null
              and c.status in :openStatuses
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
              and (:superAdmin = true or
                   (:departmentId is null and c.department.restricted = false) or
                   (:departmentId is not null and c.department.id = :departmentId))
            order by c.createdAt asc
            """)
    Page<Complaint> findAdminUnassigned(@Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                         @Param("status") ComplaintStatus status,
                                         @Param("priority") Priority priority,
                                         @Param("departmentId") Long departmentId,
                                         @Param("superAdmin") boolean superAdmin,
                                         Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.assignedSupervisor.id = :assigneeId
              and c.status in :openStatuses
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
              and (:superAdmin = true or
                   (:departmentId is null and c.department.restricted = false) or
                   (:departmentId is not null and c.department.id = :departmentId))
            order by c.createdAt asc
            """)
    Page<Complaint> findAdminAssigned(@Param("assigneeId") Long assigneeId,
                                      @Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                      @Param("status") ComplaintStatus status,
                                      @Param("priority") Priority priority,
                                      @Param("departmentId") Long departmentId,
                                      @Param("superAdmin") boolean superAdmin,
                                      Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.status in :reviewStatuses
              and (:superAdmin = true or
                   (:departmentId is null and c.department.restricted = false) or
                   (:departmentId is not null and c.department.id = :departmentId))
            order by c.updatedAt desc, c.createdAt desc
            """)
    Page<Complaint> findAdminReviewQueue(@Param("reviewStatuses") Collection<ComplaintStatus> reviewStatuses,
                                         @Param("departmentId") Long departmentId,
                                         @Param("superAdmin") boolean superAdmin,
                                         Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Complaint c where c.id = :complaintId")
    Optional<Complaint> findByIdForUpdate(@Param("complaintId") Long complaintId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Complaint c where c.trackingId = :trackingId")
    Optional<Complaint> findByTrackingIdForUpdate(@Param("trackingId") String trackingId);
}