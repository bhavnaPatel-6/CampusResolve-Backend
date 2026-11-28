package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.LocationResponse;
import com.campusResolve.dto.CampusPulseResponse;
import com.campusResolve.enums.LocationType;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.CampusPulseService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class LocationController {

    private final LocationRepository locationRepository;
    private final CampusPulseService campusPulseService;

    public LocationController(LocationRepository locationRepository, CampusPulseService campusPulseService) {
        this.locationRepository = locationRepository;
        this.campusPulseService = campusPulseService;
    }

    // Saare campuses
    @GetMapping("/campuses")
    public ApiResponse<List<LocationResponse>> campuses() {
        return ApiResponse.ok(locationRepository.findByTypeAndActiveTrue(LocationType.CAMPUS)
                .stream().map(LocationResponse::from).toList());
    }

    @GetMapping("/locations/campuses")
    public ApiResponse<List<LocationResponse>> locationCampuses() {
        return campuses();
    }

    // Kisi parent ke bacche: campus -> buildings, building -> floors, floor -> rooms
    @GetMapping("/locations")
    public ApiResponse<List<LocationResponse>> children(@RequestParam Long parentId) {
        return ApiResponse.ok(locationRepository.findByParentIdAndActiveTrue(parentId)
                .stream().map(LocationResponse::from).toList());
    }

    @GetMapping("/campuses/{campusId}/pulse")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<CampusPulseResponse> campusPulse(
            @PathVariable Long campusId,
            @RequestParam(defaultValue = "90") int days,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(campusPulseService.getCampusPulse(campusId, days, auth));
    }
}