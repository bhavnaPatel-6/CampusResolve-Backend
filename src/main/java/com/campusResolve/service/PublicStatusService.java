package com.campusResolve.service;

import com.campusResolve.dto.PublicCampusMetricResponse;
import com.campusResolve.dto.PublicStatusResponse;
import com.campusResolve.entity.Location;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.LocationType;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.LocationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class PublicStatusService {
    private static final List<ComplaintStatus> OPEN = List.of(
            ComplaintStatus.SUBMITTED, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.WAITING_FOR_USER, ComplaintStatus.REOPENED);
    private static final List<ComplaintStatus> RESOLVED = List.of(
            ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED);
    private static final long MINIMUM_PUBLIC_CAMPUS_REPORTS = 3;

    private final ComplaintRepository complaintRepository;
    private final LocationRepository locationRepository;

    public PublicStatusService(ComplaintRepository complaintRepository, LocationRepository locationRepository) {
        this.complaintRepository = complaintRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional(readOnly = true)
    public PublicStatusResponse getPublicStatus() {
        long open = complaintRepository.countPublicByStatusIn(OPEN);
        long resolved = complaintRepository.countPublicByStatusIn(RESOLVED);
        Double averageMinutes = complaintRepository.averagePublicResolutionMinutes(RESOLVED);

        List<PublicCampusMetricResponse> campusMetrics = new ArrayList<>();
        for (Location campus : locationRepository.findByTypeAndActiveTrue(LocationType.CAMPUS)) {
            long campusOpen = complaintRepository.countPublicByCampusAndStatusIn(campus.getId(), OPEN);
            long campusResolved = complaintRepository.countPublicByCampusAndStatusIn(campus.getId(), RESOLVED);
            if (campusOpen + campusResolved < MINIMUM_PUBLIC_CAMPUS_REPORTS) {
                continue;
            }
            campusMetrics.add(new PublicCampusMetricResponse(campus.getId(), campus.getName(),
                    campusOpen, campusResolved,
                    hours(complaintRepository.averagePublicResolutionMinutesByCampus(
                            campus.getId(), RESOLVED))));
        }
        return new PublicStatusResponse(Instant.now(), open, resolved, hours(averageMinutes), campusMetrics);
    }

    private Double hours(Double minutes) {
        return minutes == null ? null : Math.round(minutes / 60.0 * 10.0) / 10.0;
    }
}
