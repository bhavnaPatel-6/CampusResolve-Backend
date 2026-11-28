package com.campusResolve.service;

import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.InAppNotification;
import com.campusResolve.entity.User;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.EscalationRuleRepository;
import com.campusResolve.repository.InAppNotificationRepository;
import com.campusResolve.repository.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class SlaSchedulerService {

    private static final List<ComplaintStatus> OPEN_STATUSES = List.of(
            ComplaintStatus.SUBMITTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.WAITING_FOR_USER,
            ComplaintStatus.REOPENED);

    private final ComplaintRepository complaintRepository;
    private final ComplaintStatusHistoryRepository historyRepository;
    private final InAppNotificationRepository notificationRepository;
    private final EscalationRuleRepository escalationRuleRepository;
    private final UserRepository userRepository;

    public SlaSchedulerService(ComplaintRepository complaintRepository,
                               ComplaintStatusHistoryRepository historyRepository,
                               InAppNotificationRepository notificationRepository,
                               EscalationRuleRepository escalationRuleRepository,
                               UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.notificationRepository = notificationRepository;
        this.escalationRuleRepository = escalationRuleRepository;
        this.userRepository = userRepository;
    }

    @Scheduled(fixedDelayString = "${app.sla.scheduler-delay-ms:60000}")
    @Transactional
    public void processDueComplaints() {
        processAt(Instant.now());
    }

    @Transactional
    public void processAt(Instant now) {
        for (Complaint complaint : complaintRepository.findByStatusIn(OPEN_STATUSES)) {
            processResponseDeadline(complaint, now);
            processResolutionDeadline(complaint, now);
        }
    }

    private void processResponseDeadline(Complaint complaint, Instant now) {
        if (complaint.getFirstResponseAt() != null || complaint.isResponseBreached()) {
            return;
        }

        Instant start = complaint.getCreatedAt();
        Instant due = complaint.getResponseDueAt();
        if (!complaint.isResponseWarned75() && reachedFraction(start, due, now, 0.75)) {
            complaint.markResponseWarned75();
            notifyParticipants(complaint, "RESPONSE_75", "Response deadline approaching",
                    "The first-response SLA for complaint " + complaint.getTrackingId() + " is 75% elapsed.");
        }
        if (!complaint.isResponseWarned90() && reachedFraction(start, due, now, 0.90)) {
            complaint.markResponseWarned90();
            notifyParticipants(complaint, "RESPONSE_90", "Response deadline near",
                    "The first-response SLA for complaint " + complaint.getTrackingId() + " is 90% elapsed.");
        }
        if (!now.isBefore(due)) {
            complaint.markResponseBreached();
            notifyParticipants(complaint, "RESPONSE_BREACHED", "Response SLA breached",
                    "The first-response deadline for complaint " + complaint.getTrackingId() + " has passed.");
            escalateOnce(complaint, "Response deadline breached");
        }
    }

    private void processResolutionDeadline(Complaint complaint, Instant now) {
        if (complaint.isResolutionBreached()) {
            return;
        }

        Instant start = complaint.getCreatedAt();
        Instant due = complaint.getResolutionDueAt();
        if (!complaint.isResolutionWarned75() && reachedFraction(start, due, now, 0.75)) {
            complaint.markResolutionWarned75();
            notifyParticipants(complaint, "RESOLUTION_75", "Resolution deadline approaching",
                    "The resolution SLA for complaint " + complaint.getTrackingId() + " is 75% elapsed.");
        }
        if (!complaint.isResolutionWarned90() && reachedFraction(start, due, now, 0.90)) {
            complaint.markResolutionWarned90();
            notifyParticipants(complaint, "RESOLUTION_90", "Resolution deadline near",
                    "The resolution SLA for complaint " + complaint.getTrackingId() + " is 90% elapsed.");
        }
        if (!now.isBefore(due)) {
            complaint.markResolutionBreached();
            notifyParticipants(complaint, "RESOLUTION_BREACHED", "Resolution SLA breached",
                    "The resolution deadline for complaint " + complaint.getTrackingId() + " has passed.");
            escalateOnce(complaint, "Resolution deadline breached");
        }
    }

    private boolean reachedFraction(Instant start, Instant due, Instant now, double fraction) {
        long totalMillis = Duration.between(start, due).toMillis();
        if (totalMillis <= 0) {
            return !now.isBefore(due);
        }
        Instant threshold = start.plusMillis((long) (totalMillis * fraction));
        return !now.isBefore(threshold);
    }

    private void escalateOnce(Complaint complaint, String reason) {
        if (complaint.isPriorityEscalated()) {
            return;
        }

        Priority oldPriority = complaint.getPriority();
        Priority next = escalationRuleRepository.findByFromPriority(oldPriority)
                .map(rule -> rule.isActive() ? rule.getTargetPriority() : oldPriority)
                .orElseGet(() -> {
                    Priority[] priorities = Priority.values();
                    int current = oldPriority.ordinal();
                    return current == 0 ? oldPriority : priorities[current - 1];
                });
        complaint.setPriority(next);
        complaint.markPriorityEscalated();
        String note = oldPriority == next
                ? reason + "; priority was already CRITICAL"
                : reason + "; priority increased from " + oldPriority + " to " + next;
        historyRepository.save(new ComplaintStatusHistory(
                complaint, complaint.getStatus(), complaint.getStatus(), null, note));
        if (oldPriority != next) {
            notifyParticipants(complaint, "PRIORITY_ESCALATED", "Complaint priority increased",
                    "Complaint " + complaint.getTrackingId() + " priority increased to " + next + ".");
        }
    }

    private void notifyParticipants(Complaint complaint, String eventKey, String title, String message) {
        addNotification(complaint.getSubmittedBy(), complaint, eventKey, title, message);
        User assignee = complaint.getAssignedSupervisor();
        if (assignee != null) {
            addNotification(assignee, complaint, eventKey, title, message);
        }
        userRepository.findByRoleInAndAccountStatus(
                        List.of(Role.ADMIN, Role.SUPER_ADMIN), AccountStatus.ACTIVE)
                .stream()
                .filter(admin -> canReviewAlertsFor(complaint, admin))
                .forEach(admin -> addNotification(admin, complaint, eventKey, title, message));
    }

    private boolean canReviewAlertsFor(Complaint complaint, User admin) {
        if (admin.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        Department department = admin.getDepartment();
        if (complaint.getDepartment().isRestricted()) {
            return department != null
                    && Objects.equals(department.getId(), complaint.getDepartment().getId());
        }
        return department == null
                || Objects.equals(department.getId(), complaint.getDepartment().getId());
    }

    private void addNotification(User user, Complaint complaint, String eventKey,
                                 String title, String message) {
        if (!notificationRepository.existsByUserIdAndComplaintIdAndEventKey(
                user.getId(), complaint.getId(), eventKey)) {
            notificationRepository.save(new InAppNotification(user, complaint, eventKey, title, message));
        }
    }
}
