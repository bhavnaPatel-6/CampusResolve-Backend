package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.AdminDashboardResponse;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.ComplaintReviewRequest;
import com.campusResolve.dto.ForwardComplaintRequest;
import com.campusResolve.dto.TimelineEntryResponse;
import com.campusResolve.dto.UserResponse;
import com.campusResolve.dto.PriorityChangeRequest;
import com.campusResolve.dto.PageResponse;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
public class AdminController {

    private final ComplaintService complaintService;

    public AdminController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<AdminDashboardResponse> dashboard(@AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.adminDashboard(auth));
    }

    @GetMapping("/complaints/unassigned")
    public ApiResponse<PageResponse<ComplaintResponse>> unassigned(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.unassigned(auth, status, priority, page, size));
    }

    @GetMapping("/complaints")
    public ApiResponse<PageResponse<ComplaintResponse>> departmentComplaints(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.departmentComplaints(
                auth, departmentId, status, priority, page, size));
    }

    @GetMapping("/complaints/at-risk")
    public ApiResponse<PageResponse<ComplaintResponse>> atRisk(
            @RequestParam(defaultValue = "24") int withinHours,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.adminAtRisk(auth, withinHours, page, size));
    }

    @GetMapping("/complaints/reviews")
    public ApiResponse<PageResponse<ComplaintResponse>> reviewQueue(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.adminReviewQueue(auth, page, size));
    }

    @PostMapping("/complaints/{trackingId}/review")
    public ApiResponse<ComplaintResponse> review(@PathVariable String trackingId,
                                                 @Valid @RequestBody ComplaintReviewRequest request,
                                                 @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.decideReview(
                trackingId, request.decision(), request.reason(), auth), "Complaint review completed");
    }

    @GetMapping("/complaints/assigned/{userId}")
    public ApiResponse<PageResponse<ComplaintResponse>> assignedTo(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.assignedTo(userId, status, priority, page, size, auth));
    }

    @GetMapping("/complaints/{complaintId}/assignees")
    public ApiResponse<List<UserResponse>> assignees(@PathVariable Long complaintId,
                                                     @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.eligibleAssignees(complaintId, auth));
    }

    @PostMapping("/complaints/{trackingId}/reassign")
    public ApiResponse<ComplaintResponse> reassign(@PathVariable String trackingId,
                                                   @Valid @RequestBody ForwardComplaintRequest request,
                                                   @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.adminReassign(
                trackingId, request.assigneeId(), request.note(), auth), "Complaint reassigned");
    }

    @PatchMapping("/complaints/{trackingId}/priority")
    public ApiResponse<ComplaintResponse> changePriority(@PathVariable String trackingId,
                                                         @Valid @RequestBody PriorityChangeRequest request,
                                                         @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.adminChangePriority(
                trackingId, request.priority(), auth), "Complaint priority updated");
    }

    @GetMapping("/audit-logs")
    public ApiResponse<List<TimelineEntryResponse>> auditLogs(
            @RequestParam(required = false) String trackingId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size,
            @AuthenticationPrincipal AuthUser auth) {
        if (page < 0 || size < 1 || size > 100) {
            throw com.campusResolve.common.AppException.badRequest(
                    "INVALID_PAGE", "Page must be non-negative and size must be between 1 and 100");
        }
        return ApiResponse.ok(complaintService.auditLogs(trackingId, page, size, auth));
    }
}