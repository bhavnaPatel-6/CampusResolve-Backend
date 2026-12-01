package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.*;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintService;
import com.campusResolve.service.SuperAdminAnalyticsService;
import com.campusResolve.service.SuperAdminService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminController {

    private final SuperAdminService superAdminService;
    private final SuperAdminAnalyticsService analyticsService;
    private final ComplaintService complaintService;

    public SuperAdminController(SuperAdminService superAdminService,
                                SuperAdminAnalyticsService analyticsService,
                                ComplaintService complaintService) {
        this.superAdminService = superAdminService;
        this.analyticsService = analyticsService;
        this.complaintService = complaintService;
    }

    @GetMapping("/complaints")
    public ApiResponse<PageResponse<SuperAdminComplaintResponse>> complaints(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(complaintService.allForSuperAdmin(
                auth, status, priority, departmentId, page, size));
    }

    @GetMapping("/analytics")
    public ApiResponse<SuperAdminAnalyticsResponse> analytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long departmentId) {
        return ApiResponse.ok(analyticsService.getAnalytics(startDate, endDate, departmentId));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserResponse>> users() {
        return ApiResponse.ok(superAdminService.users());
    }

    @PostMapping("/users")
    public ApiResponse<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok(superAdminService.createUser(request), "User created");
    }

    @PostMapping("/users/import")
    public ApiResponse<BulkStudentImportResponse> importStudentEmails(
            @Valid @RequestBody BulkStudentImportRequest request) {
        return ApiResponse.ok(superAdminService.importStudentEmails(request),
                "Student email import completed");
    }

    @PutMapping("/users/{userId}/role")
    public ApiResponse<UserResponse> updateUserRole(@PathVariable Long userId,
                                                    @Valid @RequestBody RoleUpdateRequest request,
                                                    @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(superAdminService.updateUserRole(userId, request, auth), "User role updated");
    }

    @GetMapping("/departments")
    public ApiResponse<List<DepartmentResponse>> departments() {
        return ApiResponse.ok(superAdminService.departments());
    }

    @PostMapping("/departments")
    public ApiResponse<DepartmentResponse> createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return ApiResponse.ok(superAdminService.createDepartment(request), "Department created");
    }

    @PutMapping("/departments/{id}")
    public ApiResponse<DepartmentResponse> updateDepartment(@PathVariable Long id,
                                                            @Valid @RequestBody DepartmentRequest request) {
        return ApiResponse.ok(superAdminService.updateDepartment(id, request), "Department updated");
    }

    @DeleteMapping("/departments/{id}")
    public ApiResponse<Void> deleteDepartment(@PathVariable Long id) {
        superAdminService.deleteDepartment(id);
        return ApiResponse.ok(null, "Department deactivated");
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryResponse>> categories() {
        return ApiResponse.ok(superAdminService.categories());
    }

    @PostMapping("/categories")
    public ApiResponse<CategoryResponse> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ApiResponse.ok(superAdminService.createCategory(request), "Category created");
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<CategoryResponse> updateCategory(@PathVariable Long id,
                                                        @Valid @RequestBody CategoryRequest request) {
        return ApiResponse.ok(superAdminService.updateCategory(id, request), "Category updated");
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        superAdminService.deleteCategory(id);
        return ApiResponse.ok(null, "Category deactivated");
    }

    @GetMapping("/locations")
    public ApiResponse<List<LocationResponse>> locations() {
        return ApiResponse.ok(superAdminService.locations());
    }

    @PostMapping("/locations")
    public ApiResponse<LocationResponse> createLocation(@Valid @RequestBody LocationRequest request) {
        return ApiResponse.ok(superAdminService.createLocation(request), "Location created");
    }

    @PutMapping("/locations/{id}")
    public ApiResponse<LocationResponse> updateLocation(@PathVariable Long id,
                                                        @Valid @RequestBody LocationRequest request) {
        return ApiResponse.ok(superAdminService.updateLocation(id, request), "Location updated");
    }

    @DeleteMapping("/locations/{id}")
    public ApiResponse<Void> deleteLocation(@PathVariable Long id) {
        superAdminService.deleteLocation(id);
        return ApiResponse.ok(null, "Location deactivated");
    }

    @GetMapping("/sla-rules")
    public ApiResponse<List<SlaRuleResponse>> slaRules() {
        return ApiResponse.ok(superAdminService.slaRules());
    }

    @PutMapping("/sla-rules/{priority}")
    public ApiResponse<SlaRuleResponse> updateSlaRule(@PathVariable Priority priority,
                                                      @Valid @RequestBody SlaRuleRequest request) {
        return ApiResponse.ok(superAdminService.updateSlaRule(priority, request), "SLA rule updated");
    }

    @GetMapping("/escalation-rules")
    public ApiResponse<List<EscalationRuleResponse>> escalationRules() {
        return ApiResponse.ok(superAdminService.escalationRules());
    }

    @PutMapping("/escalation-rules/{priority}")
    public ApiResponse<EscalationRuleResponse> updateEscalationRule(
            @PathVariable Priority priority, @Valid @RequestBody EscalationRuleRequest request) {
        return ApiResponse.ok(superAdminService.updateEscalationRule(priority, request),
                "Escalation rule updated");
    }
}
