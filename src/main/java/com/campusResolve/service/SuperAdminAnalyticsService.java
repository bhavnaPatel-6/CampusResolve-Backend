package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.AnalyticsCountResponse;
import com.campusResolve.dto.ComplaintPriorityCountResponse;
import com.campusResolve.dto.ComplaintStatusCountResponse;
import com.campusResolve.dto.DepartmentBreachAggregate;
import com.campusResolve.dto.DepartmentBreachAnalyticsResponse;
import com.campusResolve.dto.MonthlyComplaintAggregate;
import com.campusResolve.dto.MonthlyComplaintTrendResponse;
import com.campusResolve.dto.ReviewAnalyticsResponse;
import com.campusResolve.dto.SuperAdminAnalyticsResponse;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;

@Service
public class SuperAdminAnalyticsService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintStatusHistoryRepository historyRepository;

    public SuperAdminAnalyticsService(ComplaintRepository complaintRepository,
                                     ComplaintStatusHistoryRepository historyRepository) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
    }

    @Transactional(readOnly = true)
    public SuperAdminAnalyticsResponse getAnalytics(LocalDate requestedStart, LocalDate requestedEnd,
                                                    Long departmentId) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate end = requestedEnd == null ? today : requestedEnd;
        LocalDate start = requestedStart == null ? end.minusMonths(12) : requestedStart;
        if (start.isAfter(end)) {
            throw AppException.badRequest("INVALID_DATE_RANGE", "startDate must be on or before endDate");
        }

        Instant from = start.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant until = end.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<ComplaintStatusCountResponse> statusCounts =
                complaintRepository.countCreatedByStatus(from, until, departmentId);
        List<ComplaintPriorityCountResponse> priorityCounts =
                complaintRepository.countCreatedByPriority(from, until, departmentId).stream()
                        .sorted(Comparator.comparingInt(row -> row.priority().ordinal()))
                        .toList();
        List<AnalyticsCountResponse> categoryCounts =
                complaintRepository.countCreatedByCategory(from, until, departmentId);

        List<DepartmentBreachAnalyticsResponse> departmentBreaches =
                complaintRepository.departmentBreachAggregates(from, until, departmentId).stream()
                        .map(this::toDepartmentResponse)
                        .sorted(Comparator.comparingLong(
                                        (DepartmentBreachAnalyticsResponse row) -> row.totalBreachedComplaints())
                                .reversed()
                                .thenComparing(row -> row.departmentName()))
                        .toList();
        List<MonthlyComplaintTrendResponse> monthlyTrend =
                complaintRepository.monthlyComplaintAggregates(from, until, departmentId).stream()
                        .map(this::toMonthlyResponse)
                        .toList();

        long responseBreaches = departmentBreaches.stream()
                .mapToLong(row -> row.responseBreaches()).sum();
        long resolutionBreaches = departmentBreaches.stream()
                .mapToLong(row -> row.resolutionBreaches()).sum();
        long totalComplaints = statusCounts.stream().mapToLong(row -> row.count()).sum();
        ReviewAnalyticsResponse reviewMetrics = new ReviewAnalyticsResponse(
                historyRepository.countByToStatusAndDateRangeAndDepartment(
                        ComplaintStatus.REJECTED, from, until, departmentId),
                historyRepository.countByToStatusAndDateRangeAndDepartment(
                        ComplaintStatus.APPEAL_PENDING, from, until, departmentId),
                complaintRepository.countConfirmedMisuseBetween(from, until, departmentId));

        return new SuperAdminAnalyticsResponse(start, end, totalComplaints, statusCounts, priorityCounts,
                categoryCounts, responseBreaches, resolutionBreaches, departmentBreaches,
                monthlyTrend, reviewMetrics);
    }

    private DepartmentBreachAnalyticsResponse toDepartmentResponse(DepartmentBreachAggregate aggregate) {
        long count = value(aggregate.complaintCount());
        long response = value(aggregate.responseBreaches());
        long resolution = value(aggregate.resolutionBreaches());
        return new DepartmentBreachAnalyticsResponse(
                aggregate.departmentId(), aggregate.departmentName(), count,
                response, ratePercent(response, count),
                resolution, ratePercent(resolution, count),
                value(aggregate.totalBreached()));
    }

    private MonthlyComplaintTrendResponse toMonthlyResponse(MonthlyComplaintAggregate aggregate) {
        return new MonthlyComplaintTrendResponse(
                numberValue(aggregate.year()), numberValue(aggregate.month()), value(aggregate.complaintCount()),
                value(aggregate.responseBreaches()), value(aggregate.resolutionBreaches()));
    }

    private int numberValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        throw new IllegalStateException("Monthly analytics query returned a non-numeric date part");
    }

    private long value(Long value) {
        return value == null ? 0 : value;
    }

    private double ratePercent(long count, long total) {
        return total == 0 ? 0 : Math.round(count * 10_000.0 / total) / 100.0;
    }
}
