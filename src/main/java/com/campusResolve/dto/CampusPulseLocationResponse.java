package com.campusResolve.dto;

import com.campusResolve.enums.LocationType;

public record CampusPulseLocationResponse(Long locationId, String locationName,
                                          LocationType locationType, Long parentLocationId,
                                          long reportCount) {
}
