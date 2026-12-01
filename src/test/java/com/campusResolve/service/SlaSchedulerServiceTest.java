package com.campusResolve.service;

import com.campusResolve.entity.Category;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.EscalationRule;
import com.campusResolve.entity.InAppNotification;
import com.campusResolve.entity.User;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.CampusHolidayRepository;
import com.campusResolve.repository.EscalationRuleRepository;
import com.campusResolve.repository.InAppNotificationRepository;
import com.campusResolve.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SlaSchedulerServiceTest {

    private ComplaintRepository complaintRepository;
    private ComplaintStatusHistoryRepository historyRepository;
    private InAppNotificationRepository notificationRepository;
    private EscalationRuleRepository escalationRuleRepository;
    private UserRepository userRepository;
    private SlaSchedulerService scheduler;
    private BusinessHoursService businessHoursService;

    @BeforeEach
    void setUp() {
        complaintRepository = mock(ComplaintRepository.class);
        historyRepository = mock(ComplaintStatusHistoryRepository.class);
        notificationRepository = mock(InAppNotificationRepository.class);
        escalationRuleRepository = mock(EscalationRuleRepository.class);
        userRepository = mock(UserRepository.class);
        CampusHolidayRepository holidays = mock(CampusHolidayRepository.class);
        when(holidays.findByDateBetweenOrderByDateAsc(any(), any())).thenReturn(List.of());
        businessHoursService = new BusinessHoursService(holidays);
        scheduler = new SlaSchedulerService(
                complaintRepository, historyRepository, notificationRepository, escalationRuleRepository,
                userRepository, businessHoursService);
    }

    @Test
    void warnsAtSeventyFivePercentOfResponseDeadline() {
        Instant responseDue = businessHoursService.addWorkingMinutes(Instant.now(), 80, null);
        Complaint complaint = complaint(responseDue, responseDue.plusSeconds(900));
        long responseMinutes = businessHoursService.workingMinutesBetween(
                complaint.getCreatedAt(), complaint.getResponseDueAt(), null);
        Instant warningTime = businessHoursService.addWorkingMinutes(
                complaint.getCreatedAt(), (long) (responseMinutes * 0.75), null);
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));

        scheduler.processAt(warningTime);

        assertTrue(complaint.isResponseWarned75());
        assertFalse(complaint.isResponseWarned90());
        verify(notificationRepository, times(1)).save(any(InAppNotification.class));
    }

    @Test
    void sendsSlaRiskAlertToAuthorizedDepartmentAdmin() {
        Instant responseDue = businessHoursService.addWorkingMinutes(Instant.now(), 80, null);
        Department department = new Department("General", "GEN", false);
        Category category = new Category("General issue", department, Priority.LOW, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        Complaint complaint = new Complaint("Test complaint", "Description", category, department, null,
                Priority.LOW, owner, responseDue, responseDue.plusSeconds(900));
        User admin = new User("Admin", "admin@example.test", "hash", Role.ADMIN);
        admin.setDepartment(department);
        long responseMinutes = businessHoursService.workingMinutesBetween(
                complaint.getCreatedAt(), complaint.getResponseDueAt(), null);
        Instant warningTime = businessHoursService.addWorkingMinutes(
                complaint.getCreatedAt(), (long) (responseMinutes * 0.75), null);
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));
        when(userRepository.findByRoleInAndAccountStatus(anyCollection(), any()))
                .thenReturn(List.of(admin));

        scheduler.processAt(warningTime);

        assertTrue(complaint.isResponseWarned75());
        verify(notificationRepository, times(2)).save(any(InAppNotification.class));
    }

    @Test
    void escalatesOnlyOnceWhenBothDeadlinesHaveBeenBreached() {
        Instant now = Instant.now();
        Complaint complaint = complaint(now.minusSeconds(30), now.minusSeconds(10));
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));

        scheduler.processAt(now);
        scheduler.processAt(now.plusSeconds(1));

        assertTrue(complaint.isResponseBreached());
        assertTrue(complaint.isResolutionBreached());
        assertTrue(complaint.isPriorityEscalated());
        assertEquals(Priority.MEDIUM, complaint.getPriority());
        verify(historyRepository, times(1)).save(any(ComplaintStatusHistory.class));
    }

    @Test
    void usesConfiguredEscalationTarget() {
        Instant now = Instant.now();
        Complaint complaint = complaint(now.minusSeconds(30), now.minusSeconds(10));
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));
        when(escalationRuleRepository.findByFromPriority(eq(Priority.LOW)))
                .thenReturn(java.util.Optional.of(new EscalationRule(Priority.LOW, Priority.CRITICAL)));

        scheduler.processAt(now);

        assertEquals(Priority.CRITICAL, complaint.getPriority());
    }

    @Test
    void remindsComplainantAfterWaitingForUserFor48Hours() {
        Instant now = Instant.now();
        Complaint complaint = complaint(now.plus(Duration.ofDays(100)), now.plus(Duration.ofDays(200)));
        complaint.setStatus(ComplaintStatus.WAITING_FOR_USER);
        ComplaintStatusHistory waiting = new ComplaintStatusHistory(
                complaint, ComplaintStatus.IN_PROGRESS, ComplaintStatus.WAITING_FOR_USER, null, "Need details");
        when(historyRepository.findTopByComplaintIdAndToStatusOrderByCreatedAtDesc(
                complaint.getId(), ComplaintStatus.WAITING_FOR_USER)).thenReturn(Optional.of(waiting));
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));

        scheduler.processAt(waiting.getCreatedAt().plus(Duration.ofHours(48)));

        verify(notificationRepository).save(any(InAppNotification.class));
    }

    @Test
    void automaticallyClosesUnconfirmedResolvedComplaintAfterSevenDays() {
        Instant now = Instant.now();
        Complaint complaint = complaint(now.plus(Duration.ofDays(1)), now.plus(Duration.ofDays(2)));
        complaint.setStatus(ComplaintStatus.RESOLVED);
        complaint.setResolvedAt(now.minus(Duration.ofDays(7)));
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));

        scheduler.processAt(now);

        assertEquals(ComplaintStatus.CLOSED, complaint.getStatus());
        assertEquals(now, complaint.getClosedAt());
        verify(historyRepository).save(any(ComplaintStatusHistory.class));
    }

    @Test
    void sendsSecondLevelEscalation24HoursAfterBreachedResolutionDeadline() {
        Instant now = Instant.now();
        Department department = new Department("General", "GEN", false);
        Category category = new Category("General issue", department, Priority.LOW, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        Complaint complaint = new Complaint("Complaint", "Description", category, department, null,
                Priority.LOW, owner, now.plusSeconds(600), now.minus(Duration.ofHours(25)));
        complaint.markResolutionBreached();
        User admin = new User("Admin", "admin@example.test", "hash", Role.ADMIN);
        admin.setDepartment(department);
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));
        when(userRepository.findByRoleInAndAccountStatus(anyCollection(), any())).thenReturn(List.of(admin));

        scheduler.processAt(now);

        assertTrue(complaint.isSecondLevelEscalated());
        verify(notificationRepository).save(any(InAppNotification.class));
    }

    private Complaint complaint(Instant responseDue, Instant resolutionDue) {
        Department department = new Department("General", "GEN", false);
        Category category = new Category("General issue", department, Priority.LOW, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        return new Complaint("Test complaint", "Description", category, department, null,
                Priority.LOW, owner, responseDue, resolutionDue);
    }
}
