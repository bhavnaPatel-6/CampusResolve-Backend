package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.BulkComplaintActionRequest;
import com.campusResolve.dto.CampusHolidayRequest;
import com.campusResolve.dto.CampusHolidayResponse;
import com.campusResolve.dto.ChecklistCompletionRequest;
import com.campusResolve.dto.ChecklistStepResponse;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.DeadlineExtensionCreateRequest;
import com.campusResolve.dto.DeadlineExtensionResponse;
import com.campusResolve.dto.DepartmentTransferRequest;
import com.campusResolve.dto.ReassignmentRequestCreate;
import com.campusResolve.dto.ReassignmentRequestResponse;
import com.campusResolve.dto.ReplaceCategoryChecklistRequest;
import com.campusResolve.dto.SupervisorAvailabilityRequest;
import com.campusResolve.dto.WorkflowDecisionRequest;
import com.campusResolve.entity.Category;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintChecklistService;
import com.campusResolve.service.ComplaintService;
import com.campusResolve.service.ComplaintWorkflowService;
import com.campusResolve.repository.CategoryRepository;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class WorkflowController {
    private final ComplaintWorkflowService workflowService;
    private final ComplaintService complaintService;
    private final ComplaintChecklistService checklistService;
    private final CategoryRepository categoryRepository;

    public WorkflowController(ComplaintWorkflowService workflowService,
                              ComplaintService complaintService,
                              ComplaintChecklistService checklistService,
                              CategoryRepository categoryRepository) {
        this.workflowService = workflowService;
        this.complaintService = complaintService;
        this.checklistService = checklistService;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping("/staff/pinned")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<List<ComplaintResponse>> pinned(@AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.pinned(auth));
    }

    @PostMapping("/complaints/{trackingId}/pin")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<Void> pin(@PathVariable String trackingId, @AuthenticationPrincipal AuthUser auth) {
        workflowService.pin(trackingId, auth);
        return ApiResponse.ok(null, "Complaint pinned");
    }

    @DeleteMapping("/complaints/{trackingId}/pin")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<Void> unpin(@PathVariable String trackingId, @AuthenticationPrincipal AuthUser auth) {
        workflowService.unpin(trackingId, auth);
        return ApiResponse.ok(null, "Complaint unpinned");
    }

    @PatchMapping("/supervisor/availability")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public ApiResponse<Boolean> availability(@Valid @RequestBody SupervisorAvailabilityRequest request,
                                             @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.setAvailability(request.available(), auth));
    }

    @PostMapping("/complaints/{trackingId}/reassignment-requests")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public ApiResponse<ReassignmentRequestResponse> requestReassignment(
            @PathVariable String trackingId, @Valid @RequestBody ReassignmentRequestCreate request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.requestReassignment(trackingId, request, auth));
    }

    @GetMapping("/admin/reassignment-requests")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<List<ReassignmentRequestResponse>> pendingReassignments(
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.pendingReassignments(auth));
    }

    @PostMapping("/admin/reassignment-requests/{requestId}/decision")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<ReassignmentRequestResponse> decideReassignment(
            @PathVariable Long requestId, @Valid @RequestBody WorkflowDecisionRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.decideReassignment(requestId, request, auth));
    }

    @PostMapping("/complaints/{trackingId}/deadline-extension-requests")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public ApiResponse<DeadlineExtensionResponse> requestDeadlineExtension(
            @PathVariable String trackingId, @Valid @RequestBody DeadlineExtensionCreateRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.requestDeadlineExtension(trackingId, request, auth));
    }

    @GetMapping("/admin/deadline-extension-requests")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<List<DeadlineExtensionResponse>> pendingDeadlineExtensions(
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.pendingDeadlineExtensions(auth));
    }

    @PostMapping("/admin/deadline-extension-requests/{requestId}/decision")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<DeadlineExtensionResponse> decideDeadlineExtension(
            @PathVariable Long requestId, @Valid @RequestBody WorkflowDecisionRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.decideDeadlineExtension(requestId, request, auth));
    }

    @PostMapping("/admin/complaints/{trackingId}/transfer")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<ComplaintResponse> transferDepartment(
            @PathVariable String trackingId, @Valid @RequestBody DepartmentTransferRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.transferDepartment(trackingId, request, auth));
    }

    @PostMapping("/admin/complaints/bulk-action")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<List<ComplaintResponse>> bulkAction(
            @Valid @RequestBody BulkComplaintActionRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.bulkAction(request, auth));
    }

    @GetMapping("/admin/campus-holidays")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<List<CampusHolidayResponse>> holidays(@AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.holidays(auth));
    }

    @PostMapping("/admin/campus-holidays")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<CampusHolidayResponse> createHoliday(
            @Valid @RequestBody CampusHolidayRequest request, @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(workflowService.createHoliday(request, auth), "Campus holiday added");
    }

    @DeleteMapping("/admin/campus-holidays/{holidayId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<Void> deleteHoliday(@PathVariable Long holidayId,
                                           @AuthenticationPrincipal AuthUser auth) {
        workflowService.deleteHoliday(holidayId, auth);
        return ApiResponse.ok(null, "Campus holiday removed");
    }

    @GetMapping("/complaints/{trackingId}/checklist")
    public ApiResponse<List<ChecklistStepResponse>> checklist(@PathVariable String trackingId,
                                                              @AuthenticationPrincipal AuthUser auth) {
        var complaint = complaintService.findViewable(trackingId, auth);
        return ApiResponse.ok(checklistService.getChecklist(complaint));
    }

    @PatchMapping("/complaints/{trackingId}/checklist/{stepId}")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN','SUPER_ADMIN')")
    public ApiResponse<List<ChecklistStepResponse>> updateChecklistStep(
            @PathVariable String trackingId, @PathVariable Long stepId,
            @Valid @RequestBody ChecklistCompletionRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        var complaint = complaintService.findViewable(trackingId, auth);
        return ApiResponse.ok(checklistService.setCompletion(
                complaint, stepId, request.completed(), auth));
    }

    @GetMapping("/super-admin/categories/{categoryId}/resolution-checklist")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<ChecklistStepResponse>> categoryChecklist(@PathVariable Long categoryId) {
        return ApiResponse.ok(checklistService.categoryChecklist(activeCategory(categoryId)));
    }

    @PutMapping("/super-admin/categories/{categoryId}/resolution-checklist")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<ChecklistStepResponse>> replaceCategoryChecklist(
            @PathVariable Long categoryId, @Valid @RequestBody ReplaceCategoryChecklistRequest request) {
        return ApiResponse.ok(checklistService.replaceCategoryChecklist(
                activeCategory(categoryId), request.items()));
    }

    private Category activeCategory(Long id) {
        return categoryRepository.findById(id)
                .filter(category -> category.isActive())
                .orElseThrow(() -> com.campusResolve.common.AppException.notFound(
                        "CATEGORY_NOT_FOUND", "Category was not found"));
    }
}
