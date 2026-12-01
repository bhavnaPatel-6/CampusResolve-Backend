package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.CancelRequest;
import com.campusResolve.dto.AppealComplaintRequest;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.ComplaintUpvoteResponse;
import com.campusResolve.dto.CreateComplaintRequest;
import com.campusResolve.dto.DuplicateCheckRequest;
import com.campusResolve.dto.DuplicateComplaintResponse;
import com.campusResolve.dto.ForwardComplaintRequest;
import com.campusResolve.dto.ReopenRequest;
import com.campusResolve.dto.RejectComplaintRequest;
import com.campusResolve.dto.TimelineEntryResponse;
import com.campusResolve.dto.WorkflowActionRequest;
import com.campusResolve.dto.PageResponse;
import com.campusResolve.dto.SharedComplaintResponse;
import com.campusResolve.dto.ComplaintProgressResponse;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintService;
import com.campusResolve.service.ComplaintEngagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final ComplaintEngagementService complaintEngagementService;

    public ComplaintController(ComplaintService complaintService,
                               ComplaintEngagementService complaintEngagementService) {
        this.complaintService = complaintService;
        this.complaintEngagementService = complaintEngagementService;
    }

    @PostMapping("/check-duplicates")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<List<DuplicateComplaintResponse>> checkDuplicates(
            @Valid @RequestBody DuplicateCheckRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintEngagementService.findPossibleDuplicates(request, auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintResponse> create(@Valid @RequestBody CreateComplaintRequest request,
                                                 @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.create(request, auth.id()));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<PageResponse<ComplaintResponse>> my(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.myComplaints(auth.id(), status, priority, page, size));
    }

    @GetMapping("/shared")
    public ApiResponse<PageResponse<SharedComplaintResponse>> shared(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.sharedComplaints(auth, status, priority, page, size));
    }

    @GetMapping("/{trackingId}")
    public ApiResponse<ComplaintResponse> detail(@PathVariable String trackingId,
                                                 @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.getByTrackingId(trackingId, auth));
    }

    @GetMapping("/{trackingId}/timeline")
    public ApiResponse<List<TimelineEntryResponse>> timeline(@PathVariable String trackingId,
                                                             @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.timeline(trackingId, auth));
    }

    @GetMapping("/{trackingId}/progress")
    public ApiResponse<ComplaintProgressResponse> progress(@PathVariable String trackingId,
                                                           @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.progress(trackingId, auth));
    }

    @PutMapping("/{trackingId}/upvote")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintUpvoteResponse> upvote(@PathVariable String trackingId,
                                                       @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintEngagementService.upvote(trackingId, auth), "Complaint upvoted");
    }

    @DeleteMapping("/{trackingId}/upvote")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintUpvoteResponse> removeUpvote(@PathVariable String trackingId,
                                                             @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintEngagementService.removeUpvote(trackingId, auth),
                "Complaint upvote removed");
    }

    @PostMapping("/{trackingId}/cancel")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintResponse> cancel(@PathVariable String trackingId,
                                                 @Valid @RequestBody(required = false) CancelRequest request,
                                                 @AuthenticationPrincipal AuthUser auth) {
        String reason = (request == null) ? null : request.reason();
        return ApiResponse.ok(complaintService.cancel(trackingId, reason, auth), "Complaint cancelled");
    }

    @PostMapping("/{trackingId}/forward")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<ComplaintResponse> forward(@PathVariable String trackingId,
                                                  @Valid @RequestBody ForwardComplaintRequest request,
                                                  @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.forward(
                trackingId, request.assigneeId(), request.note(), auth), "Complaint forwarded");
    }

    @PostMapping("/{trackingId}/start")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<ComplaintResponse> start(@PathVariable String trackingId,
                                                @RequestBody(required = false) WorkflowActionRequest request,
                                                @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.startWork(
                trackingId, request == null ? null : request.note(), auth));
    }

    @PostMapping("/{trackingId}/wait")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<ComplaintResponse> waitForUser(@PathVariable String trackingId,
                                                      @RequestBody(required = false) WorkflowActionRequest request,
                                                      @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.waitForUser(
                trackingId, request == null ? null : request.note(), auth));
    }

    @PostMapping("/{trackingId}/resolve")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<ComplaintResponse> resolve(@PathVariable String trackingId,
                                                  @RequestBody(required = false) WorkflowActionRequest request,
                                                  @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.resolve(
                trackingId, request == null ? null : request.note(), auth));
    }

    @PostMapping("/{trackingId}/confirm")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintResponse> confirm(@PathVariable String trackingId,
                                                  @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.confirmResolution(trackingId, auth));
    }

    @PostMapping("/{trackingId}/reopen")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintResponse> reopen(@PathVariable String trackingId,
                                                 @Valid @RequestBody ReopenRequest request,
                                                 @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.reopen(trackingId, request.reason(), auth));
    }

    @PostMapping("/{trackingId}/reject")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<ComplaintResponse> reject(@PathVariable String trackingId,
                                                 @Valid @RequestBody RejectComplaintRequest request,
                                                 @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.reject(
                trackingId, request.reason(), request.suspectedMisuse(), auth));
    }

    @PostMapping("/{trackingId}/appeal")
    @PreAuthorize("hasRole('USER')")
    public ApiResponse<ComplaintResponse> appeal(@PathVariable String trackingId,
                                                 @Valid @RequestBody AppealComplaintRequest request,
                                                 @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.appealRejection(trackingId, request.reason(), auth),
                "Complaint appeal submitted");
    }
}