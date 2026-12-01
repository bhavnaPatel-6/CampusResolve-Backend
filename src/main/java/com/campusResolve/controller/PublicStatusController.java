package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.PublicStatusResponse;
import com.campusResolve.service.PublicStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public")
public class PublicStatusController {
    private final PublicStatusService publicStatusService;

    public PublicStatusController(PublicStatusService publicStatusService) {
        this.publicStatusService = publicStatusService;
    }

    @GetMapping("/status")
    public ApiResponse<PublicStatusResponse> status() {
        return ApiResponse.ok(publicStatusService.getPublicStatus());
    }
}
