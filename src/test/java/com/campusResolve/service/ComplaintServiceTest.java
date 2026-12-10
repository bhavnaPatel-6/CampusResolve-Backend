package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.CreateComplaintRequest;
import com.campusResolve.dto.PageResponse;
import com.campusResolve.entity.Category;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.entity.SlaRule;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.ComplaintReviewDecision;
import com.campusResolve.enums.ComplaintRoutingType;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.CampusHolidayRepository;
import com.campusResolve.repository.ComplaintAttachmentRepository;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.SlaRuleRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ComplaintServiceTest {

    private ComplaintRepository complaintRepository;
    private ComplaintAttachmentRepository attachmentRepository;
    private UserRepository userRepository;
    private CategoryRepository categoryRepository;
    private SlaRuleRepository slaRuleRepository;
    private ComplaintStatusHistoryRepository historyRepository;
    private ComplaintService complaintService;

    @BeforeEach
    void setUp() {
        complaintRepository = mock(ComplaintRepository.class);
        attachmentRepository = mock(ComplaintAttachmentRepository.class);
        historyRepository = mock(ComplaintStatusHistoryRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        LocationRepository locationRepository = mock(LocationRepository.class);
        userRepository = mock(UserRepository.class);
        slaRuleRepository = mock(SlaRuleRepository.class);
        CampusHolidayRepository holidays = mock(CampusHolidayRepository.class);
        when(holidays.findByDateBetweenOrderByDateAsc(any(), any())).thenReturn(List.of());
        complaintService = new ComplaintService(complaintRepository, attachmentRepository,
                new BusinessHoursService(holidays), mock(ComplaintChecklistService.class),
                historyRepository, categoryRepository, locationRepository, userRepository, slaRuleRepository);
    }

    @Test
    void normalAdminCannotViewDepartmentHodComplaint() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        Complaint hodComplaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        hodComplaint.setRoutingType(ComplaintRoutingType.DEPARTMENT_HOD);
        when(complaintRepository.findById(4L)).thenReturn(Optional.of(hodComplaint));
        when(userRepository.findById(7L)).thenReturn(Optional.of(
                new User("Normal Admin", "admin@example.test", "hash", Role.ADMIN)));

        assertThrows(AppException.class, () -> complaintService.findViewable(
                4L, new AuthUser(7L, "admin@example.test", Role.ADMIN)));

        Complaint generalComplaint = new Complaint("General", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        generalComplaint.setRoutingType(ComplaintRoutingType.SUPERVISOR);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(generalComplaint));
        assertNotNull(complaintService.findViewable(
                5L, new AuthUser(7L, "admin@example.test", Role.ADMIN)));
    }

    @Test
    void departmentHodCanViewOwnHodAndGeneralComplaints() {
        Department csDepartment = department();
        Category csCategory = new Category("CS issue", csDepartment, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        User hod = new User("CS HOD", "cs-hod@example.test", "hash", Role.ADMIN);
        hod.setDepartment(csDepartment);
        when(userRepository.findById(8L)).thenReturn(Optional.of(hod));

        Complaint ownHodComplaint = new Complaint("CS complaint", "Description", csCategory,
                csDepartment, null, Priority.MEDIUM, owner,
                Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        ownHodComplaint.setRoutingType(ComplaintRoutingType.DEPARTMENT_HOD);
        when(complaintRepository.findById(4L)).thenReturn(Optional.of(ownHodComplaint));
        assertNotNull(complaintService.findViewable(
                4L, new AuthUser(8L, "cs-hod@example.test", Role.ADMIN)));

        Complaint generalComplaint = new Complaint("General complaint", "Description", csCategory,
                csDepartment, null, Priority.MEDIUM, owner,
                Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        generalComplaint.setRoutingType(ComplaintRoutingType.SUPERVISOR);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(generalComplaint));
        assertNotNull(complaintService.findViewable(
                5L, new AuthUser(8L, "cs-hod@example.test", Role.ADMIN)));
    }

    @Test
    void createsStandardComplaintAndAssignsAvailableSupervisor() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        User supervisor = new User("Supervisor", "supervisor@example.test", "hash", Role.SUPERVISOR);
        supervisor.setDepartment(department);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(userRepository.findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE))
                .thenReturn(List.of(supervisor));
        when(slaRuleRepository.findByPriority(Priority.MEDIUM))
                .thenReturn(Optional.of(new SlaRule(Priority.MEDIUM, 60, 480)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null, null, null, null, null), 1L);

        assertEquals(ComplaintStatus.ASSIGNED, response.status());
        assertEquals("Supervisor", response.assigneeName());
        assertEquals(Role.SUPERVISOR, response.assigneeRole());
        assertEquals(ComplaintRoutingType.SUPERVISOR, response.routingType());
    }

    @Test
    void sharedInfrastructureComplaintsRouteOnlyToGeneralSupervisor() {
        Department department = mock(Department.class);
        when(department.getId()).thenReturn(99L);
        when(department.getName()).thenReturn("Water and Plumbing");
        when(department.isRestricted()).thenReturn(false);
        Category category = new Category("Water issue", department, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        User departmentSupervisor = mock(User.class);
        when(departmentSupervisor.getId()).thenReturn(2L);
        when(departmentSupervisor.getName()).thenReturn("Plumbing Supervisor");
        when(departmentSupervisor.getRole()).thenReturn(Role.SUPERVISOR);
        when(departmentSupervisor.getDepartment()).thenReturn(department);
        when(departmentSupervisor.getAssignedDepartments()).thenReturn(new java.util.HashSet<>());
        when(departmentSupervisor.isAvailableForAssignment()).thenReturn(true);
        User generalSupervisor = mock(User.class);
        when(generalSupervisor.getId()).thenReturn(3L);
        when(generalSupervisor.getName()).thenReturn("General Supervisor");
        when(generalSupervisor.getRole()).thenReturn(Role.SUPERVISOR);
        when(generalSupervisor.getDepartment()).thenReturn(null);
        java.util.Set<Department> generalDepartments = new java.util.HashSet<>();
        for (String name : List.of("Water and Plumbing", "Civil and Infrastructure",
                "Housekeeping and Sanitation", "Security and Campus Safety")) {
            Department assigned = name.equals("Water and Plumbing") ? department : mock(Department.class);
            when(assigned.getName()).thenReturn(name);
            generalDepartments.add(assigned);
        }
        when(generalSupervisor.getAssignedDepartments()).thenReturn(generalDepartments);
        when(generalSupervisor.isAvailableForAssignment()).thenReturn(true);

        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(userRepository.findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE))
                .thenReturn(List.of(departmentSupervisor, generalSupervisor));
        when(complaintRepository.countByAssignedSupervisorIdAndStatusNotIn(
                any(Long.class), anyCollection())).thenReturn(0L);
        when(slaRuleRepository.findByPriority(Priority.MEDIUM))
                .thenReturn(Optional.of(new SlaRule(Priority.MEDIUM, 60, 480)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null,
                        null, null, null, null), 1L);

        assertEquals(ComplaintStatus.ASSIGNED, response.status());
        assertEquals("General Supervisor", response.assigneeName());
        assertEquals(Role.SUPERVISOR, response.assigneeRole());
    }

    @Test
    void standardComplaintRemainsUnassignedWhenNoSupervisorIsAvailable() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(
                new User("Student", "student@example.test", "hash", Role.USER)));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(slaRuleRepository.findByPriority(Priority.MEDIUM))
                .thenReturn(Optional.of(new SlaRule(Priority.MEDIUM, 60, 480)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null, null, null, null, null), 1L);

        assertEquals(ComplaintStatus.SUBMITTED, response.status());
        assertNull(response.assigneeId());
    }

    @Test
    void hodRouteUsesSubmittersDepartmentRatherThanCategoryDepartment() {
        Department categoryDepartment = department();
        Department studentDepartment = mock(Department.class);
        when(studentDepartment.getId()).thenReturn(11L);
        when(studentDepartment.getName()).thenReturn("Computer Science");
        Category category = new Category("General issue", categoryDepartment, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        owner.setDepartment(studentDepartment);
        User departmentHead = new User("Department HOD", "hod@example.test", "hash", Role.ADMIN);
        departmentHead.setDepartment(studentDepartment);
        when(studentDepartment.getDefaultResponsibleAdmin()).thenReturn(departmentHead);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(userRepository.findByDepartmentIdAndRoleAndAccountStatus(
                11L, Role.ADMIN, AccountStatus.ACTIVE)).thenReturn(List.of(departmentHead));
        when(slaRuleRepository.findByPriority(Priority.MEDIUM))
                .thenReturn(Optional.of(new SlaRule(Priority.MEDIUM, 60, 480)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null,
                        null, null, null, null, false, ComplaintRoutingType.DEPARTMENT_HOD), 1L);

        assertEquals(ComplaintStatus.ASSIGNED, response.status());
        assertEquals("Department HOD", response.assigneeName());
        assertEquals(Role.ADMIN, response.assigneeRole());
        assertEquals(ComplaintRoutingType.DEPARTMENT_HOD, response.routingType());
        assertEquals(11L, response.departmentId());
    }

    @Test
    void hodRouteRejectsSubmitterWithoutDepartmentOrActiveDepartmentHead() {
        Department categoryDepartment = department();
        Category category = new Category("General issue", categoryDepartment, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        owner.setDepartment(categoryDepartment);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(userRepository.findByDepartmentIdAndRoleAndAccountStatus(
                categoryDepartment.getId(), Role.ADMIN, AccountStatus.ACTIVE)).thenReturn(List.of());

        AppException exception = assertThrows(AppException.class, () -> complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null,
                        null, null, null, null, false, ComplaintRoutingType.DEPARTMENT_HOD), 1L));

        assertEquals("DEPARTMENT_HOD_UNAVAILABLE", exception.getCode());
        verify(complaintRepository, never()).save(any(Complaint.class));
    }

    @Test
    void complaintSharingRequiresExplicitCreateOptIn() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(slaRuleRepository.findByPriority(Priority.MEDIUM))
                .thenReturn(Optional.of(new SlaRule(Priority.MEDIUM, 60, 480)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null,
                        null, null, null, null, true), 1L);

        assertTrue(response.shared());
    }

    @Test
    void fiveRecentAdminConfirmedMisuseCasesLowerNewComplaintPriorityAndExplainIt() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(complaintRepository.countConfirmedMisuseForUser(
                eq(1L), any(Instant.class), any(Instant.class))).thenReturn(5L);
        when(slaRuleRepository.findByPriority(Priority.LOW))
                .thenReturn(Optional.of(new SlaRule(Priority.LOW, 120, 1440)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null, null, null, null, null), 1L);

        assertEquals(Priority.LOW, response.priority());
        ArgumentCaptor<ComplaintStatusHistory> history = ArgumentCaptor.forClass(ComplaintStatusHistory.class);
        verify(historyRepository, atLeastOnce()).save(history.capture());
        assertTrue(history.getAllValues().get(0).getNote().contains("5 intentional-misuse cases"));
    }

    @Test
    void fourRecentAdminConfirmedMisuseCasesDoNotLowerNewComplaintPriority() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(new User("Student", "student@example.test", "hash", Role.USER)));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(complaintRepository.countConfirmedMisuseForUser(
                eq(1L), any(Instant.class), any(Instant.class))).thenReturn(4L);
        when(slaRuleRepository.findByPriority(Priority.MEDIUM))
                .thenReturn(Optional.of(new SlaRule(Priority.MEDIUM, 60, 480)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null, null, null, null, null), 1L);

        assertEquals(Priority.MEDIUM, response.priority());
    }

    @Test
    void forceCriticalComplaintIsNeverDowngradedForConfirmedMisuse() {
        Department department = department();
        Category category = new Category("Emergency", department, Priority.CRITICAL, true, false);
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(new User("Student", "student@example.test", "hash", Role.USER)));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(slaRuleRepository.findByPriority(Priority.CRITICAL))
                .thenReturn(Optional.of(new SlaRule(Priority.CRITICAL, 5, 30)));

        var response = complaintService.create(
                new CreateComplaintRequest("Title", "Description", 2L, null, null, null, null, null), 1L);

        assertEquals(Priority.CRITICAL, response.priority());
        verify(complaintRepository, never()).countConfirmedMisuseForUser(
                eq(1L), any(Instant.class), any(Instant.class));
    }

    @Test
    void resolvesConfirmsAndReopensComplaintWithExpectedStatusTransitions() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);
        User supervisor = mock(User.class);
        when(supervisor.getId()).thenReturn(2L);
        when(supervisor.getDepartment()).thenReturn(department);
        when(supervisor.getRole()).thenReturn(Role.SUPERVISOR);
        when(supervisor.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);

        Complaint complaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        complaint.setTrackingId("CMP-2026-000001");
        complaint.setAssignedSupervisor(supervisor);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        when(complaintRepository.findByTrackingId("CMP-2026-000001")).thenReturn(Optional.of(complaint));
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(userRepository.findById(2L)).thenReturn(Optional.of(supervisor));
        when(userRepository.findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE))
                .thenReturn(List.of(supervisor));
        when(historyRepository.findTopByComplaintIdAndToStatusOrderByCreatedAtDesc(
                eq(complaint.getId()), eq(ComplaintStatus.IN_PROGRESS)))
                .thenReturn(Optional.of(new ComplaintStatusHistory(
                        complaint, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS, supervisor, "Started work")));
        when(attachmentRepository.countByComplaintIdAndPurposeAndDeletedAtIsNull(
                eq(complaint.getId()), eq("COMPLAINT_EVIDENCE"))).thenReturn(1L);
        when(attachmentRepository.countByComplaintIdAndPurposeAndCreatedAtGreaterThanEqualAndDeletedAtIsNull(
                eq(complaint.getId()), eq("RESOLUTION_PROOF"), any(Instant.class))).thenReturn(1L);

        AuthUser supervisorAuth = new AuthUser(2L, "supervisor@example.test", Role.SUPERVISOR);
        complaintService.startWork("CMP-2026-000001", null, supervisorAuth);
        var resolved = complaintService.resolve("CMP-2026-000001", "Fixed", supervisorAuth);
        Instant resolvedAt = complaint.getResolvedAt();
        var closed = complaintService.confirmResolution(
                "CMP-2026-000001", new AuthUser(1L, "student@example.test", Role.USER));
        Instant closedAt = complaint.getClosedAt();
        var reopened = complaintService.reopen(
                "CMP-2026-000001", "Still not fixed", new AuthUser(1L, "student@example.test", Role.USER));

        assertEquals(ComplaintStatus.RESOLVED, resolved.status());
        assertNotNull(resolvedAt);
        assertEquals(ComplaintStatus.CLOSED, closed.status());
        assertNotNull(closedAt);
        assertEquals(ComplaintStatus.REOPENED, reopened.status());
        assertEquals(1, complaint.getReopenCount());
    }

    @Test
    void rejectsResolveBeforeWorkStarts() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User supervisor = mock(User.class);
        when(supervisor.getId()).thenReturn(2L);
        Complaint complaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, new User("Student", "student@example.test", "hash", Role.USER),
                Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        complaint.setTrackingId("CMP-2026-000002");
        complaint.setAssignedSupervisor(supervisor);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        when(complaintRepository.findByTrackingId("CMP-2026-000002")).thenReturn(Optional.of(complaint));

        assertThrows(AppException.class, () -> complaintService.resolve(
                "CMP-2026-000002", null, new AuthUser(2L, "supervisor@example.test", Role.SUPERVISOR)));
    }

    @Test
    void resolvingWithoutBeforeAndAfterPhotosIsRejected() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User supervisor = mock(User.class);
        when(supervisor.getId()).thenReturn(2L);
        Complaint complaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, new User("Student", "student@example.test", "hash", Role.USER),
                Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        complaint.setTrackingId("CMP-2026-RESOLUTION-PROOF");
        complaint.setAssignedSupervisor(supervisor);
        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        when(complaintRepository.findByTrackingId("CMP-2026-RESOLUTION-PROOF"))
                .thenReturn(Optional.of(complaint));

        AppException error = assertThrows(AppException.class, () -> complaintService.resolve(
                "CMP-2026-RESOLUTION-PROOF", null,
                new AuthUser(2L, "supervisor@example.test", Role.SUPERVISOR)));

        assertEquals("BEFORE_AFTER_PHOTOS_REQUIRED", error.getCode());
    }

    @Test
    void suspectedMisuseIsSentToAdminReviewAndRecordedInHistory() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);
        User supervisor = mock(User.class);
        when(supervisor.getId()).thenReturn(2L);
        when(supervisor.getName()).thenReturn("Supervisor");
        Complaint complaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        complaint.setTrackingId("CMP-REVIEW-000001");
        complaint.setAssignedSupervisor(supervisor);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        when(complaintRepository.findByTrackingIdForUpdate("CMP-REVIEW-000001"))
                .thenReturn(Optional.of(complaint));
        when(userRepository.findById(2L)).thenReturn(Optional.of(supervisor));

        var result = complaintService.reject("CMP-REVIEW-000001", "Possible deliberate misuse", true,
                new AuthUser(2L, "supervisor@example.test", Role.SUPERVISOR));

        assertEquals(ComplaintStatus.ADMIN_REVIEW, result.status());
        verify(historyRepository).save(any(com.campusResolve.entity.ComplaintStatusHistory.class));
    }

    @Test
    void complainantCanAppealARejectionAndAdminCanReopenIt() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);
        User superAdmin = mock(User.class);
        when(superAdmin.getId()).thenReturn(3L);
        Complaint complaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        complaint.setTrackingId("CMP-REVIEW-000002");
        complaint.setStatus(ComplaintStatus.REJECTED);
        when(complaintRepository.findByTrackingIdForUpdate("CMP-REVIEW-000002"))
                .thenReturn(Optional.of(complaint));
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(userRepository.findById(3L)).thenReturn(Optional.of(superAdmin));
        when(userRepository.findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE))
                .thenReturn(List.of());

        var appealed = complaintService.appealRejection("CMP-REVIEW-000002", "Please reconsider",
                new AuthUser(1L, "student@example.test", Role.USER));
        var reopened = complaintService.decideReview("CMP-REVIEW-000002",
                ComplaintReviewDecision.REOPEN_FOR_WORK, "Evidence supports further handling",
                new AuthUser(3L, "admin@example.test", Role.SUPER_ADMIN));

        assertEquals(ComplaintStatus.APPEAL_PENDING, appealed.status());
        assertEquals(ComplaintStatus.REOPENED, reopened.status());
        assertEquals(1, complaint.getReopenCount());
        verify(historyRepository, org.mockito.Mockito.times(2))
                .save(any(com.campusResolve.entity.ComplaintStatusHistory.class));
    }

    @Test
    void adminConfirmationOfIntentionalMisuseIsPersistedAsASeparateFinalDecision() {
        Department department = department();
        Category category = new Category("General issue", department, Priority.MEDIUM, false, false);
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);
        User superAdmin = mock(User.class);
        when(superAdmin.getId()).thenReturn(3L);
        Complaint complaint = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        complaint.setTrackingId("CMP-REVIEW-MISUSE");
        complaint.setStatus(ComplaintStatus.ADMIN_REVIEW);
        when(complaintRepository.findByTrackingIdForUpdate("CMP-REVIEW-MISUSE"))
                .thenReturn(Optional.of(complaint));
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(userRepository.findById(3L)).thenReturn(Optional.of(superAdmin));

        var result = complaintService.decideReview("CMP-REVIEW-MISUSE",
                ComplaintReviewDecision.CONFIRM_MISUSE, "Evidence showed deliberate misuse",
                new AuthUser(3L, "admin@example.test", Role.SUPER_ADMIN));

        assertEquals(ComplaintStatus.REJECTED, result.status());
        assertNotNull(complaint.getIntentionalMisuseConfirmedAt());
        complaintService.appealRejection("CMP-REVIEW-MISUSE", "Please reconsider",
                new AuthUser(1L, "student@example.test", Role.USER));
        var reopened = complaintService.decideReview("CMP-REVIEW-MISUSE",
                ComplaintReviewDecision.REOPEN_FOR_WORK, "Appeal evidence changes the decision",
                new AuthUser(3L, "admin@example.test", Role.SUPER_ADMIN));

        assertEquals(ComplaintStatus.REOPENED, reopened.status());
        assertNull(complaint.getIntentionalMisuseConfirmedAt());
        ArgumentCaptor<ComplaintStatusHistory> history = ArgumentCaptor.forClass(ComplaintStatusHistory.class);
        verify(historyRepository, org.mockito.Mockito.times(3)).save(history.capture());
        assertTrue(history.getAllValues().get(2).getNote().contains("confirmation overturned"));
    }

    @Test
    void supervisorQueueIsScopedToCurrentSupervisorAndPaged() {
        when(complaintRepository.findSupervisorQueue(
                eq(7L), anyCollection(), eq(null), eq(null), anyBoolean(), anyBoolean(), anyBoolean(),
                any(Instant.class), any(Instant.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        PageResponse<com.campusResolve.dto.ComplaintResponse> page = complaintService.supervisorAssigned(
                new AuthUser(7L, "supervisor@example.test", Role.SUPERVISOR),
                null, null, false, false, false, 0, 10);

        assertEquals(0, page.totalElements());
        assertEquals(10, page.size());
        verify(complaintRepository).findSupervisorQueue(
                eq(7L), anyCollection(), eq(null), eq(null), anyBoolean(), anyBoolean(), anyBoolean(),
                any(Instant.class), any(Instant.class), any(PageRequest.class));
    }

    @Test
    void superAdminAllComplaintsQueueIncludesAllStatusesAndAssigneeName() {
        Department department = department();
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(2L);
        when(category.getName()).thenReturn("General issue");
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        User supervisor = new User("Supervisor", "supervisor@example.test", "hash", Role.SUPERVISOR);
        Complaint resolved = new Complaint("Title", "Description", category, department, null,
                Priority.MEDIUM, owner, Instant.now(), Instant.now());
        resolved.setTrackingId("CMP-2026-000009");
        resolved.setStatus(ComplaintStatus.RESOLVED);
        resolved.setAssignedSupervisor(supervisor);
        when(complaintRepository.findAllForSuperAdmin(
                eq(null), eq(null), eq(null), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(resolved), PageRequest.of(0, 20), 1));

        PageResponse<com.campusResolve.dto.SuperAdminComplaintResponse> page = complaintService.allForSuperAdmin(
                new AuthUser(3L, "admin@example.test", Role.SUPER_ADMIN),
                null, null, null, 0, 20);

        assertEquals(1, page.totalElements());
        assertEquals(ComplaintStatus.RESOLVED, page.items().get(0).complaint().status());
        assertEquals("Supervisor", page.items().get(0).complaint().assigneeName());
        assertEquals("Student", page.items().get(0).complainant().name());
        assertEquals("student@example.test", page.items().get(0).complainant().email());
        ArgumentCaptor<PageRequest> request = ArgumentCaptor.forClass(PageRequest.class);
        verify(complaintRepository).findAllForSuperAdmin(
                eq(null), eq(null), eq(null), request.capture());
        assertEquals(Sort.Direction.DESC, request.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    void nonSuperAdminCannotReadAllComplaintsDashboard() {
        assertThrows(AppException.class, () -> complaintService.allForSuperAdmin(
                new AuthUser(7L, "admin@example.test", Role.ADMIN),
                null, null, null, 0, 20));
        verifyNoInteractions(complaintRepository);
    }

    @Test
    void nonSupervisorCannotReadSupervisorQueue() {
        assertThrows(AppException.class, () -> complaintService.supervisorAssigned(
                new AuthUser(7L, "student@example.test", Role.USER),
                null, null, false, false, false, 0, 20));
        verifyNoInteractions(complaintRepository);
    }

    @Test
    void nonAdminCannotChangeComplaintPriority() {
        assertThrows(AppException.class, () -> complaintService.adminChangePriority(
                "CMP-2026-000003", Priority.CRITICAL,
                new AuthUser(1L, "student@example.test", Role.USER)));
        verifyNoInteractions(complaintRepository);
    }

    private Department department() {
        Department department = mock(Department.class);
        when(department.getId()).thenReturn(10L);
        when(department.getName()).thenReturn("General");
        when(department.isRestricted()).thenReturn(false);
        return department;
    }
}
