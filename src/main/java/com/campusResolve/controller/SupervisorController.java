package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.PageResponse;
import com.campusResolve.dto.UserResponse;
import com.campusResolve.dto.WorkloadResponse;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/supervisor")
@PreAuthorize("hasRole('SUPERVISOR')")
public class SupervisorController {

    private final ComplaintService complaintService;

    public SupervisorController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping("/complaints/assigned")
    public ApiResponse<PageResponse<ComplaintResponse>> assigned(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.supervisorAssigned(
                auth, status, priority, false, false, false, page, size));
    }

    @GetMapping("/complaints/{complaintId}/forward-targets")
    public ApiResponse<List<UserResponse>> forwardTargets(
            @PathVariable Long complaintId,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.supervisorForwardTargets(complaintId, auth));
    }

    @GetMapping("/complaints/critical")
    public ApiResponse<PageResponse<ComplaintResponse>> critical(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.supervisorAssigned(
                auth, status, Priority.CRITICAL, true, false, false, page, size));
    }

    @GetMapping("/complaints/overdue")
    public ApiResponse<PageResponse<ComplaintResponse>> overdue(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.supervisorAssigned(
                auth, status, priority, false, true, false, page, size));
    }

    @GetMapping("/complaints/due-soon")
    public ApiResponse<PageResponse<ComplaintResponse>> dueSoon(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.supervisorAssigned(
                auth, status, priority, false, false, true, page, size));
    }

    @GetMapping("/workload")
    public ApiResponse<WorkloadResponse> workload(@AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.supervisorWorkload(auth));
    }
}
