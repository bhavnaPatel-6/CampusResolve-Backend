package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.BulkComplaintActionRequest;
import com.campusResolve.dto.CampusHolidayRequest;
import com.campusResolve.dto.CampusHolidayResponse;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.DeadlineExtensionCreateRequest;
import com.campusResolve.dto.DeadlineExtensionResponse;
import com.campusResolve.dto.DepartmentTransferRequest;
import com.campusResolve.dto.ReassignmentRequestCreate;
import com.campusResolve.dto.ReassignmentRequestResponse;
import com.campusResolve.dto.WorkflowDecisionRequest;
import com.campusResolve.entity.CampusHoliday;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintDeadlineExtensionRequest;
import com.campusResolve.entity.ComplaintPin;
import com.campusResolve.entity.ComplaintReassignmentRequest;
import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.InAppNotification;
import com.campusResolve.entity.Location;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.WorkflowRequestStatus;
import com.campusResolve.repository.CampusHolidayRepository;
import com.campusResolve.repository.ComplaintDeadlineExtensionRequestRepository;
import com.campusResolve.repository.ComplaintPinRepository;
import com.campusResolve.repository.ComplaintReassignmentRequestRepository;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.DepartmentRepository;
import com.campusResolve.repository.InAppNotificationRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class ComplaintWorkflowService {
    private static final List<ComplaintStatus> OPEN_STATUSES = List.of(
            ComplaintStatus.SUBMITTED, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.WAITING_FOR_USER, ComplaintStatus.REOPENED);

    private final ComplaintService complaintService;
    private final ComplaintRepository complaintRepository;
    private final ComplaintStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final LocationRepository locationRepository;
    private final ComplaintPinRepository pinRepository;
    private final ComplaintReassignmentRequestRepository reassignmentRepository;
    private final ComplaintDeadlineExtensionRequestRepository extensionRepository;
    private final CampusHolidayRepository holidayRepository;
    private final InAppNotificationRepository notificationRepository;
    private final BusinessHoursService businessHoursService;

    public ComplaintWorkflowService(ComplaintService complaintService,
                                    ComplaintRepository complaintRepository,
                                    ComplaintStatusHistoryRepository historyRepository,
                                    UserRepository userRepository,
                                    DepartmentRepository departmentRepository,
                                    LocationRepository locationRepository,
                                    ComplaintPinRepository pinRepository,
                                    ComplaintReassignmentRequestRepository reassignmentRepository,
                                    ComplaintDeadlineExtensionRequestRepository extensionRepository,
                                    CampusHolidayRepository holidayRepository,
                                    InAppNotificationRepository notificationRepository,
                                    BusinessHoursService businessHoursService) {
        this.complaintService = complaintService;
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.locationRepository = locationRepository;
        this.pinRepository = pinRepository;
        this.reassignmentRepository = reassignmentRepository;
        this.extensionRepository = extensionRepository;
        this.holidayRepository = holidayRepository;
        this.notificationRepository = notificationRepository;
        this.businessHoursService = businessHoursService;
    }

    @Transactional
    public void pin(String trackingId, AuthUser auth) {
        requireStaff(auth);
        Complaint complaint = complaintService.findViewable(trackingId, auth);
        if (!pinRepository.existsByComplaintIdAndUserId(complaint.getId(), auth.id())) {
            User actor = userFor(auth);
            pinRepository.save(new ComplaintPin(complaint, actor));
        }
    }

    @Transactional
    public void unpin(String trackingId, AuthUser auth) {
        requireStaff(auth);
        Complaint complaint = complaintService.findViewable(trackingId, auth);
        pinRepository.findByComplaintIdAndUserId(complaint.getId(), auth.id())
                .ifPresent(pinRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> pinned(AuthUser auth) {
        requireStaff(auth);
        return pinRepository.findByUserIdOrderByCreatedAtDesc(auth.id()).stream()
                .map(pin -> pin.getComplaint())
                .filter(complaint -> complaintService.canViewComplaint(complaint, auth))
                .map(ComplaintResponse::from)
                .toList();
    }

    @Transactional
    public boolean setAvailability(boolean available, AuthUser auth) {
        if (auth.role() != Role.SUPERVISOR) {
            throw AppException.forbidden("SUPERVISOR_REQUIRED", "Supervisor access is required");
        }
        User supervisor = userFor(auth);
        supervisor.setAvailableForAssignment(available);
        return supervisor.isAvailableForAssignment();
    }

    @Transactional
    public ReassignmentRequestResponse requestReassignment(
            String trackingId, ReassignmentRequestCreate request, AuthUser auth) {
        requireAssignedSupervisor(trackingId, auth);
        Complaint complaint = complaintService.findViewable(trackingId, auth);
        if (reassignmentRepository.existsByComplaintIdAndStatus(
                complaint.getId(), WorkflowRequestStatus.PENDING)) {
            throw AppException.conflict("REASSIGNMENT_ALREADY_PENDING",
                    "A reassignment request is already pending for this complaint");
        }
        User requestedAssignee = request.requestedAssigneeId() == null ? null
                : userRepository.findById(request.requestedAssigneeId())
                    .filter(this::isActiveSupervisor)
                    .filter(user -> user.isAvailableForAssignment())
                    .filter(user -> canAssignToDepartment(user, complaint.getDepartment()))
                    .orElseThrow(() -> AppException.badRequest("INVALID_ASSIGNEE",
                            "Requested supervisor is not available for this department"));
        ComplaintReassignmentRequest saved = reassignmentRepository.save(
                new ComplaintReassignmentRequest(complaint, userFor(auth), requestedAssignee,
                        request.reason().trim()));
        notifyAdmins(complaint, "REASSIGNMENT_REQUEST_" + saved.getId(),
                "Complaint reassignment requested", complaint.getTrackingId() + " needs reassignment review.");
        return ReassignmentRequestResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ReassignmentRequestResponse> pendingReassignments(AuthUser auth) {
        requireAdmin(auth);
        return reassignmentRepository.findByStatusOrderByCreatedAtAsc(WorkflowRequestStatus.PENDING).stream()
                .filter(request -> complaintService.canAdminViewComplaint(request.getComplaint(), auth))
                .map(ReassignmentRequestResponse::from).toList();
    }

    @Transactional
    public ReassignmentRequestResponse decideReassignment(Long requestId,
                                                           WorkflowDecisionRequest decision,
                                                           AuthUser auth) {
        requireAdmin(auth);
        ComplaintReassignmentRequest request = reassignmentRepository.findById(requestId)
                .orElseThrow(() -> AppException.notFound("REASSIGNMENT_REQUEST_NOT_FOUND",
                        "Reassignment request was not found"));
        Complaint complaint = request.getComplaint();
        complaintService.requireAdminCanViewComplaint(complaint, auth);
        if (request.getStatus() != WorkflowRequestStatus.PENDING) {
            throw AppException.conflict("REQUEST_ALREADY_DECIDED", "This request has already been decided");
        }
        User actor = userFor(auth);
        WorkflowRequestStatus outcome = decision.approved()
                ? WorkflowRequestStatus.APPROVED : WorkflowRequestStatus.REJECTED;
        if (decision.approved()) {
            User nextAssignee = request.getRequestedAssignee();
            if (nextAssignee != null && (!nextAssignee.isAvailableForAssignment()
                    || !canAssignToDepartment(nextAssignee, complaint.getDepartment()))) {
                throw AppException.conflict("ASSIGNEE_UNAVAILABLE",
                        "The requested supervisor is no longer available for this department");
            }
            ComplaintStatus old = complaint.getStatus();
            complaint.setAssignedSupervisor(nextAssignee);
            complaint.setStatus(nextAssignee == null ? ComplaintStatus.SUBMITTED : ComplaintStatus.ASSIGNED);
            historyRepository.save(new ComplaintStatusHistory(complaint, old, complaint.getStatus(), actor,
                    "Reassignment request approved: " + decision.reason().trim()));
        }
        request.decide(outcome, actor, decision.reason().trim());
        notify(request.getRequestedBy(), complaint, "REASSIGNMENT_DECISION_" + requestId,
                "Reassignment request " + outcome.name().toLowerCase(),
                "Admin decision: " + decision.reason().trim());
        return ReassignmentRequestResponse.from(request);
    }

    @Transactional
    public DeadlineExtensionResponse requestDeadlineExtension(
            String trackingId, DeadlineExtensionCreateRequest request, AuthUser auth) {
        requireAssignedSupervisor(trackingId, auth);
        Complaint complaint = complaintService.findViewable(trackingId, auth);
        if (extensionRepository.existsByComplaintIdAndStatus(
                complaint.getId(), WorkflowRequestStatus.PENDING)) {
            throw AppException.conflict("EXTENSION_ALREADY_PENDING",
                    "A deadline extension request is already pending");
        }
        ComplaintDeadlineExtensionRequest saved = extensionRepository.save(
                new ComplaintDeadlineExtensionRequest(complaint, userFor(auth),
                        request.hours(), request.reason().trim()));
        notifyAdmins(complaint, "DEADLINE_EXTENSION_" + saved.getId(),
                "Deadline extension requested", complaint.getTrackingId() + " requested additional time.");
        return DeadlineExtensionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<DeadlineExtensionResponse> pendingDeadlineExtensions(AuthUser auth) {
        requireAdmin(auth);
        return extensionRepository.findByStatusOrderByCreatedAtAsc(WorkflowRequestStatus.PENDING).stream()
                .filter(request -> complaintService.canAdminViewComplaint(request.getComplaint(), auth))
                .map(DeadlineExtensionResponse::from).toList();
    }

    @Transactional
    public DeadlineExtensionResponse decideDeadlineExtension(Long requestId,
                                                              WorkflowDecisionRequest decision,
                                                              AuthUser auth) {
        requireAdmin(auth);
        ComplaintDeadlineExtensionRequest request = extensionRepository.findById(requestId)
                .orElseThrow(() -> AppException.notFound("EXTENSION_REQUEST_NOT_FOUND",
                        "Deadline extension request was not found"));
        Complaint complaint = request.getComplaint();
        complaintService.requireAdminCanViewComplaint(complaint, auth);
        if (request.getStatus() != WorkflowRequestStatus.PENDING) {
            throw AppException.conflict("REQUEST_ALREADY_DECIDED", "This request has already been decided");
        }
        User actor = userFor(auth);
        WorkflowRequestStatus outcome = decision.approved()
                ? WorkflowRequestStatus.APPROVED : WorkflowRequestStatus.REJECTED;
        if (decision.approved()) {
            Long campusId = complaint.getSubmittedBy().getCampus() == null
                    ? null : complaint.getSubmittedBy().getCampus().getId();
            complaint.setResolutionDueAt(businessHoursService.addWorkingMinutes(
                    complaint.getResolutionDueAt(), request.getRequestedHours() * 60L, campusId));
        }
        request.decide(outcome, actor, decision.reason().trim());
        historyRepository.save(new ComplaintStatusHistory(
                complaint, complaint.getStatus(), complaint.getStatus(), actor,
                "Deadline extension " + outcome.name().toLowerCase() + ": " + decision.reason().trim()
                        + (decision.approved() ? "; added " + request.getRequestedHours()
                                + " working hours; new deadline " + complaint.getResolutionDueAt() : "")));
        notify(request.getRequestedBy(), complaint, "EXTENSION_DECISION_" + requestId,
                "Deadline extension " + outcome.name().toLowerCase(),
                decision.reason().trim());
        return DeadlineExtensionResponse.from(request);
    }

    @Transactional
    public ComplaintResponse transferDepartment(String trackingId, DepartmentTransferRequest request,
                                                 AuthUser auth) {
        requireAdmin(auth);
        Complaint complaint = complaintRepository.findByTrackingIdForUpdate(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        complaintService.requireAdminCanViewComplaint(complaint, auth);
        if (!OPEN_STATUSES.contains(complaint.getStatus())) {
            throw AppException.conflict("INVALID_TRANSFER_STATUS",
                    "Only an open complaint can be transferred");
        }
        Department target = departmentRepository.findById(request.departmentId())
                .filter(department -> department.isActive())
                .orElseThrow(() -> AppException.badRequest("INVALID_DEPARTMENT",
                        "Destination department was not found"));
        if (complaint.getDepartment().isRestricted() || target.isRestricted()) {
            if (auth.role() != Role.SUPER_ADMIN) {
                throw AppException.forbidden("RESTRICTED_TRANSFER_FORBIDDEN",
                        "Only a Super Admin can transfer complaints involving restricted departments");
            }
        }
        Department previous = complaint.getDepartment();
        User newSupervisor = leastLoadedSupervisor(target);
        ComplaintStatus old = complaint.getStatus();
        complaint.setDepartment(target);
        complaint.setAssignedSupervisor(newSupervisor);
        complaint.setStatus(newSupervisor == null ? ComplaintStatus.SUBMITTED : ComplaintStatus.ASSIGNED);
        historyRepository.save(new ComplaintStatusHistory(complaint, old, complaint.getStatus(), userFor(auth),
                "Transferred from " + previous.getName() + " to " + target.getName()
                        + (newSupervisor == null
                        ? "; no eligible Supervisor available"
                        : "; assigned to " + newSupervisor.getName())
                        + "; category preserved; reason: " + request.reason().trim()));
        if (newSupervisor != null) {
            notify(newSupervisor, complaint, "DEPARTMENT_TRANSFER_" + complaint.getId(),
                    "Complaint transferred to your department", complaint.getTrackingId());
        }
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public List<ComplaintResponse> bulkAction(BulkComplaintActionRequest request, AuthUser auth) {
        requireAdmin(auth);
        if (request.action() == null) {
            throw AppException.badRequest("INVALID_BULK_ACTION", "A bulk action is required");
        }
        Set<Long> uniqueIds = new HashSet<>(request.complaintIds());
        if (uniqueIds.size() != request.complaintIds().size()) {
            throw AppException.badRequest("DUPLICATE_COMPLAINT_IDS",
                    "Complaint IDs in a bulk request must be unique");
        }
        List<Complaint> complaints = complaintRepository.findAllById(uniqueIds);
        if (complaints.size() != uniqueIds.size()) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND",
                    "One or more selected complaints were not found");
        }
        for (Complaint complaint : complaints) {
            complaintService.requireAdminCanViewComplaint(complaint, auth);
            if (!OPEN_STATUSES.contains(complaint.getStatus())) {
                throw AppException.conflict("BULK_ACTION_NOT_ALLOWED",
                        "Every selected complaint must be open; no changes were applied");
            }
        }

        User assignee = null;
        if (request.action() == BulkComplaintActionRequest.Action.ASSIGN) {
            if (request.assigneeId() == null) {
                throw AppException.badRequest("ASSIGNEE_REQUIRED", "An assignee is required");
            }
            assignee = userRepository.findById(request.assigneeId())
                    .filter(this::isActiveSupervisor)
                    .filter(user -> user.isAvailableForAssignment())
                    .orElseThrow(() -> AppException.badRequest("INVALID_ASSIGNEE",
                            "Assignee is not active and available"));
            for (Complaint complaint : complaints) {
                if (!canAssignToDepartment(assignee, complaint.getDepartment())) {
                    throw AppException.badRequest("ASSIGNEE_DEPARTMENT_MISMATCH",
                            "Assignee must be eligible for every selected complaint; no changes were applied");
                }
            }
        } else if (request.action() == BulkComplaintActionRequest.Action.CHANGE_PRIORITY
                && request.priority() == null) {
            throw AppException.badRequest("PRIORITY_REQUIRED", "A priority is required");
        }

        User actor = userFor(auth);
        for (Complaint complaint : complaints) {
            ComplaintStatus oldStatus = complaint.getStatus();
            String note;
            if (request.action() == BulkComplaintActionRequest.Action.ASSIGN) {
                if (assignee == null) {
                    throw AppException.badRequest("ASSIGNEE_REQUIRED", "An assignee is required");
                }
                complaint.setAssignedSupervisor(assignee);
                complaint.setStatus(ComplaintStatus.ASSIGNED);
                note = "Bulk assigned to " + assignee.getName();
            } else {
                var previous = complaint.getPriority();
                complaint.setPriority(request.priority());
                note = "Bulk priority changed from " + previous + " to " + request.priority();
            }
            if (request.note() != null && !request.note().isBlank()) {
                note += "; " + request.note().trim();
            }
            historyRepository.save(new ComplaintStatusHistory(
                    complaint, oldStatus, complaint.getStatus(), actor, note));
        }
        return complaints.stream().map(ComplaintResponse::from).toList();
    }

    @Transactional
    public CampusHolidayResponse createHoliday(CampusHolidayRequest request, AuthUser auth) {
        requireAdmin(auth);
        Location campus = request.campusId() == null ? null : locationRepository.findById(request.campusId())
                .filter(location -> location.isActive()
                        && location.getType() == com.campusResolve.enums.LocationType.CAMPUS)
                .orElseThrow(() -> AppException.badRequest("INVALID_CAMPUS", "Campus was not found"));
        if (holidayRepository.findByDateBetweenOrderByDateAsc(request.date(), request.date()).stream()
                .anyMatch(existing -> Objects.equals(
                        existing.getCampus() == null ? null : existing.getCampus().getId(),
                        request.campusId()))) {
            throw AppException.conflict("HOLIDAY_ALREADY_EXISTS", "A holiday is already configured for that date");
        }
        return CampusHolidayResponse.from(holidayRepository.save(
                new CampusHoliday(campus, request.date(), request.name().trim())));
    }

    @Transactional(readOnly = true)
    public List<CampusHolidayResponse> holidays(AuthUser auth) {
        requireAdmin(auth);
        return holidayRepository.findAll().stream()
                .sorted(Comparator.comparing(holiday -> holiday.getDate()))
                .map(CampusHolidayResponse::from).toList();
    }

    @Transactional
    public void deleteHoliday(Long holidayId, AuthUser auth) {
        requireAdmin(auth);
        CampusHoliday holiday = holidayRepository.findById(holidayId)
                .orElseThrow(() -> AppException.notFound("HOLIDAY_NOT_FOUND", "Holiday was not found"));
        holidayRepository.delete(holiday);
    }

    private void requireAssignedSupervisor(String trackingId, AuthUser auth) {
        if (auth.role() != Role.SUPERVISOR) {
            throw AppException.forbidden("SUPERVISOR_REQUIRED", "Supervisor access is required");
        }
        Complaint complaint = complaintService.findViewable(trackingId, auth);
        if (complaint.getAssignedSupervisor() == null
                || !Objects.equals(complaint.getAssignedSupervisor().getId(), auth.id())) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
    }

    private User leastLoadedSupervisor(Department department) {
        return userRepository.findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE).stream()
                .filter(user -> user.isAvailableForAssignment())
                .filter(user -> canAssignToDepartment(user, department))
                .min(Comparator.comparingLong(user ->
                        complaintRepository.countByAssignedSupervisorIdAndStatusNotIn(
                                user.getId(), List.of(ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED,
                                        ComplaintStatus.CANCELLED, ComplaintStatus.REJECTED,
                                        ComplaintStatus.ADMIN_REVIEW, ComplaintStatus.APPEAL_PENDING))))
                .orElse(null);
    }

    private boolean canAssignToDepartment(User user, Department department) {
        return user.getRole() == Role.SUPERVISOR
                && (user.getDepartment() == null
                    ? !department.isRestricted()
                    : Objects.equals(user.getDepartment().getId(), department.getId()));
    }

    private boolean isActiveSupervisor(User user) {
        return user.getRole() == Role.SUPERVISOR && user.getAccountStatus() == AccountStatus.ACTIVE;
    }

    private User userFor(AuthUser auth) {
        return userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
    }

    private void requireStaff(AuthUser auth) {
        if (auth.role() != Role.SUPERVISOR && auth.role() != Role.ADMIN
                && auth.role() != Role.SUPER_ADMIN) {
            throw AppException.forbidden("STAFF_REQUIRED", "Staff access is required");
        }
    }

    private void requireAdmin(AuthUser auth) {
        if (auth.role() != Role.ADMIN && auth.role() != Role.SUPER_ADMIN) {
            throw AppException.forbidden("ADMIN_REQUIRED", "Administrator access is required");
        }
    }

    private void notifyAdmins(Complaint complaint, String eventKey, String title, String message) {
        userRepository.findByRoleInAndAccountStatus(
                        List.of(Role.ADMIN, Role.SUPER_ADMIN), AccountStatus.ACTIVE)
                .stream()
                .filter(admin -> complaintService.canAdminViewComplaint(complaint,
                        new AuthUser(admin.getId(), admin.getEmail(), admin.getRole())))
                .forEach(admin -> notify(admin, complaint, eventKey, title, message));
    }

    private void notify(User user, Complaint complaint, String eventKey, String title, String message) {
        String normalizedKey = eventKey.length() > 60 ? eventKey.substring(0, 60) : eventKey;
        if (!notificationRepository.existsByUserIdAndComplaintIdAndEventKey(
                user.getId(), complaint.getId(), normalizedKey)) {
            notificationRepository.save(new InAppNotification(
                    user, complaint, normalizedKey, title, message));
        }
    }
}
