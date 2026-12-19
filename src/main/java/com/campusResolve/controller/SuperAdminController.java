package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.*;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.StudentCategory;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintService;
import com.campusResolve.service.SuperAdminAnalyticsService;
import com.campusResolve.service.SuperAdminService;
import com.campusResolve.service.StudentSpreadsheetImportService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminController {

    private final SuperAdminService superAdminService;
    private final SuperAdminAnalyticsService analyticsService;
    private final ComplaintService complaintService;
    private final StudentSpreadsheetImportService spreadsheetImportService;

    public SuperAdminController(SuperAdminService superAdminService,
                                SuperAdminAnalyticsService analyticsService,
                                ComplaintService complaintService,
                                StudentSpreadsheetImportService spreadsheetImportService) {
        this.superAdminService = superAdminService;
        this.analyticsService = analyticsService;
        this.complaintService = complaintService;
        this.spreadsheetImportService = spreadsheetImportService;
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
    public ApiResponse<List<UserResponse>> users(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long campusId) {
        return ApiResponse.ok(superAdminService.users(search, role, status, departmentId, campusId));
    }

    @GetMapping("/admins")
    public ApiResponse<List<UserResponse>> admins() {
        return ApiResponse.ok(superAdminService.usersByRole(Role.ADMIN));
    }

    @GetMapping("/supervisors")
    public ApiResponse<List<UserResponse>> supervisors() {
        return ApiResponse.ok(superAdminService.usersByRole(Role.SUPERVISOR));
    }

    @PostMapping("/users")
    public ApiResponse<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok(superAdminService.createUser(request), "User created");
    }

    @PutMapping("/users/{userId}")
    public ApiResponse<UserResponse> updateUser(@PathVariable Long userId,
                                                @Valid @RequestBody UserUpdateRequest request,
                                                @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(superAdminService.updateUser(userId, request, auth), "User updated");
    }

    @PatchMapping("/users/{userId}/status")
    public ApiResponse<UserResponse> updateUserStatus(@PathVariable Long userId,
                                                      @Valid @RequestBody UserStatusRequest request,
                                                      @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(superAdminService.updateUserStatus(
                userId, request.accountStatus(), auth), "User status updated");
    }

    @DeleteMapping("/users/{userId}")
    public ApiResponse<Void> deleteUser(@PathVariable Long userId,
                                        @AuthenticationPrincipal AuthUser auth) {
        superAdminService.deleteUser(userId, auth);
        return ApiResponse.ok(null, "User deactivated; complaint history retained");
    }

    @GetMapping("/admins/{adminId}/departments")
    public ApiResponse<AdminDepartmentAssignmentResponse> adminDepartments(@PathVariable Long adminId) {
        return ApiResponse.ok(superAdminService.adminDepartments(adminId));
    }

    @PutMapping("/admins/{adminId}/departments")
    public ApiResponse<AdminDepartmentAssignmentResponse> updateAdminDepartments(
            @PathVariable Long adminId,
            @Valid @RequestBody AdminDepartmentAssignmentRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(superAdminService.updateAdminDepartments(adminId, request, auth),
                "Admin department assignments updated");
    }

    @PostMapping("/users/import")
    public ApiResponse<BulkStudentImportResponse> importStudentEmails(
            @Valid @RequestBody BulkStudentImportRequest request) {
        return ApiResponse.ok(superAdminService.importStudentEmails(request),
                "Student email import completed");
    }

    @GetMapping("/students")
    public ApiResponse<PageResponse<UserResponse>> students(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) Long campusId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String academicYear,
            @RequestParam(required = false) StudentCategory studentCategory) {
        return ApiResponse.ok(superAdminService.students(search, status, campusId, departmentId,
                academicYear, studentCategory, page, size));
    }

    @GetMapping("/students/{studentId}")
    public ApiResponse<UserResponse> student(@PathVariable Long studentId) {
        return ApiResponse.ok(superAdminService.student(studentId));
    }

    @GetMapping("/students/summary")
    public ApiResponse<StudentSummaryResponse> studentSummary() {
        return ApiResponse.ok(superAdminService.studentSummary());
    }

    @PostMapping("/students")
    public ApiResponse<UserResponse> createStudent(@Valid @RequestBody StudentCreateRequest request) {
        return ApiResponse.ok(superAdminService.createStudent(request), "Student created");
    }

    @PutMapping("/students/{studentId}")
    public ApiResponse<UserResponse> updateStudent(@PathVariable Long studentId,
                                                   @Valid @RequestBody StudentUpdateRequest request) {
        return ApiResponse.ok(superAdminService.updateStudent(studentId, request), "Student updated");
    }

    @PatchMapping("/students/{studentId}/category")
    public ApiResponse<UserResponse> updateStudentCategory(
            @PathVariable Long studentId,
            @Valid @RequestBody StudentCategoryUpdateRequest request) {
        return ApiResponse.ok(superAdminService.updateStudentCategory(studentId, request),
                "Student category updated");
    }

    @PatchMapping("/students/{studentId}/status")
    public ApiResponse<UserResponse> updateStudentStatus(
            @PathVariable Long studentId,
            @Valid @RequestBody UserStatusRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(superAdminService.updateStudentStatus(
                studentId, request.accountStatus(), auth), "Student status updated");
    }

    @DeleteMapping("/students/{studentId}")
    public ApiResponse<Void> deleteStudent(@PathVariable Long studentId,
                                           @AuthenticationPrincipal AuthUser auth) {
        superAdminService.deleteStudent(studentId, auth);
        return ApiResponse.ok(null, "Student deactivated; complaint history retained");
    }

    @PostMapping(value = "/students/import/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<StudentImportValidationResponse> validateStudentImport(
            @RequestParam("file") MultipartFile file) throws java.io.IOException {
        return ApiResponse.ok(spreadsheetImportService.validate(file),
                "Student spreadsheet validated");
    }

    @PostMapping(value = "/students/import/confirm", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<StudentImportConfirmResponse> confirmStudentImport(
            @RequestParam("file") MultipartFile file) throws java.io.IOException {
        return ApiResponse.ok(spreadsheetImportService.confirm(file),
                "Student spreadsheet import completed");
    }

    @GetMapping("/students/import/{batchId}/errors")
    public ResponseEntity<String> studentImportErrors(@PathVariable String batchId) {
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"import-" + batchId + "-errors.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(spreadsheetImportService.failedRowsCsv(batchId));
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

    @PutMapping("/departments/{departmentId}/default-admin")
    public ApiResponse<DepartmentResponse> setDefaultResponsibleAdmin(
            @PathVariable Long departmentId,
            @Valid @RequestBody DefaultResponsibleAdminRequest request,
            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(superAdminService.setDefaultResponsibleAdmin(
                departmentId, request.adminId(), auth), "Default responsible Admin updated");
    }

    @GetMapping("/departments/{departmentId}/default-admin")
    public ApiResponse<DepartmentResponse> getDefaultResponsibleAdmin(@PathVariable Long departmentId) {
        return ApiResponse.ok(superAdminService.department(departmentId));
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
