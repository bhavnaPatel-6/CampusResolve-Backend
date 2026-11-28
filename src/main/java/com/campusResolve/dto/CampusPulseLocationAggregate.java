package com.campusResolve.dto;

import com.campusResolve.enums.LocationType;

public record CampusPulseLocationAggregate(Long locationId, String locationName,
                                           LocationType locationType, Long parentLocationId,
                                           Long reportCount) {
}
