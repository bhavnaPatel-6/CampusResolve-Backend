package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.*;
import com.campusResolve.entity.*;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.*;
import com.campusResolve.security.AuthUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.LinkedHashSet;
import java.util.ArrayList;

@Service
public class SuperAdminService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final SlaRuleRepository slaRuleRepository;
    private final EscalationRuleRepository escalationRuleRepository;
    private final PasswordEncoder passwordEncoder;
    private final String studentInitialPassword;

    public SuperAdminService(UserRepository userRepository, DepartmentRepository departmentRepository,
                             CategoryRepository categoryRepository, LocationRepository locationRepository,
                             SlaRuleRepository slaRuleRepository, EscalationRuleRepository escalationRuleRepository,
                             PasswordEncoder passwordEncoder,
                             @Value("${app.student-initial-password:}") String studentInitialPassword) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.locationRepository = locationRepository;
        this.slaRuleRepository = slaRuleRepository;
        this.escalationRuleRepository = escalationRuleRepository;
        this.passwordEncoder = passwordEncoder;
        this.studentInitialPassword = studentInitialPassword;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> users() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw AppException.conflict("EMAIL_IN_USE", "An account with this email already exists");
        }
        Department department = request.departmentId() == null
                ? null : activeDepartment(request.departmentId());
        if (request.role() == Role.ADMIN && department == null) {
            throw AppException.badRequest("ADMIN_DEPARTMENT_REQUIRED",
                    "A department must be assigned to a new administrator");
        }
        if (request.role() == Role.ADMIN) {
            ensureDepartmentHasNoOtherHead(department, null);
        }
        Location campus = request.campusId() == null ? null : activeCampus(request.campusId());
        User user = new User(request.name().trim(), email,
                passwordEncoder.encode(request.password()), request.role());
        user.setDepartment(department);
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
        if (user.getRole() == Role.SUPER_ADMIN && request.role() != Role.SUPER_ADMIN
                && userRepository.countByRoleAndAccountStatus(Role.SUPER_ADMIN, AccountStatus.ACTIVE) <= 1) {
            throw AppException.conflict("LAST_SUPER_ADMIN", "At least one active super-admin must remain");
        }
        Department department = request.departmentId() == null
                ? null : activeDepartment(request.departmentId());
        if (request.role() == Role.ADMIN && department == null) {
            throw AppException.badRequest("ADMIN_DEPARTMENT_REQUIRED",
                    "A department must be assigned to an administrator");
        }
        if (request.role() == Role.ADMIN) {
            ensureDepartmentHasNoOtherHead(department, userId);
        }
        user.setRole(request.role());
        user.setDepartment(department);
        return UserResponse.from(user);
    }

    private void ensureDepartmentHasNoOtherHead(Department department, Long exceptUserId) {
        boolean anotherHeadExists = userRepository.findByDepartmentIdAndRoleAndAccountStatus(
                        department.getId(), Role.ADMIN, AccountStatus.ACTIVE)
                .stream()
                .anyMatch(user -> !Objects.equals(user.getId(), exceptUserId));
        if (anotherHeadExists) {
            throw AppException.conflict("DEPARTMENT_HEAD_EXISTS",
                    "This department already has an active Admin/HOD");
        }
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> departments() {
        return departmentRepository.findByActiveTrue().stream().map(DepartmentResponse::from).toList();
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
}
