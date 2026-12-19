package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.*;
import com.campusResolve.entity.*;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.StudentCategory;
import com.campusResolve.repository.*;
import com.campusResolve.security.AuthUser;
import com.campusResolve.enums.ComplaintStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

@Service
public class SuperAdminService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final SlaRuleRepository slaRuleRepository;
    private final EscalationRuleRepository escalationRuleRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintStatusHistoryRepository complaintHistoryRepository;
    private final UserAuditLogRepository userAuditLogRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final String studentInitialPassword;

    public SuperAdminService(UserRepository userRepository, DepartmentRepository departmentRepository,
                             CategoryRepository categoryRepository, LocationRepository locationRepository,
                             SlaRuleRepository slaRuleRepository, EscalationRuleRepository escalationRuleRepository,
                             ComplaintRepository complaintRepository,
                             ComplaintStatusHistoryRepository complaintHistoryRepository,
                             UserAuditLogRepository userAuditLogRepository,
                             RefreshTokenRepository refreshTokenRepository,
                             PasswordEncoder passwordEncoder,
                             @Value("${app.student-initial-password:}") String studentInitialPassword) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.locationRepository = locationRepository;
        this.slaRuleRepository = slaRuleRepository;
        this.escalationRuleRepository = escalationRuleRepository;
        this.complaintRepository = complaintRepository;
        this.complaintHistoryRepository = complaintHistoryRepository;
        this.userAuditLogRepository = userAuditLogRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.studentInitialPassword = studentInitialPassword;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> users(String search, Role role, AccountStatus status,
                                    Long departmentId, Long campusId) {
        String query = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        return userRepository.findAll().stream()
                .filter(user -> role == null || user.getRole() == role)
                .filter(user -> status == null || user.getAccountStatus() == status)
                .filter(user -> departmentId == null || user.hasAllDepartments()
                        || user.getDepartment() != null
                        && user.getDepartment().getId().equals(departmentId)
                        || user.getAssignedDepartments().stream()
                        .anyMatch(department -> department.getId().equals(departmentId)))
                .filter(user -> campusId == null || user.getCampus() != null
                        && user.getCampus().getId().equals(campusId))
                .filter(user -> query == null || query.isBlank()
                        || user.getName().toLowerCase(Locale.ROOT).contains(query)
                        || user.getEmail().toLowerCase(Locale.ROOT).contains(query)
                        || String.valueOf(user.getId()).equals(query))
                .map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> usersByRole(Role role) {
        return userRepository.findAll().stream().filter(user -> user.getRole() == role)
                .map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> students(String search, AccountStatus status, Long campusId,
                                                Long departmentId, String academicYear,
                                                StudentCategory studentCategory, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw AppException.badRequest("INVALID_PAGE",
                    "Page must be non-negative and size must be between 1 and 100");
        }
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        String normalizedYear = academicYear == null || academicYear.isBlank()
                ? null : academicYear.trim();
        Page<User> students = userRepository.searchStudents(status, campusId, departmentId,
                normalizedYear, studentCategory, normalizedSearch,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id")));
        return PageResponse.from(students, UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse student(Long studentId) {
        User user = findUser(studentId);
        if (user.getRole() != Role.USER) {
            throw AppException.notFound("STUDENT_NOT_FOUND", "Student was not found");
        }
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse createStudent(StudentCreateRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw AppException.conflict("EMAIL_IN_USE", "A student account with this email already exists");
        }
        if (userRepository.existsByCollegeId(request.rollNumber().trim())) {
            throw AppException.conflict("ROLL_NUMBER_IN_USE", "A student with this roll number already exists");
        }
        if (studentInitialPassword == null || studentInitialPassword.length() < 12
                || studentInitialPassword.length() > 72) {
            throw new IllegalStateException(
                    "STUDENT_INITIAL_PASSWORD must be configured with 12 to 72 characters");
        }
        Location campus = request.campusId() == null ? null : activeCampus(request.campusId());
        Department department = request.departmentId() == null
                ? null : activeDepartment(request.departmentId());
        User user = new User(request.name().trim(), email,
                passwordEncoder.encode(studentInitialPassword), Role.USER);
        user.setCollegeId(request.rollNumber().trim());
        user.setMobileNumber(blankToNull(request.mobileNumber()));
        user.setBranch(blankToNull(request.branch()));
        user.setYearOfStudy(blankToNull(request.yearOfStudy()));
        user.setCampus(campus);
        user.setDepartment(department);
        user.setStudentCategory(request.studentCategory());
        user.setEmailVerified(true);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateStudent(Long studentId, StudentUpdateRequest request) {
        User user = userRepository.findById(studentId)
                .orElseThrow(() -> AppException.notFound("STUDENT_NOT_FOUND", "Student was not found"));
        if (user.getRole() != Role.USER) {
            throw AppException.badRequest("NOT_STUDENT", "The selected account is not a student");
        }
        if (request.email() != null) {
            String email = request.email().trim().toLowerCase(Locale.ROOT);
            if (email.isBlank()) {
                throw AppException.badRequest("INVALID_EMAIL", "Email cannot be blank");
            }
            if (!email.equals(user.getEmail()) && userRepository.existsByEmail(email)) {
                throw AppException.conflict("EMAIL_IN_USE", "A student account with this email already exists");
            }
            user.setEmail(email);
        }
        if (request.rollNumber() != null) {
            String rollNumber = request.rollNumber().trim();
            if (rollNumber.isBlank()) {
                throw AppException.badRequest("INVALID_ROLL_NUMBER", "Enrollment number cannot be blank");
            }
            if (!Objects.equals(user.getCollegeId(), rollNumber)
                    && userRepository.existsByCollegeId(rollNumber)) {
                throw AppException.conflict("ROLL_NUMBER_IN_USE",
                        "A student with this roll number already exists");
            }
            user.setCollegeId(rollNumber);
        }
        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw AppException.badRequest("INVALID_NAME", "Name cannot be blank");
            }
            user.setName(request.name().trim());
        }
        if (request.mobileNumber() != null) user.setMobileNumber(blankToNull(request.mobileNumber()));
        if (request.branch() != null) {
            if (request.branch().isBlank()) {
                throw AppException.badRequest("INVALID_DEGREE_BRANCH", "Degree and branch cannot be blank");
            }
            user.setBranch(request.branch().trim());
        }
        if (request.yearOfStudy() != null) {
            if (request.yearOfStudy().isBlank()) {
                throw AppException.badRequest("INVALID_ACADEMIC_YEAR", "Academic year cannot be blank");
            }
            user.setYearOfStudy(request.yearOfStudy().trim());
        }
        if (request.campusId() != null) user.setCampus(activeCampus(request.campusId()));
        if (request.departmentId() != null) user.setDepartment(activeDepartment(request.departmentId()));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateStudentStatus(Long studentId, AccountStatus status, AuthUser actor) {
        User student = findUser(studentId);
        if (student.getRole() != Role.USER) {
            throw AppException.notFound("STUDENT_NOT_FOUND", "Student was not found");
        }
        return updateUserStatus(studentId, status, actor);
    }

    @Transactional
    public void deleteStudent(Long studentId, AuthUser actor) {
        User student = findUser(studentId);
        if (student.getRole() != Role.USER) {
            throw AppException.notFound("STUDENT_NOT_FOUND", "Student was not found");
        }
        deleteUser(studentId, actor);
    }

    @Transactional
    public UserResponse updateStudentCategory(Long studentId, StudentCategoryUpdateRequest request) {
        User user = userRepository.findById(studentId)
                .orElseThrow(() -> AppException.notFound("STUDENT_NOT_FOUND", "Student was not found"));
        if (user.getRole() != Role.USER) {
            throw AppException.badRequest("NOT_STUDENT", "The selected account is not a student");
        }
        user.setStudentCategory(request.studentCategory());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public StudentSummaryResponse studentSummary() {
        long total = userRepository.countByRole(Role.USER);
        long day = userRepository.countByRoleAndStudentCategory(Role.USER, StudentCategory.DAY_SCHOLAR);
        long hosteler = userRepository.countByRoleAndStudentCategory(Role.USER, StudentCategory.HOSTELER);
        return new StudentSummaryResponse(total, day, hosteler);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw AppException.conflict("EMAIL_IN_USE", "An account with this email already exists");
        }
        Department department = request.departmentId() == null
                ? null : activeDepartment(request.departmentId());
        Location campus = request.campusId() == null ? null : activeCampus(request.campusId());
        boolean allDepartments = Boolean.TRUE.equals(request.allDepartments());
        if (allDepartments && department != null) {
            throw AppException.badRequest("AMBIGUOUS_DEPARTMENT_ACCESS",
                    "Choose all departments or selected departments, not both");
        }
        validateDepartmentAccess(request.role(), allDepartments, request.departmentIds());
        User user = new User(request.name().trim(), email,
                passwordEncoder.encode(request.password()), request.role());
        user.setDepartment(department);
        user.setAssignedDepartments(resolveAssignedDepartments(request.departmentIds(), department));
        user.setAllDepartments(allDepartments);
        user.setCampus(campus);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public BulkStudentImportResponse importStudentEmails(BulkStudentImportRequest request) {
        Location campus = request.campusId() == null ? null : activeCampus(request.campusId());
        Department department = request.departmentId() == null
                ? null : activeDepartment(request.departmentId());
        LinkedHashSet<String> uniqueEmails = new LinkedHashSet<>();
        request.emails().stream()
                .map(email -> email.trim().toLowerCase(Locale.ROOT))
                .forEach(uniqueEmails::add);

        List<String> emailsToCreate = new ArrayList<>();
        List<User> pendingStudents = new ArrayList<>();
        int alreadyRegistered = request.emails().size() - uniqueEmails.size();
        for (String email : uniqueEmails) {
            User existing = userRepository.findByEmail(email).orElse(null);
            if (existing == null) {
                emailsToCreate.add(email);
            } else if (existing.getRole() == Role.USER && !existing.isEmailVerified()) {
                pendingStudents.add(existing);
            } else {
                alreadyRegistered++;
            }
        }

        if ((!emailsToCreate.isEmpty() || !pendingStudents.isEmpty())
                && (studentInitialPassword == null || studentInitialPassword.length() < 12
                || studentInitialPassword.length() > 72)) {
            throw new IllegalStateException(
                    "STUDENT_INITIAL_PASSWORD must be configured with 12 to 72 characters before importing students");
        }

        List<User> newUsers = new ArrayList<>();
        for (String email : emailsToCreate) {
            User user = new User(displayNameFromEmail(email), email,
                    passwordEncoder.encode(studentInitialPassword), Role.USER);
            user.setCampus(campus);
            user.setDepartment(department);
            user.setEmailVerified(true);
            newUsers.add(user);
        }
        for (User user : pendingStudents) {
            user.setPasswordHash(passwordEncoder.encode(studentInitialPassword));
            if (campus != null) {
                user.setCampus(campus);
            }
            if (department != null) {
                user.setDepartment(department);
            }
            user.setEmailVerified(true);
        }
        userRepository.saveAll(newUsers);
        userRepository.saveAll(pendingStudents);
        return new BulkStudentImportResponse(newUsers.size() + pendingStudents.size(), alreadyRegistered);
    }

    @Transactional
    public UserResponse updateUserRole(Long userId, RoleUpdateRequest request, AuthUser actor) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "User was not found"));
        if (Objects.equals(actor.id(), userId) && request.role() != Role.SUPER_ADMIN) {
            throw AppException.conflict("CANNOT_CHANGE_OWN_ROLE", "You cannot remove your own super-admin role");
        }
        if (user.getRole() == Role.SUPER_ADMIN && user.getAccountStatus() == AccountStatus.ACTIVE
                && request.role() != Role.SUPER_ADMIN
                && userRepository.findByRoleAndAccountStatusForUpdate(
                Role.SUPER_ADMIN, AccountStatus.ACTIVE).size() <= 1) {
            throw AppException.conflict("LAST_SUPER_ADMIN", "At least one active super-admin must remain");
        }
        if (request.role() != Role.ADMIN && departmentRepository.findByActiveTrue().stream()
                .anyMatch(department -> department.getDefaultResponsibleAdmin() != null
                        && department.getDefaultResponsibleAdmin().getId().equals(userId))) {
            throw AppException.conflict("DEFAULT_ADMIN_REQUIRED",
                    "Assign a different default responsible Admin before changing this account's role");
        }
        Department department = request.departmentId() == null
                ? null : activeDepartment(request.departmentId());
        boolean allDepartments = Boolean.TRUE.equals(request.allDepartments());
        if (allDepartments && department != null) {
            throw AppException.badRequest("AMBIGUOUS_DEPARTMENT_ACCESS",
                    "Choose all departments or selected departments, not both");
        }
        validateDepartmentAccess(request.role(), allDepartments, request.departmentIds());
        user.setRole(request.role());
        user.setDepartment(department);
        user.setAssignedDepartments(resolveAssignedDepartments(request.departmentIds(), department));
        user.setAllDepartments(allDepartments);
        userAuditLogRepository.save(new UserAuditLog(findUser(actor.id()), user, "USER_ROLE_UPDATED",
                "Role and department access updated"));
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse updateUser(Long userId, UserUpdateRequest request, AuthUser actor) {
        User user = findUser(userId);
        if (user.getAccountStatus() == AccountStatus.DISABLED) {
            throw AppException.conflict("USER_DISABLED", "A disabled account cannot be edited");
        }
        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw AppException.badRequest("INVALID_NAME", "Name cannot be blank");
            }
            user.setName(request.name().trim());
        }
        if (request.email() != null) {
            if (request.email().isBlank()) {
                throw AppException.badRequest("INVALID_EMAIL", "Email cannot be blank");
            }
            String email = request.email().trim().toLowerCase(Locale.ROOT);
            if (!email.equals(user.getEmail()) && userRepository.existsByEmail(email)) {
                throw AppException.conflict("EMAIL_IN_USE", "An account with this email already exists");
            }
            user.setEmail(email);
        }
        if (request.campusId() != null) user.setCampus(activeCampus(request.campusId()));
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPERVISOR) {
            if (request.departmentId() != null || request.departmentIds() != null
                    || request.allDepartments() != null) {
                boolean allDepartments = Boolean.TRUE.equals(request.allDepartments());
                Department department = request.departmentId() == null
                        ? null : activeDepartment(request.departmentId());
                if (allDepartments && department != null) {
                    throw AppException.badRequest("AMBIGUOUS_DEPARTMENT_ACCESS",
                            "Choose all departments or selected departments, not both");
                }
                validateDepartmentAccess(user.getRole(), allDepartments, request.departmentIds());
                Set<Department> departments = resolveAssignedDepartments(request.departmentIds(), department);
                ensureDefaultDepartmentAssignmentsRemainValid(user, departments, allDepartments);
                user.setDepartment(department);
                user.setAssignedDepartments(departments);
                user.setAllDepartments(allDepartments);
            }
        } else if (request.departmentId() != null || request.departmentIds() != null
                || Boolean.TRUE.equals(request.allDepartments())) {
            throw AppException.badRequest("DEPARTMENT_ACCESS_NOT_SUPPORTED",
                    "Department assignments are supported only for Admin and Supervisor accounts");
        }
        userAuditLogRepository.save(new UserAuditLog(findUser(actor.id()), user, "USER_UPDATED",
                "User profile and access details updated"));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserStatus(Long userId, AccountStatus status, AuthUser actor) {
        User user = findUser(userId);
        validateStatusChange(user, status, actor);
        AccountStatus oldStatus = user.getAccountStatus();
        if (oldStatus != status && status != AccountStatus.ACTIVE) {
            deactivateUser(user, status, actor, "USER_STATUS_CHANGED");
        } else if (oldStatus != status) {
            user.setAccountStatus(status);
            userAuditLogRepository.save(new UserAuditLog(findUser(actor.id()), user,
                    "USER_STATUS_CHANGED", oldStatus + " -> " + status));
        }
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long userId, AuthUser actor) {
        User user = findUser(userId);
        validateStatusChange(user, AccountStatus.DISABLED, actor);
        deactivateUser(user, AccountStatus.DISABLED, actor, "USER_SOFT_DELETED");
        userRepository.save(user);
    }

    private void validateStatusChange(User user, AccountStatus status, AuthUser actor) {
        if (Objects.equals(actor.id(), user.getId()) && status != AccountStatus.ACTIVE) {
            throw AppException.conflict("CANNOT_DISABLE_SELF", "You cannot deactivate or delete your own account");
        }
        if (user.getRole() == Role.SUPER_ADMIN && user.getAccountStatus() == AccountStatus.ACTIVE
                && status != AccountStatus.ACTIVE
                && userRepository.findByRoleAndAccountStatusForUpdate(
                Role.SUPER_ADMIN, AccountStatus.ACTIVE).size() <= 1) {
            throw AppException.conflict("LAST_SUPER_ADMIN", "At least one active super-admin must remain");
        }
    }

    private void deactivateUser(User user, AccountStatus status, AuthUser actor, String auditAction) {
        user.setAccountStatus(status);
        refreshTokenRepository.revokeAllForUser(user.getId(), java.time.Instant.now());
        for (Department department : departmentRepository.findByActiveTrue()) {
            if (department.getDefaultResponsibleAdmin() != null
                    && department.getDefaultResponsibleAdmin().getId().equals(user.getId())) {
                department.setDefaultResponsibleAdmin(null);
            }
        }
        List<Complaint> assigned = complaintRepository.findByAssignedSupervisorId(
                user.getId());
        Set<ComplaintStatus> terminalStatuses = Set.of(
                ComplaintStatus.RESOLVED,
                ComplaintStatus.CLOSED,
                ComplaintStatus.CANCELLED,
                ComplaintStatus.REJECTED);
        for (Complaint complaint : assigned) {
            if (terminalStatuses.contains(complaint.getStatus())) {
                continue;
            }
            complaint.setAssignedSupervisor(null);
            complaintHistoryRepository.save(new ComplaintStatusHistory(complaint, complaint.getStatus(),
                    complaint.getStatus(), findUser(actor.id()),
                    "Assignee deactivated; complaint returned to the unassigned queue"));
        }
        userAuditLogRepository.save(new UserAuditLog(findUser(actor.id()), user, auditAction,
                "Current complaint assignments cleared; account deactivated and history retained"));
    }

    @Transactional(readOnly = true)
    public AdminDepartmentAssignmentResponse adminDepartments(Long adminId) {
        User admin = findUser(adminId);
        requireAdmin(admin);
        List<Long> departmentIds = new ArrayList<>();
        if (admin.hasAllDepartments()) {
            for (Department department : departmentRepository.findByActiveTrue()) {
                if (department != null) departmentIds.add(department.getId());
            }
        } else {
            for (Department department : effectiveDepartments(admin)) {
                if (department != null) departmentIds.add(department.getId());
            }
        }
        return new AdminDepartmentAssignmentResponse(adminId, admin.hasAllDepartments(), departmentIds);
    }

    @Transactional
    public AdminDepartmentAssignmentResponse updateAdminDepartments(
            Long adminId, AdminDepartmentAssignmentRequest request, AuthUser actor) {
        User admin = findUser(adminId);
        requireAdmin(admin);
        boolean allDepartments = Boolean.TRUE.equals(request.allDepartments());
        validateDepartmentAccess(Role.ADMIN, allDepartments, request.departmentIds());
        Set<Department> departments = resolveAssignedDepartments(request.departmentIds(), null);
        ensureDefaultDepartmentAssignmentsRemainValid(admin, departments, allDepartments);
        admin.setDepartment(null);
        admin.setAssignedDepartments(departments);
        admin.setAllDepartments(allDepartments);
        userRepository.save(admin);
        userAuditLogRepository.save(new UserAuditLog(findUser(actor.id()), admin,
                "ADMIN_DEPARTMENTS_UPDATED", allDepartments
                ? "Admin granted access to all active departments"
                : "Admin department assignments updated"));
        return adminDepartments(adminId);
    }

    @Transactional
    public DepartmentResponse setDefaultResponsibleAdmin(Long departmentId, Long adminId, AuthUser actor) {
        Department department = activeDepartment(departmentId);
        User admin = findUser(adminId);
        requireAdmin(admin);
        if (admin.getAccountStatus() != AccountStatus.ACTIVE
                || (!admin.hasAllDepartments() && effectiveDepartments(admin).stream()
                .noneMatch(assigned -> assigned.getId().equals(departmentId)))) {
            throw AppException.badRequest("ADMIN_NOT_ASSIGNED_TO_DEPARTMENT",
                    "The selected active Admin must have access to this department");
        }
        department.setDefaultResponsibleAdmin(admin);
        userAuditLogRepository.save(new UserAuditLog(findUser(actor.id()), admin,
                "DEFAULT_DEPARTMENT_ADMIN_SET", "Department " + departmentId + " default responsible Admin set"));
        return DepartmentResponse.from(department);
    }

    private void requireAdmin(User user) {
        if (user.getRole() != Role.ADMIN) {
            throw AppException.badRequest("NOT_ADMIN", "The selected account is not an Admin");
        }
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "User was not found"));
    }

    private Set<Department> effectiveDepartments(User user) {
        Set<Department> result = new HashSet<>(user.getAssignedDepartments());
        if (user.getDepartment() != null) result.add(user.getDepartment());
        return result;
    }

    private void ensureDefaultDepartmentAssignmentsRemainValid(User user, Set<Department> departments,
                                                               boolean allDepartments) {
        for (Department department : departmentRepository.findByActiveTrue()) {
            if (department.getDefaultResponsibleAdmin() != null
                    && department.getDefaultResponsibleAdmin().getId().equals(user.getId())
                    && !allDepartments
                    && departments.stream().noneMatch(assigned -> assigned.getId().equals(department.getId()))) {
                throw AppException.conflict("DEFAULT_ADMIN_ASSIGNMENT_REQUIRED",
                        "Remove this Admin as the department's default responsible Admin before changing access");
            }
        }
    }

    private void validateDepartmentAccess(Role role, boolean allDepartments, List<Long> departmentIds) {
        if (allDepartments && role != Role.ADMIN) {
            throw AppException.badRequest("INVALID_ALL_DEPARTMENTS_ACCESS",
                    "Only Admin accounts may be assigned access to all departments");
        }
        if (allDepartments && departmentIds != null && !departmentIds.isEmpty()) {
            throw AppException.badRequest("AMBIGUOUS_DEPARTMENT_ACCESS",
                    "Choose all departments or selected departments, not both");
        }
    }

    private Set<Department> resolveAssignedDepartments(List<Long> departmentIds, Department fallback) {
        Set<Department> departments = new HashSet<>();
        if (departmentIds != null) for (Long departmentId : departmentIds) {
            if (departmentId != null) {
                departments.add(activeDepartment(departmentId));
            }
        }
        if (departmentIds != null && departments.size() != departmentIds.size()) {
            throw AppException.badRequest("INVALID_ASSIGNED_DEPARTMENTS",
                    "Assigned department IDs must be valid and unique");
        }
        if (departments.isEmpty() && fallback != null) departments.add(fallback);
        return departments;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> departments() {
        return departmentRepository.findByActiveTrue().stream().map(DepartmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse department(Long id) {
        return DepartmentResponse.from(activeDepartment(id));
    }

    @Transactional
    public DepartmentResponse createDepartment(DepartmentRequest request) {
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (departmentRepository.findByCode(code).isPresent()
                || departmentRepository.findByActiveTrue().stream().anyMatch(d -> d.getName().equalsIgnoreCase(name))) {
            throw AppException.conflict("DEPARTMENT_EXISTS", "Department name or code already exists");
        }
        return DepartmentResponse.from(departmentRepository.save(
                new Department(name, code, request.restricted())));
    }

    @Transactional
    public DepartmentResponse updateDepartment(Long id, DepartmentRequest request) {
        Department department = findDepartment(id);
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (departmentRepository.existsByCodeAndIdNot(code, id)
                || departmentRepository.existsByNameAndIdNot(name, id)) {
            throw AppException.conflict("DEPARTMENT_EXISTS", "Department name or code already exists");
        }
        department.update(name, code, request.restricted());
        return DepartmentResponse.from(department);
    }

    @Transactional
    public void deleteDepartment(Long id) {
        findDepartment(id).setActive(false);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        return categoryRepository.findByActiveTrue().stream().map(CategoryResponse::from).toList();
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        Department department = activeDepartment(request.departmentId());
        return CategoryResponse.from(categoryRepository.save(new Category(
                request.name().trim(), department, request.defaultPriority(),
                request.forceCritical(), request.restricted())));
    }

    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = activeCategory(id);
        Department department = activeDepartment(request.departmentId());
        category.update(request.name().trim(), department, request.defaultPriority(),
                request.forceCritical(), request.restricted());
        return CategoryResponse.from(category);
    }

    @Transactional
    public void deleteCategory(Long id) {
        activeCategory(id).setActive(false);
    }

    @Transactional(readOnly = true)
    public List<LocationResponse> locations() {
        return locationRepository.findAll().stream()
                .filter(location -> location.isActive()).map(LocationResponse::from).toList();
    }

    @Transactional
    public LocationResponse createLocation(LocationRequest request) {
        Location parent = request.parentId() == null ? null : activeLocation(request.parentId());
        if (request.type() == com.campusResolve.enums.LocationType.CAMPUS && parent != null) {
            throw AppException.badRequest("INVALID_LOCATION_PARENT", "A campus cannot have a parent location");
        }
        return LocationResponse.from(locationRepository.save(
                new Location(request.name().trim(), request.type(), parent)));
    }

    @Transactional
    public LocationResponse updateLocation(Long id, LocationRequest request) {
        Location location = activeLocation(id);
        Location parent = request.parentId() == null ? null : activeLocation(request.parentId());
        if (parent != null) {
            Location ancestor = parent;
            while (ancestor != null) {
                if (ancestor.getId().equals(id)) {
                    throw AppException.badRequest("LOCATION_CYCLE", "A location cannot be its own ancestor");
                }
                ancestor = ancestor.getParent();
            }
        }
        if (request.type() == com.campusResolve.enums.LocationType.CAMPUS && parent != null) {
            throw AppException.badRequest("INVALID_LOCATION_PARENT", "A campus cannot have a parent location");
        }
        location.update(request.name().trim(), request.type(), parent);
        return LocationResponse.from(location);
    }

    @Transactional
    public void deleteLocation(Long id) {
        activeLocation(id).setActive(false);
    }

    @Transactional(readOnly = true)
    public List<SlaRuleResponse> slaRules() {
        return slaRuleRepository.findAll().stream().map(SlaRuleResponse::from).toList();
    }

    @Transactional
    public SlaRuleResponse updateSlaRule(Priority priority, SlaRuleRequest request) {
        SlaRule rule = slaRuleRepository.findByPriority(priority).orElseGet(
                () -> new SlaRule(priority, request.responseMinutes(), request.resolutionMinutes()));
        rule.update(request.responseMinutes(), request.resolutionMinutes());
        return SlaRuleResponse.from(slaRuleRepository.save(rule));
    }

    @Transactional(readOnly = true)
    public List<EscalationRuleResponse> escalationRules() {
        return escalationRuleRepository.findAllByOrderByFromPriorityAsc().stream()
                .map(EscalationRuleResponse::from).toList();
    }

    @Transactional
    public EscalationRuleResponse updateEscalationRule(Priority from, EscalationRuleRequest request) {
        if (request.targetPriority().ordinal() > from.ordinal()) {
            throw AppException.badRequest("INVALID_ESCALATION",
                    "An escalation target cannot be less urgent than the source priority");
        }
        EscalationRule rule = escalationRuleRepository.findByFromPriority(from)
                .orElseGet(() -> new EscalationRule(from, request.targetPriority()));
        rule.updateTarget(request.targetPriority());
        if (request.active() != null) {
            rule.setActive(request.active());
        }
        return EscalationRuleResponse.from(escalationRuleRepository.save(rule));
    }

    private Department activeDepartment(Long id) {
        return findDepartment(id);
    }

    private Department findDepartment(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> AppException.notFound("DEPARTMENT_NOT_FOUND", "Department was not found"));
        if (!department.isActive()) {
            throw AppException.notFound("DEPARTMENT_NOT_FOUND", "Department was not found");
        }
        return department;
    }

    private Location activeLocation(Long id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> AppException.notFound("LOCATION_NOT_FOUND", "Location was not found"));
        if (!location.isActive()) {
            throw AppException.notFound("LOCATION_NOT_FOUND", "Location was not found");
        }
        return location;
    }

    private Category activeCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> AppException.notFound("CATEGORY_NOT_FOUND", "Category was not found"));
        if (!category.isActive()) {
            throw AppException.notFound("CATEGORY_NOT_FOUND", "Category was not found");
        }
        return category;
    }

    private Location activeCampus(Long id) {
        Location campus = activeLocation(id);
        if (campus.getType() != com.campusResolve.enums.LocationType.CAMPUS) {
            throw AppException.badRequest("INVALID_CAMPUS", "The selected location is not a campus");
        }
        return campus;
    }

    private String displayNameFromEmail(String email) {
        String localPart = email.substring(0, email.indexOf('@'))
                .replaceAll("[._+-]+", " ")
                .trim();
        if (localPart.isBlank()) {
            return "Student";
        }
        return localPart.length() <= 120 ? localPart : localPart.substring(0, 120);
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
