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
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.EscalationRuleRepository;
import com.campusResolve.repository.InAppNotificationRepository;
import com.campusResolve.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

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

    @BeforeEach
    void setUp() {
        complaintRepository = mock(ComplaintRepository.class);
        historyRepository = mock(ComplaintStatusHistoryRepository.class);
        notificationRepository = mock(InAppNotificationRepository.class);
        escalationRuleRepository = mock(EscalationRuleRepository.class);
        userRepository = mock(UserRepository.class);
        scheduler = new SlaSchedulerService(
                complaintRepository, historyRepository, notificationRepository, escalationRuleRepository,
                userRepository);
    }

    @Test
    void warnsAtSeventyFivePercentOfResponseDeadline() {
        Instant responseDue = Instant.now().plusSeconds(80);
        Complaint complaint = complaint(responseDue, responseDue.plusSeconds(900));
        long responseDuration = Duration.between(complaint.getCreatedAt(), complaint.getResponseDueAt()).toMillis();
        Instant warningTime = complaint.getCreatedAt().plusMillis((long) (responseDuration * 0.75));
        when(complaintRepository.findByStatusIn(anyCollection())).thenReturn(List.of(complaint));

        scheduler.processAt(warningTime);

        assertTrue(complaint.isResponseWarned75());
        assertFalse(complaint.isResponseWarned90());
        verify(notificationRepository, times(1)).save(any(InAppNotification.class));
    }

    @Test
    void sendsSlaRiskAlertToAuthorizedDepartmentAdmin() {
        Instant responseDue = Instant.now().plusSeconds(80);
        Department department = new Department("General", "GEN", false);
        Category category = new Category("General issue", department, Priority.LOW, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        Complaint complaint = new Complaint("Test complaint", "Description", category, department, null,
                Priority.LOW, owner, responseDue, responseDue.plusSeconds(900));
        User admin = new User("Admin", "admin@example.test", "hash", Role.ADMIN);
        admin.setDepartment(department);
        long responseDuration = Duration.between(complaint.getCreatedAt(), complaint.getResponseDueAt()).toMillis();
        Instant warningTime = complaint.getCreatedAt().plusMillis((long) (responseDuration * 0.75));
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

    private Complaint complaint(Instant responseDue, Instant resolutionDue) {
        Department department = new Department("General", "GEN", false);
        Category category = new Category("General issue", department, Priority.LOW, false, false);
        User owner = new User("Student", "student@example.test", "hash", Role.USER);
        return new Complaint("Test complaint", "Description", category, department, null,
                Priority.LOW, owner, responseDue, resolutionDue);
    }
}
