package com.campusResolve.repository;

import com.campusResolve.entity.Complaint;
import com.campusResolve.dto.AnalyticsCountResponse;
import com.campusResolve.dto.ComplaintPriorityCountResponse;
import com.campusResolve.dto.ComplaintStatusCountResponse;
import com.campusResolve.dto.CampusPulseLocationAggregate;
import com.campusResolve.dto.CampusPulseMonthAggregate;
import com.campusResolve.dto.DepartmentBreachAggregate;
import com.campusResolve.dto.MonthlyComplaintAggregate;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.ComplaintRoutingType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.PageRequest;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    Optional<Complaint> findByTrackingId(String trackingId);
    List<Complaint> findByAssignedSupervisorIsNullAndStatusInOrderByCreatedAtAsc(Collection<ComplaintStatus> statuses);
    List<Complaint> findByAssignedSupervisorIdAndStatusInOrderByCreatedAtAsc(Long userId, Collection<ComplaintStatus> statuses);
    List<Complaint> findByAssignedSupervisorId(Long userId);
    long countByAssignedSupervisorIdAndStatusNotIn(Long userId, Collection<ComplaintStatus> statuses);
    long countByAssignedSupervisorIdAndStatusIn(Long userId, Collection<ComplaintStatus> statuses);
    List<Complaint> findByStatusIn(Collection<ComplaintStatus> statuses);
    long countByStatusIn(Collection<ComplaintStatus> statuses);
    long countBySubmittedByCampusIdAndStatusIn(Long campusId, Collection<ComplaintStatus> statuses);
    long countBySubmittedByCampusIdIsNullAndStatusIn(Collection<ComplaintStatus> statuses);

    @Query("""
            select avg(c.resolutionMinutes) from Complaint c
            where c.resolutionMinutes is not null
              and c.status in :resolvedStatuses
              and c.submittedBy.campus.id = :campusId
            """)
    Double averageResolutionMinutesByCampus(@Param("campusId") Long campusId,
                                            @Param("resolvedStatuses") Collection<ComplaintStatus> resolvedStatuses);

    @Query("""
            select avg(c.resolutionMinutes) from Complaint c
            where c.resolutionMinutes is not null
              and c.status in :resolvedStatuses
              and c.submittedBy.campus is null
            """)
    Double averageResolutionMinutesWithoutCampus(
            @Param("resolvedStatuses") Collection<ComplaintStatus> resolvedStatuses);

    @Query("""
            select count(c) from Complaint c
            where c.submittedBy.campus.id = :campusId
              and c.status in :statuses
              and c.shared = true and c.department.restricted = false and c.category.restricted = false
            """)
    long countPublicByCampusAndStatusIn(@Param("campusId") Long campusId,
                                        @Param("statuses") Collection<ComplaintStatus> statuses);

    @Query("""
            select count(c) from Complaint c
            where c.submittedBy.campus is null
              and c.status in :statuses
              and c.shared = true and c.department.restricted = false and c.category.restricted = false
            """)
    long countPublicWithoutCampusAndStatusIn(@Param("statuses") Collection<ComplaintStatus> statuses);

    @Query("""
            select count(c) from Complaint c
            where c.status in :statuses
              and c.shared = true and c.department.restricted = false and c.category.restricted = false
            """)
    long countPublicByStatusIn(@Param("statuses") Collection<ComplaintStatus> statuses);

    @Query("""
            select avg(c.resolutionMinutes) from Complaint c
            where c.submittedBy.campus.id = :campusId
              and c.status in :resolvedStatuses and c.resolutionMinutes is not null
              and c.shared = true and c.department.restricted = false and c.category.restricted = false
            """)
    Double averagePublicResolutionMinutesByCampus(
            @Param("campusId") Long campusId,
            @Param("resolvedStatuses") Collection<ComplaintStatus> resolvedStatuses);

    @Query("""
            select avg(c.resolutionMinutes) from Complaint c
            where c.submittedBy.campus is null
              and c.status in :resolvedStatuses and c.resolutionMinutes is not null
              and c.shared = true and c.department.restricted = false and c.category.restricted = false
            """)
    Double averagePublicResolutionMinutesWithoutCampus(
            @Param("resolvedStatuses") Collection<ComplaintStatus> resolvedStatuses);

    @Query("""
            select avg(c.resolutionMinutes) from Complaint c
            where c.status in :resolvedStatuses and c.resolutionMinutes is not null
              and c.shared = true and c.department.restricted = false and c.category.restricted = false
            """)
    Double averagePublicResolutionMinutes(@Param("resolvedStatuses") Collection<ComplaintStatus> resolvedStatuses);

    @Query("""
            select count(c) from Complaint c
            where c.submittedBy.id = :userId
              and c.intentionalMisuseConfirmedAt >= :since
              and c.intentionalMisuseConfirmedAt < :until
            """)
    long countConfirmedMisuseForUser(@Param("userId") Long userId,
                                     @Param("since") Instant since,
                                     @Param("until") Instant until);

    @Query("""
            select new com.campusResolve.dto.ComplaintStatusCountResponse(c.status, count(c))
            from Complaint c
            where c.createdAt >= :from and c.createdAt < :until
              and (:departmentId is null or c.department.id = :departmentId)
            group by c.status
            order by c.status
            """)
    List<ComplaintStatusCountResponse> countCreatedByStatus(@Param("from") Instant from,
                                                             @Param("until") Instant until,
                                                             @Param("departmentId") Long departmentId);

    @Query("""
            select new com.campusResolve.dto.ComplaintPriorityCountResponse(c.priority, count(c))
            from Complaint c
            where c.createdAt >= :from and c.createdAt < :until
              and (:departmentId is null or c.department.id = :departmentId)
            group by c.priority
            order by c.priority
            """)
    List<ComplaintPriorityCountResponse> countCreatedByPriority(@Param("from") Instant from,
                                                                @Param("until") Instant until,
                                                                @Param("departmentId") Long departmentId);

    @Query("""
            select new com.campusResolve.dto.AnalyticsCountResponse(c.category.name, count(c))
            from Complaint c
            where c.createdAt >= :from and c.createdAt < :until
              and (:departmentId is null or c.department.id = :departmentId)
            group by c.category.id, c.category.name
            order by c.category.name
            """)
    List<AnalyticsCountResponse> countCreatedByCategory(@Param("from") Instant from,
                                                        @Param("until") Instant until,
                                                        @Param("departmentId") Long departmentId);

    @Query("""
            select new com.campusResolve.dto.DepartmentBreachAggregate(
                c.department.id, c.department.name, count(c),
                sum(case when c.responseBreached = true then 1 else 0 end),
                sum(case when c.resolutionBreached = true then 1 else 0 end),
                sum(case when c.responseBreached = true or c.resolutionBreached = true then 1 else 0 end))
            from Complaint c
            where c.createdAt >= :from and c.createdAt < :until
              and (:departmentId is null or c.department.id = :departmentId)
            group by c.department.id, c.department.name
            """)
    List<DepartmentBreachAggregate> departmentBreachAggregates(@Param("from") Instant from,
                                                               @Param("until") Instant until,
                                                               @Param("departmentId") Long departmentId);

    @Query("""
            select new com.campusResolve.dto.MonthlyComplaintAggregate(
                function('year', c.createdAt), function('month', c.createdAt), count(c),
                sum(case when c.responseBreached = true then 1 else 0 end),
                sum(case when c.resolutionBreached = true then 1 else 0 end))
            from Complaint c
            where c.createdAt >= :from and c.createdAt < :until
              and (:departmentId is null or c.department.id = :departmentId)
            group by function('year', c.createdAt), function('month', c.createdAt)
            order by function('year', c.createdAt), function('month', c.createdAt)
            """)
    List<MonthlyComplaintAggregate> monthlyComplaintAggregates(@Param("from") Instant from,
                                                               @Param("until") Instant until,
                                                               @Param("departmentId") Long departmentId);

    @Query("""
            select count(c) from Complaint c
            where c.intentionalMisuseConfirmedAt >= :from and c.intentionalMisuseConfirmedAt < :until
              and (:departmentId is null or c.department.id = :departmentId)
            """)
    long countConfirmedMisuseBetween(@Param("from") Instant from, @Param("until") Instant until,
                                     @Param("departmentId") Long departmentId);

    @Query("""
            select c from Complaint c
            where c.status in :openStatuses
              and (((c.firstResponseAt is null) and c.responseDueAt > :now
                    and c.responseDueAt <= :dueBefore)
                   or (c.resolutionDueAt > :now and c.resolutionDueAt <= :dueBefore))
              and (:superAdmin = true or
                   ((c.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR
                     and c.department.restricted = false)
                    or (c.routingType = com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD
                        and (:allDepartments = true or c.department.id in :departmentIds))))
            order by case
                when c.firstResponseAt is null and c.responseDueAt <= c.resolutionDueAt
                then c.responseDueAt else c.resolutionDueAt end asc
            """)
    Page<Complaint> findAdminAtRisk(@Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                    @Param("now") Instant now,
                                    @Param("dueBefore") Instant dueBefore,
                                    @Param("departmentIds") Collection<Long> departmentIds,
                                    @Param("superAdmin") boolean superAdmin,
                                    @Param("allDepartments") boolean allDepartments,
                                    Pageable pageable);

    @Query("""
            select new com.campusResolve.dto.CampusPulseLocationAggregate(
                loc.id, loc.name, loc.type, parent.id, count(c))
            from Complaint c
            left join c.location loc
            left join loc.parent parent
            where c.submittedBy.campus.id = :campusId
              and c.location is not null
              and loc.active = true
              and c.createdAt >= :from and c.createdAt < :until
              and c.shared = true
              and c.department.restricted = false
              and c.category.restricted = false
              and c.status not in (
                  com.campusResolve.enums.ComplaintStatus.CANCELLED,
                  com.campusResolve.enums.ComplaintStatus.REJECTED,
                  com.campusResolve.enums.ComplaintStatus.ADMIN_REVIEW,
                  com.campusResolve.enums.ComplaintStatus.APPEAL_PENDING)
            group by loc.id, loc.name, loc.type, parent.id
            having count(c) >= :minimumReports
            order by count(c) desc, loc.name
            """)
    List<CampusPulseLocationAggregate> campusPulseLocations(@Param("campusId") Long campusId,
                                                            @Param("from") Instant from,
                                                            @Param("until") Instant until,
                                                            @Param("minimumReports") long minimumReports);

    @Query("""
            select new com.campusResolve.dto.CampusPulseMonthAggregate(
                function('year', c.createdAt), function('month', c.createdAt), count(c))
            from Complaint c
            where c.submittedBy.campus.id = :campusId
              and c.createdAt >= :from and c.createdAt < :until
              and c.shared = true
              and c.department.restricted = false
              and c.category.restricted = false
              and c.status not in (
                  com.campusResolve.enums.ComplaintStatus.CANCELLED,
                  com.campusResolve.enums.ComplaintStatus.REJECTED,
                  com.campusResolve.enums.ComplaintStatus.ADMIN_REVIEW,
                  com.campusResolve.enums.ComplaintStatus.APPEAL_PENDING)
            group by function('year', c.createdAt), function('month', c.createdAt)
            order by function('year', c.createdAt), function('month', c.createdAt)
            """)
    List<CampusPulseMonthAggregate> campusPulseMonthlyTrend(@Param("campusId") Long campusId,
                                                            @Param("from") Instant from,
                                                            @Param("until") Instant until);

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
                   ((c.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR
                     and c.department.restricted = false)
                    or (c.routingType = com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD
                        and (:allDepartments = true or c.department.id in :departmentIds))))
            order by c.createdAt asc
            """)
    Page<Complaint> findAdminUnassigned(@Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                         @Param("status") ComplaintStatus status,
                                         @Param("priority") Priority priority,
                                         @Param("departmentIds") Collection<Long> departmentIds,
                                         @Param("superAdmin") boolean superAdmin,
                                         @Param("allDepartments") boolean allDepartments,
                                         Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.assignedSupervisor.id = :assigneeId
              and c.status in :openStatuses
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
              and (:superAdmin = true or
                   ((c.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR
                     and c.department.restricted = false)
                    or (c.routingType = com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD
                        and (:allDepartments = true or c.department.id in :departmentIds))))
            order by c.createdAt asc
            """)
    Page<Complaint> findAdminAssigned(@Param("assigneeId") Long assigneeId,
                                      @Param("openStatuses") Collection<ComplaintStatus> openStatuses,
                                      @Param("status") ComplaintStatus status,
                                      @Param("priority") Priority priority,
                                      @Param("departmentIds") Collection<Long> departmentIds,
                                      @Param("superAdmin") boolean superAdmin,
                                      @Param("allDepartments") boolean allDepartments,
                                      Pageable pageable);

    @Query("""
            select c from Complaint c
            where (:departmentFilter is null or c.department.id = :departmentFilter)
              and (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
              and (:superAdmin = true or
                   ((c.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR
                     and c.department.restricted = false)
                    or (c.routingType = com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD
                        and (:allDepartments = true or c.department.id in :departmentIds))))
            order by c.createdAt desc
            """)
    Page<Complaint> findAdminDepartmentComplaints(@Param("departmentFilter") Long departmentFilter,
                                                  @Param("departmentIds") Collection<Long> departmentIds,
                                                  @Param("status") ComplaintStatus status,
                                                  @Param("priority") Priority priority,
                                                  @Param("superAdmin") boolean superAdmin,
                                                  @Param("allDepartments") boolean allDepartments,
                                                  Pageable pageable);

    @Query("""
            select c from Complaint c
            where (:status is null or c.status = :status)
              and (:priority is null or c.priority = :priority)
              and (:departmentId is null or c.department.id = :departmentId)
            order by c.createdAt desc
            """)
    Page<Complaint> findAllForSuperAdmin(@Param("status") ComplaintStatus status,
                                         @Param("priority") Priority priority,
                                         @Param("departmentId") Long departmentId,
                                         Pageable pageable);

    @Query("""
            select c from Complaint c
            where c.status in :reviewStatuses
              and (:superAdmin = true or
                   ((c.routingType = com.campusResolve.enums.ComplaintRoutingType.SUPERVISOR
                     and c.department.restricted = false)
                    or (c.routingType = com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD
                        and (:allDepartments = true or c.department.id in :departmentIds))))
            order by c.updatedAt desc, c.createdAt desc
            """)
    Page<Complaint> findAdminReviewQueue(@Param("reviewStatuses") Collection<ComplaintStatus> reviewStatuses,
                                        @Param("departmentIds") Collection<Long> departmentIds,
                                         @Param("superAdmin") boolean superAdmin,
                                        @Param("allDepartments") boolean allDepartments,
                                         Pageable pageable);

    @Query(value = "select * from complaints where id = :complaintId for update", nativeQuery = true)
    Optional<Complaint> findByIdForUpdate(@Param("complaintId") Long complaintId);

    @Query(value = "select * from complaints where tracking_id = :trackingId for update", nativeQuery = true)
    Optional<Complaint> findByTrackingIdForUpdate(@Param("trackingId") String trackingId);
}