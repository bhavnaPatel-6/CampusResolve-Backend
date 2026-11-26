package com.campusResolve.dto;

import com.campusResolve.entity.Location;
import com.campusResolve.enums.LocationType;

public record LocationResponse(Long id, String name, LocationType type, Long parentId) {

    public static LocationResponse from(Location l) {
        Long parentId = (l.getParent() == null) ? null : l.getParent().getId();
        return new LocationResponse(l.getId(), l.getName(), l.getType(), parentId);
    }
}