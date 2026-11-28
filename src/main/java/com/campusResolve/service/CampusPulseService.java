package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.CampusPulseLocationAggregate;
import com.campusResolve.dto.CampusPulseLocationResponse;
import com.campusResolve.dto.CampusPulseMonthAggregate;
import com.campusResolve.dto.CampusPulseResponse;
import com.campusResolve.dto.CampusPulseTrendResponse;
import com.campusResolve.entity.Location;
import com.campusResolve.entity.User;
import com.campusResolve.enums.LocationType;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class CampusPulseService {

    private static final long MINIMUM_VISIBLE_REPORTS = 3;

    private final ComplaintRepository complaintRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;

    public CampusPulseService(ComplaintRepository complaintRepository,
                              LocationRepository locationRepository,
                              UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CampusPulseResponse getCampusPulse(Long campusId, int days, AuthUser auth) {
        if (auth.role() != Role.USER) {
            throw AppException.forbidden("CAMPUS_PULSE_FORBIDDEN", "Only campus users can view campus pulse");
        }
        if (days < 7 || days > 365) {
            throw AppException.badRequest("INVALID_PULSE_RANGE", "days must be between 7 and 365");
        }

        User user = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
        Location campus = locationRepository.findById(campusId)
                .filter(location -> location.isActive() && location.getType() == LocationType.CAMPUS)
                .filter(location -> user.getCampus() != null
                        && campusId.equals(user.getCampus().getId()))
                .orElseThrow(() -> AppException.notFound("CAMPUS_NOT_FOUND", "Campus was not found"));

        Instant until = Instant.now();
        Instant from = until.minus(Duration.ofDays(days));
        List<CampusPulseLocationResponse> hotspots =
                complaintRepository.campusPulseLocations(campusId, from, until, MINIMUM_VISIBLE_REPORTS).stream()
                        .map(this::toLocationResponse)
                        .toList();
        List<CampusPulseTrendResponse> monthlyTrend =
                complaintRepository.campusPulseMonthlyTrend(campusId, from, until).stream()
                        .filter(row -> value(row.reportCount()) >= MINIMUM_VISIBLE_REPORTS)
                        .map(this::toTrendResponse)
                        .toList();
        long visibleReports = hotspots.stream()
                .mapToLong(CampusPulseLocationResponse::reportCount)
                .sum();

        return new CampusPulseResponse(campus.getId(), campus.getName(), from, until,
                visibleReports, hotspots, monthlyTrend);
    }

    private CampusPulseLocationResponse toLocationResponse(CampusPulseLocationAggregate aggregate) {
        return new CampusPulseLocationResponse(aggregate.locationId(), aggregate.locationName(),
                aggregate.locationType(), aggregate.parentLocationId(), value(aggregate.reportCount()));
    }

    private CampusPulseTrendResponse toTrendResponse(CampusPulseMonthAggregate aggregate) {
        return new CampusPulseTrendResponse(numberValue(aggregate.year()), numberValue(aggregate.month()),
                value(aggregate.reportCount()));
    }

    private int numberValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        throw new IllegalStateException("Campus pulse query returned a non-numeric date part");
    }

    private long value(Long value) {
        return value == null ? 0 : value;
    }
}
