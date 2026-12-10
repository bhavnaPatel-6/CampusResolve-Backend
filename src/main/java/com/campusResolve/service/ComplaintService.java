package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.ComplaintResponse;
import com.campusResolve.dto.CreateComplaintRequest;
import com.campusResolve.dto.AdminDashboardResponse;
import com.campusResolve.dto.TimelineEntryResponse;
import com.campusResolve.dto.UserResponse;
import com.campusResolve.dto.WorkloadResponse;
import com.campusResolve.dto.PageResponse;
import com.campusResolve.dto.SharedComplaintResponse;
import com.campusResolve.dto.ComplaintProgressResponse;
import com.campusResolve.dto.ComplaintProgressStepResponse;
import com.campusResolve.dto.SuperAdminComplaintResponse;
import com.campusResolve.entity.*;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.ComplaintReviewDecision;
import com.campusResolve.enums.ComplaintRoutingType;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.*;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import com.campusResolve.enums.StudentCategory;

@Service
public class ComplaintService {

    private static final List<ComplaintStatus> OPEN_STATUSES = List.of(
            ComplaintStatus.SUBMITTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.WAITING_FOR_USER,
            ComplaintStatus.REOPENED);
    private static final Set<String> GENERAL_INFRASTRUCTURE_DEPARTMENT_NAMES = Set.of(
            "Water and Plumbing",
            "Civil and Infrastructure",
            "Housekeeping and Sanitation",
            "Security and Campus Safety");

    private final ComplaintRepository complaintRepository;
    private final ComplaintAttachmentRepository attachmentRepository;
    private final BusinessHoursService businessHoursService;
    private final ComplaintChecklistService checklistService;
    private final ComplaintStatusHistoryRepository historyRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;
    private final SlaRuleRepository slaRuleRepository;

    public ComplaintService(ComplaintRepository complaintRepository,
                            ComplaintAttachmentRepository attachmentRepository,
                            BusinessHoursService businessHoursService,
                            ComplaintChecklistService checklistService,
                            ComplaintStatusHistoryRepository historyRepository,
                            CategoryRepository categoryRepository,
                            LocationRepository locationRepository,
                            UserRepository userRepository,
                            SlaRuleRepository slaRuleRepository) {
        this.complaintRepository = complaintRepository;
        this.attachmentRepository = attachmentRepository;
        this.businessHoursService = businessHoursService;
        this.checklistService = checklistService;
        this.historyRepository = historyRepository;
        this.categoryRepository = categoryRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
        this.slaRuleRepository = slaRuleRepository;
    }

    // ------------------------------------------------------------------ Step 8: submit

    @Transactional
    public ComplaintResponse create(CreateComplaintRequest request, Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> AppException.badRequest("INVALID_CATEGORY", "Category not found"));
        if (!category.isActive()) {
            throw AppException.badRequest("INVALID_CATEGORY", "Category not found");
        }

        Location location = null;
        if (request.locationId() != null) {
            location = locationRepository.findById(request.locationId())
                    .orElseThrow(() -> AppException.badRequest("INVALID_LOCATION", "Location not found"));
            if (!location.isActive()) {
                throw AppException.badRequest("INVALID_LOCATION", "Location not found");
            }
        }

        ComplaintRoutingType routingType = request.routingType() == null
                ? ComplaintRoutingType.SUPERVISOR : request.routingType();
        Department department = routingType == ComplaintRoutingType.DEPARTMENT_HOD
                ? user.getDepartment() : category.getDepartment();
        if (department != null
                && "Hostel Administration".equalsIgnoreCase(department.getName())
                && user.getStudentCategory() == StudentCategory.DAY_SCHOLAR) {
            throw AppException.badRequest("HOSTEL_COMPLAINT_FOR_DAY_SCHOLAR",
                    "Day scholars cannot submit complaints to Hostel Administration");
        }
        if (routingType == ComplaintRoutingType.DEPARTMENT_HOD && department == null) {
            throw AppException.badRequest("HOD_DEPARTMENT_REQUIRED",
                    "Your account must have a department assigned to submit a complaint to its HOD");
        }
        User initialAssignee = assigneeForRouting(routingType, department);
        if (routingType == ComplaintRoutingType.DEPARTMENT_HOD && initialAssignee == null) {
            throw AppException.badRequest("DEPARTMENT_HOD_UNAVAILABLE",
                    "No active HOD is configured for your department");
        }

        // Department aur priority backend tay karta hai, app nahi
        Instant now = Instant.now();
        Priority standardPriority = decidePriority(category, request.priority());
        long recentConfirmedMisuse = 0;
        if (!category.isForceCritical() && standardPriority != Priority.CRITICAL) {
            recentConfirmedMisuse = complaintRepository.countConfirmedMisuseForUser(
                    userId, now.minus(Duration.ofDays(90)), now);
        }
        boolean priorityReduced = recentConfirmedMisuse >= 5;
        Priority priority = priorityReduced ? Priority.LOW : standardPriority;

        SlaRule sla = slaRuleRepository.findByPriority(priority)
                .orElseThrow(() -> new IllegalStateException("No SLA rule for " + priority));

        Complaint complaint = new Complaint(
                request.title().trim(),
                request.description().trim(),
                category, department, location, priority, user,
                businessHoursService.addWorkingMinutes(now, sla.getResponseMinutes(),
                        user.getCampus() == null ? null : user.getCampus().getId()),
                businessHoursService.addWorkingMinutes(now, sla.getResolutionMinutes(),
                        user.getCampus() == null ? null : user.getCampus().getId()));
        complaint.setRoutingType(routingType);
        complaint.setBusNumber(blankToNull(request.busNumber()));
        complaint.setRoute(blankToNull(request.route()));
        complaint.setStop(blankToNull(request.stop()));
        complaint.setShared(request.shared());

        complaintRepository.save(complaint);
        checklistService.initializeForComplaint(complaint);

        // Tracking ID: save ke baad id milti hai, usse banate hain (CMP-2026-000123)
        complaint.setTrackingId(String.format("CMP-%d-%06d", Year.now().getValue(), complaint.getId()));

        // Timeline ki pehli entry
        historyRepository.save(new ComplaintStatusHistory(
                complaint, null, ComplaintStatus.SUBMITTED, user,
                priorityReduced
                        ? "Complaint submitted with LOW priority because " + recentConfirmedMisuse
                                + " intentional-misuse cases were confirmed by an administrator in the last 90 days"
                        : "Complaint submitted"));

        if (initialAssignee != null) {
            complaint.setAssignedSupervisor(initialAssignee);
            complaint.setStatus(ComplaintStatus.ASSIGNED);
            historyRepository.save(new ComplaintStatusHistory(
                    complaint, ComplaintStatus.SUBMITTED, ComplaintStatus.ASSIGNED,
                    null, routingType == ComplaintRoutingType.DEPARTMENT_HOD
                            ? "Directly assigned to department HOD " + initialAssignee.getName()
                            : "Automatically assigned to supervisor " + initialAssignee.getName()));
        } else {
            historyRepository.save(new ComplaintStatusHistory(
                    complaint, ComplaintStatus.SUBMITTED, ComplaintStatus.SUBMITTED,
                    null, "No available supervisor is configured for this department; complaint remains unassigned"));
        }

        return ComplaintResponse.from(complaint);
    }

    // ------------------------------------------------------------------ Step 9: view, timeline, cancel

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> myComplaints(Long userId, ComplaintStatus status,
                                                        Priority priority, int page, int size) {
        Page<Complaint> complaints = complaintRepository.findSubmittedFiltered(
                userId, status, priority, pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<SharedComplaintResponse> sharedComplaints(AuthUser auth, ComplaintStatus status,
                                                                  Priority priority, int page, int size) {
        if (auth.role() != Role.USER) {
            throw AppException.forbidden("USER_REQUIRED", "Student access is required");
        }
        User user = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
        PageRequest request = pageRequest(page, size);
        if (user.getCampus() == null) {
            return PageResponse.from(Page.empty(request), SharedComplaintResponse::from);
        }
        Page<Complaint> complaints = complaintRepository.findSharedByCampus(
                user.getCampus().getId(), status, priority, request);
        return PageResponse.from(complaints, SharedComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> supervisorAssigned(AuthUser auth, ComplaintStatus status,
                                                              Priority priority, boolean criticalOnly,
                                                              boolean overdueOnly, boolean dueSoonOnly,
                                                              int page, int size) {
        if (auth.role() != Role.SUPERVISOR) {
            throw AppException.forbidden("SUPERVISOR_REQUIRED", "Supervisor access is required");
        }
        Instant now = Instant.now();
        Page<Complaint> complaints = complaintRepository.findSupervisorQueue(
                auth.id(), OPEN_STATUSES, status, priority, criticalOnly, overdueOnly, dueSoonOnly,
                now, now.plus(Duration.ofHours(24)), pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public WorkloadResponse supervisorWorkload(AuthUser auth) {
        if (auth.role() != Role.SUPERVISOR) {
            throw AppException.forbidden("SUPERVISOR_REQUIRED", "Supervisor access is required");
        }
        User supervisor = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
        long count = complaintRepository.countByAssignedSupervisorIdAndStatusIn(auth.id(), OPEN_STATUSES);
        return new WorkloadResponse(supervisor.getId(), supervisor.getName(), count);
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getByTrackingId(String trackingId, AuthUser auth) {
        return ComplaintResponse.from(findViewable(trackingId, auth));
    }

    @Transactional(readOnly = true)
    public List<TimelineEntryResponse> timeline(String trackingId, AuthUser auth) {
        Complaint complaint = findViewable(trackingId, auth);
        return historyRepository.findByComplaintIdOrderByCreatedAtAsc(complaint.getId())
                .stream().map(TimelineEntryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ComplaintProgressResponse progress(String trackingId, AuthUser auth) {
        Complaint complaint = findViewable(trackingId, auth);
        List<ComplaintStatusHistory> events =
                historyRepository.findByComplaintIdOrderByCreatedAtAsc(complaint.getId());
        java.util.Map<ComplaintStatus, Instant> reached = new java.util.EnumMap<>(ComplaintStatus.class);
        for (ComplaintStatusHistory event : events) {
            reached.putIfAbsent(event.getToStatus(), event.getCreatedAt());
        }
        ComplaintStatus effective = switch (complaint.getStatus()) {
            case REOPENED, WAITING_FOR_USER -> ComplaintStatus.IN_PROGRESS;
            default -> complaint.getStatus();
        };
        List<ComplaintStatus> stages = List.of(
                ComplaintStatus.SUBMITTED, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS,
                ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED);
        int currentIndex = stages.indexOf(effective);
        List<ComplaintProgressStepResponse> steps = stages.stream().map(stage -> {
            int index = stages.indexOf(stage);
            return new ComplaintProgressStepResponse(
                    switch (stage) {
                        case SUBMITTED -> "Submitted";
                        case ASSIGNED -> "Assigned";
                        case IN_PROGRESS -> "In Progress";
                        case RESOLVED -> "Resolved";
                        case CLOSED -> "Closed";
                        default -> stage.name();
                    },
                    stage, index < currentIndex || reached.containsKey(stage),
                    stage == effective, reached.get(stage));
        }).toList();
        return new ComplaintProgressResponse(complaint.getTrackingId(), complaint.getStatus(),
                complaint.getResolutionDueAt(), steps);
    }

    @Transactional
    public ComplaintResponse cancel(String trackingId, String reason, AuthUser auth) {
        // Sirf owner cancel kar sakta hai; baaki ko 404
        Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                .filter(c -> c.getSubmittedBy().getId().equals(auth.id()))
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));

        ComplaintStatus old = complaint.getStatus();
        if (old != ComplaintStatus.SUBMITTED && old != ComplaintStatus.ASSIGNED) {
            throw AppException.conflict("INVALID_STATUS_TRANSITION",
                    "A complaint can only be cancelled before work has started");
        }

        complaint.setStatus(ComplaintStatus.CANCELLED);
        String note = (reason == null || reason.isBlank())
                ? "Cancelled by user"
                : "Cancelled by user: " + reason.trim();
        historyRepository.save(new ComplaintStatusHistory(
                complaint, old, ComplaintStatus.CANCELLED, complaint.getSubmittedBy(), note));
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse forward(String trackingId, Long assigneeId, String note, AuthUser auth) {
        Complaint complaint = complaintRepository.findByTrackingIdForUpdate(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        requireStaffAccess(complaint, auth);

        if (!OPEN_STATUSES.contains(complaint.getStatus())) {
            throw AppException.conflict("COMPLAINT_NOT_OPEN",
                    "Only an open complaint can be forwarded");
        }

        User target = userRepository.findById(assigneeId)
                .filter(user -> user.getAccountStatus() == AccountStatus.ACTIVE)
                .filter(user -> auth.role() != Role.SUPERVISOR
                        || user.getRole() == Role.SUPERVISOR || user.getRole() == Role.ADMIN)
                .filter(user -> canReceive(complaint, user))
                .orElseThrow(() -> AppException.badRequest(
                        "INVALID_ASSIGNEE", "The selected assignee is not active or eligible for this department"));

        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setAssignedSupervisor(target);
        if (oldStatus == ComplaintStatus.SUBMITTED) {
            complaint.setStatus(ComplaintStatus.ASSIGNED);
        }
        String details = (note == null || note.isBlank()) ? "" : ": " + note.trim();
        historyRepository.save(new ComplaintStatusHistory(
                complaint, oldStatus, complaint.getStatus(), userFor(auth),
                "Complaint forwarded to " + target.getName() + " (" + target.getRole() + ")" + details));
        return ComplaintResponse.from(complaint);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> supervisorForwardTargets(Long complaintId, AuthUser auth) {
        if (auth.role() != Role.SUPERVISOR) {
            throw AppException.forbidden("SUPERVISOR_REQUIRED", "Supervisor access is required");
        }
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        requireStaffAccess(complaint, auth);
        return userRepository.findByRoleInAndAccountStatus(
                        List.of(Role.SUPERVISOR, Role.ADMIN), AccountStatus.ACTIVE)
                .stream()
                .filter(user -> canReceive(complaint, user))
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public ComplaintResponse reject(String trackingId, String reason, boolean suspectedMisuse, AuthUser auth) {
        Complaint complaint = complaintRepository.findByTrackingIdForUpdate(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        requireStaffAccess(complaint, auth);
        if (!OPEN_STATUSES.contains(complaint.getStatus())) {
            throw AppException.conflict("INVALID_STATUS_TRANSITION",
                    "Only an open complaint can be rejected or sent for admin review");
        }

        ComplaintStatus oldStatus = complaint.getStatus();
        ComplaintStatus nextStatus = suspectedMisuse
                ? ComplaintStatus.ADMIN_REVIEW
                : ComplaintStatus.REJECTED;
        complaint.setStatus(nextStatus);
        complaint.resetRejectionAppealUsed();
        String note = suspectedMisuse
                ? "Sent for admin review due to suspected intentional misuse: " + reason.trim()
                : "Complaint rejected: " + reason.trim();
        historyRepository.save(new ComplaintStatusHistory(
                complaint, oldStatus, nextStatus, userFor(auth), note));
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse appealRejection(String trackingId, String reason, AuthUser auth) {
        if (auth.role() != Role.USER) {
            throw AppException.forbidden("USER_REQUIRED", "Only the complainant can appeal a rejection");
        }
        Complaint complaint = complaintRepository.findByTrackingIdForUpdate(trackingId)
                .filter(c -> c.getSubmittedBy().getId().equals(auth.id()))
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (complaint.getStatus() != ComplaintStatus.REJECTED) {
            throw AppException.conflict("COMPLAINT_NOT_REJECTED",
                    "Only a rejected complaint can be appealed");
        }
        if (complaint.isRejectionAppealUsed()) {
            throw AppException.conflict("APPEAL_ALREADY_SUBMITTED",
                    "A review appeal has already been submitted for this rejection");
        }

        complaint.markRejectionAppealUsed();
        complaint.setStatus(ComplaintStatus.APPEAL_PENDING);
        historyRepository.save(new ComplaintStatusHistory(
                complaint, ComplaintStatus.REJECTED, ComplaintStatus.APPEAL_PENDING,
                userFor(auth), "Complainant requested a review: " + reason.trim()));
        return ComplaintResponse.from(complaint);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> adminReviewQueue(AuthUser auth, int page, int size) {
        requireAdmin(auth);
        List<Long> departmentIds = adminDepartmentIds(auth);
        boolean allDepartments = adminHasAllDepartments(auth);
        Page<Complaint> complaints = complaintRepository.findAdminReviewQueue(
                List.of(ComplaintStatus.ADMIN_REVIEW, ComplaintStatus.APPEAL_PENDING),
                departmentIds, auth.role() == Role.SUPER_ADMIN, allDepartments, pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional
    public ComplaintResponse decideReview(String trackingId, ComplaintReviewDecision decision,
                                          String reason, AuthUser auth) {
        requireAdmin(auth);
        if (decision == null) {
            throw AppException.badRequest("INVALID_REVIEW_DECISION", "A review decision is required");
        }
        Complaint complaint = complaintRepository.findByTrackingIdForUpdate(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (auth.role() != Role.SUPER_ADMIN && !adminCanView(complaint, auth.id())) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        if (complaint.getStatus() != ComplaintStatus.ADMIN_REVIEW
                && complaint.getStatus() != ComplaintStatus.APPEAL_PENDING) {
            throw AppException.conflict("COMPLAINT_NOT_PENDING_REVIEW",
                    "This complaint is not waiting for an admin review");
        }

        ComplaintStatus oldStatus = complaint.getStatus();
        if (decision == ComplaintReviewDecision.UPHOLD_REJECTION) {
            complaint.setStatus(ComplaintStatus.REJECTED);
            historyRepository.save(new ComplaintStatusHistory(
                    complaint, oldStatus, ComplaintStatus.REJECTED, userFor(auth),
                    "Administrator upheld the rejection after review: " + reason.trim()));
            return ComplaintResponse.from(complaint);
        }

        if (decision == ComplaintReviewDecision.CONFIRM_MISUSE) {
            Instant confirmedAt = Instant.now();
            complaint.setStatus(ComplaintStatus.REJECTED);
            complaint.confirmIntentionalMisuse(confirmedAt);
            historyRepository.save(new ComplaintStatusHistory(
                    complaint, oldStatus, ComplaintStatus.REJECTED, userFor(auth),
                    "Administrator confirmed intentional misuse: " + reason.trim()));
            return ComplaintResponse.from(complaint);
        }

        User newAssignee = assigneeForRouting(complaint.getRoutingType(), complaint.getDepartment());
        boolean overturnedMisuseConfirmation = complaint.getIntentionalMisuseConfirmedAt() != null;
        complaint.setStatus(ComplaintStatus.REOPENED);
        complaint.clearIntentionalMisuseConfirmation();
        complaint.setResolvedAt(null);
        complaint.setClosedAt(null);
        complaint.incrementReopenCount();
        complaint.setAssignedSupervisor(newAssignee);
        String assignment = newAssignee == null
                ? "No eligible assignee is available; complaint remains unassigned"
                : "Assigned to " + roleLabel(complaint.getRoutingType()) + " " + newAssignee.getName();
        String decisionNote = overturnedMisuseConfirmation
                ? "Prior intentional-misuse confirmation overturned; returned to work: " + reason.trim()
                : "Administrator returned complaint to work: " + reason.trim() + "; " + assignment;
        historyRepository.save(new ComplaintStatusHistory(
                complaint, oldStatus, ComplaintStatus.REOPENED, userFor(auth),
                decisionNote));
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse startWork(String trackingId, String note, AuthUser auth) {
        return transition(trackingId, ComplaintStatus.IN_PROGRESS,
                List.of(ComplaintStatus.ASSIGNED, ComplaintStatus.REOPENED), note, auth);
    }

    @Transactional
    public ComplaintResponse waitForUser(String trackingId, String note, AuthUser auth) {
        return transition(trackingId, ComplaintStatus.WAITING_FOR_USER,
                List.of(ComplaintStatus.IN_PROGRESS), note, auth);
    }

    @Transactional
    public ComplaintResponse resolve(String trackingId, String note, AuthUser auth) {
        Complaint candidate = findViewable(trackingId, auth);
        if (candidate.getStatus() != ComplaintStatus.IN_PROGRESS) {
            throw AppException.conflict("INVALID_STATUS_TRANSITION",
                    "Only an in-progress complaint can be resolved");
        }
        Instant workStartedAt = historyRepository
                .findTopByComplaintIdAndToStatusOrderByCreatedAtDesc(
                        candidate.getId(), ComplaintStatus.IN_PROGRESS)
                .map(history -> history.getCreatedAt())
                .orElse(null);
        long evidenceCount = attachmentRepository.countByComplaintIdAndPurposeAndDeletedAtIsNull(
                candidate.getId(), "COMPLAINT_EVIDENCE");
        long proofCount = workStartedAt == null ? 0
                : attachmentRepository.countByComplaintIdAndPurposeAndCreatedAtGreaterThanEqualAndDeletedAtIsNull(
                        candidate.getId(), "RESOLUTION_PROOF", workStartedAt);
        if (evidenceCount == 0 || proofCount == 0) {
            throw AppException.badRequest("BEFORE_AFTER_PHOTOS_REQUIRED",
                    "Upload a complaint evidence photo and a resolution proof photo before resolving");
        }
        checklistService.assertComplete(candidate.getId());
        if (note == null || note.isBlank()) {
            note = "Resolved with before-and-after photos";
        }
        Complaint complaint = transitionComplaint(trackingId, ComplaintStatus.RESOLVED,
                List.of(ComplaintStatus.IN_PROGRESS), note, auth);
        complaint.setResolvedAt(Instant.now());
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse confirmResolution(String trackingId, AuthUser auth) {
        Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                .filter(c -> c.getSubmittedBy().getId().equals(auth.id()))
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (complaint.getStatus() != ComplaintStatus.RESOLVED) {
            throw AppException.conflict("INVALID_STATUS_TRANSITION",
                    "Only a resolved complaint can be confirmed");
        }
        complaint.setStatus(ComplaintStatus.CLOSED);
        complaint.setClosedAt(Instant.now());
        historyRepository.save(new ComplaintStatusHistory(
                complaint, ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED,
                userFor(auth), "Resolution confirmed by complainant"));
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse reopen(String trackingId, String reason, AuthUser auth) {
        Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                .filter(c -> c.getSubmittedBy().getId().equals(auth.id()))
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (complaint.getStatus() != ComplaintStatus.RESOLVED
                && complaint.getStatus() != ComplaintStatus.CLOSED) {
            throw AppException.conflict("INVALID_STATUS_TRANSITION",
                    "Only a resolved or closed complaint can be reopened");
        }

        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.REOPENED);
        complaint.setClosedAt(null);
        complaint.setResolvedAt(null);
        complaint.incrementReopenCount();
        User newAssignee = assigneeForRouting(complaint.getRoutingType(), complaint.getDepartment());
        complaint.setAssignedSupervisor(newAssignee);
        String note = "Reopened by complainant: " + reason.trim();
        historyRepository.save(new ComplaintStatusHistory(
                complaint, oldStatus, ComplaintStatus.REOPENED, userFor(auth), note));
        if (newAssignee != null) {
            historyRepository.save(new ComplaintStatusHistory(
                    complaint, ComplaintStatus.REOPENED, ComplaintStatus.REOPENED,
                    null, "Reassigned to " + roleLabel(complaint.getRoutingType()) + " " + newAssignee.getName()));
        }
        return ComplaintResponse.from(complaint);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> unassigned(AuthUser auth, ComplaintStatus status,
                                                      Priority priority, int page, int size) {
        requireAdmin(auth);
        List<Long> departmentIds = adminDepartmentIds(auth);
        boolean allDepartments = adminHasAllDepartments(auth);
        Page<Complaint> complaints = complaintRepository.findAdminUnassigned(
                OPEN_STATUSES, status, priority, departmentIds, auth.role() == Role.SUPER_ADMIN, allDepartments,
                pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> departmentComplaints(
            AuthUser auth, Long requestedDepartmentId, ComplaintStatus status, Priority priority,
            int page, int size) {
        requireAdmin(auth);
        List<Long> departmentIds = adminDepartmentIds(auth);
        boolean allDepartments = adminHasAllDepartments(auth);
        Long departmentFilter = auth.role() == Role.SUPER_ADMIN ? requestedDepartmentId : null;
        Page<Complaint> complaints = complaintRepository.findAdminDepartmentComplaints(
                departmentFilter, departmentIds, status, priority,
                auth.role() == Role.SUPER_ADMIN, allDepartments, pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<SuperAdminComplaintResponse> allForSuperAdmin(
            AuthUser auth, ComplaintStatus status, Priority priority, Long departmentId,
            int page, int size) {
        if (auth.role() != Role.SUPER_ADMIN) {
            throw AppException.forbidden("SUPER_ADMIN_REQUIRED",
                    "Super Admin access is required");
        }
        PageRequest request = pageRequest(page, size);
        PageRequest newestFirst = PageRequest.of(request.getPageNumber(), request.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Complaint> complaints = complaintRepository.findAllForSuperAdmin(
                status, priority, departmentId, newestFirst);
        return PageResponse.from(complaints, SuperAdminComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> adminAtRisk(AuthUser auth, int withinHours,
                                                       int page, int size) {
        requireAdmin(auth);
        if (withinHours < 1 || withinHours > 168) {
            throw AppException.badRequest("INVALID_RISK_WINDOW",
                    "withinHours must be between 1 and 168");
        }
        Instant now = Instant.now();
        List<Long> departmentIds = adminDepartmentIds(auth);
        boolean allDepartments = adminHasAllDepartments(auth);
        Page<Complaint> complaints = complaintRepository.findAdminAtRisk(
                OPEN_STATUSES, now, now.plus(Duration.ofHours(withinHours)),
                departmentIds, auth.role() == Role.SUPER_ADMIN, allDepartments, pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintResponse> assignedTo(Long userId, ComplaintStatus status,
                                                      Priority priority, int page, int size, AuthUser auth) {
        requireAdmin(auth);
        List<Long> departmentIds = adminDepartmentIds(auth);
        boolean allDepartments = adminHasAllDepartments(auth);
        Page<Complaint> complaints = complaintRepository.findAdminAssigned(
                userId, OPEN_STATUSES, status, priority, departmentIds, auth.role() == Role.SUPER_ADMIN,
                allDepartments, pageRequest(page, size));
        return PageResponse.from(complaints, ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> eligibleAssignees(Long complaintId, AuthUser auth) {
        requireAdmin(auth);
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (auth.role() != Role.SUPER_ADMIN && !adminCanView(complaint, auth.id())) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        return userRepository.findByRoleInAndAccountStatus(
                        List.of(Role.SUPERVISOR, Role.ADMIN, Role.SUPER_ADMIN), AccountStatus.ACTIVE)
                .stream()
                .filter(user -> canReceive(complaint, user))
                .map(UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse adminDashboard(AuthUser auth) {
        requireAdmin(auth);
        List<Complaint> visible = complaintRepository.findByStatusIn(OPEN_STATUSES).stream()
                .filter(complaint -> auth.role() == Role.SUPER_ADMIN || adminCanView(complaint, auth.id()))
                .toList();
        long unassigned = visible.stream().filter(c -> c.getAssignedSupervisor() == null).count();
        long responseBreaches = visible.stream().filter(complaint -> complaint.isResponseBreached()).count();
        long resolutionBreaches = visible.stream().filter(complaint -> complaint.isResolutionBreached()).count();
        List<WorkloadResponse> workload = userRepository
                .findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE)
                .stream()
                .map(supervisor -> {
                    long count = complaintRepository.findByAssignedSupervisorIdAndStatusInOrderByCreatedAtAsc(
                                    supervisor.getId(), OPEN_STATUSES)
                            .stream()
                            .filter(complaint -> auth.role() == Role.SUPER_ADMIN
                                    || adminCanView(complaint, auth.id()))
                            .count();
                    return new WorkloadResponse(supervisor.getId(), supervisor.getName(), count);
                })
                .toList();
        return new AdminDashboardResponse(unassigned, responseBreaches, resolutionBreaches, workload);
    }

    @Transactional(readOnly = true)
    public List<TimelineEntryResponse> auditLogs(String trackingId, int page, int size, AuthUser auth) {
        requireAdmin(auth);
        if (trackingId != null && !trackingId.isBlank()) {
            Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                    .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
            if (auth.role() != Role.SUPER_ADMIN && !adminCanView(complaint, auth.id())) {
                throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
            }
            return historyRepository.findByComplaintIdOrderByCreatedAtAsc(complaint.getId())
                    .stream().map(TimelineEntryResponse::from).toList();
        }
        PageRequest pageRequest = PageRequest.of(page, size);
        User admin = auth.role() == Role.ADMIN
                ? userRepository.findById(auth.id())
                    .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"))
                : null;
        if (auth.role() == Role.SUPER_ADMIN) {
            return historyRepository.findAllByOrderByCreatedAtDesc(pageRequest)
                    .stream().map(TimelineEntryResponse::from).toList();
        }
        if (admin == null) {
            throw AppException.unauthorized("USER_NOT_FOUND", "Administrator account was not found");
        }
        Set<Long> departmentIds = admin.getAssignedDepartments().stream()
                .map(Department::getId).collect(java.util.stream.Collectors.toSet());
        if (admin.getDepartment() != null) departmentIds.add(admin.getDepartment().getId());
        if (departmentIds.isEmpty() && !admin.hasAllDepartments()) {
            return historyRepository.findForUnrestrictedDepartments(pageRequest)
                    .stream().map(TimelineEntryResponse::from).toList();
        }
        if (admin.hasAllDepartments()) {
            return historyRepository.findAllByOrderByCreatedAtDesc(pageRequest)
                    .stream().map(TimelineEntryResponse::from).toList();
        }
        return historyRepository.findForDepartmentAdmin(departmentIds, pageRequest)
                .stream().map(TimelineEntryResponse::from).toList();
    }

    @Transactional
    public ComplaintResponse adminReassign(String trackingId, Long assigneeId, String note, AuthUser auth) {
        requireAdmin(auth);
        return forward(trackingId, assigneeId, note, auth);
    }

    @Transactional
    public ComplaintResponse adminChangePriority(String trackingId, Priority newPriority, AuthUser auth) {
        requireAdmin(auth);
        Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (auth.role() != Role.SUPER_ADMIN && !adminCanView(complaint, auth.id())) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        Priority oldPriority = complaint.getPriority();
        if (oldPriority == newPriority) {
            return ComplaintResponse.from(complaint);
        }
        complaint.setPriority(newPriority);
        historyRepository.save(new ComplaintStatusHistory(
                complaint, complaint.getStatus(), complaint.getStatus(), userFor(auth),
                "Priority changed from " + oldPriority + " to " + newPriority));
        return ComplaintResponse.from(complaint);
    }

    // Complaint milti hai sirf tab jab dekhne ka haq ho, warna 404
    public Complaint findViewable(String trackingId, AuthUser auth) {
        Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (!canView(complaint, auth)) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        return complaint;
    }

    @Transactional(readOnly = true)
    public boolean canViewComplaint(Complaint complaint, AuthUser auth) {
        return canView(complaint, auth);
    }

    @Transactional(readOnly = true)
    public boolean canAdminViewComplaint(Complaint complaint, AuthUser auth) {
        return (auth.role() == Role.SUPER_ADMIN)
                || (auth.role() == Role.ADMIN && adminCanView(complaint, auth.id()));
    }

    @Transactional(readOnly = true)
    public void requireAdminCanViewComplaint(Complaint complaint, AuthUser auth) {
        requireAdmin(auth);
        if (!canAdminViewComplaint(complaint, auth)) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
    }

    @Transactional(readOnly = true)
    public Complaint findViewable(Long complaintId, AuthUser auth) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (!canView(complaint, auth)) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        return complaint;
    }

    @Transactional
    public Complaint findViewableForUpdate(Long complaintId, AuthUser auth) {
        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        if (!canView(complaint, auth)) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        return complaint;
    }

    private boolean canView(Complaint complaint, AuthUser auth) {
        if (Objects.equals(complaint.getSubmittedBy().getId(), auth.id())) {
            return true; // apni complaint
        }
        return switch (auth.role()) {
            case SUPER_ADMIN -> true;
            case ADMIN -> adminCanView(complaint, auth.id());
            case SUPERVISOR -> complaint.getAssignedSupervisor() != null
                    && complaint.getAssignedSupervisor().getId().equals(auth.id());
            case USER -> false;
        };
    }

    private boolean adminCanView(Complaint complaint, Long adminId) {
        User admin = userRepository.findById(adminId).orElse(null);
        if (admin == null) {
            return false;
        }
        Department complaintDept = complaint.getDepartment();
        boolean assigned = userHandlesDepartment(admin, complaintDept);
        if (complaintDept.isRestricted()) {
            return assigned;
        }
        if (complaint.getRoutingType() == ComplaintRoutingType.DEPARTMENT_HOD) {
            return assigned;
        }
        return true;
    }

    private ComplaintResponse transition(String trackingId, ComplaintStatus target,
                                         List<ComplaintStatus> allowed, String note, AuthUser auth) {
        return ComplaintResponse.from(transitionComplaint(trackingId, target, allowed, note, auth));
    }

    private Complaint transitionComplaint(String trackingId, ComplaintStatus target,
                                          List<ComplaintStatus> allowed, String note, AuthUser auth) {
        Complaint complaint = complaintRepository.findByTrackingId(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        requireStaffAccess(complaint, auth);
        ComplaintStatus oldStatus = complaint.getStatus();
        if (!allowed.contains(oldStatus)) {
            throw AppException.conflict("INVALID_STATUS_TRANSITION",
                    "The complaint cannot move from " + oldStatus + " to " + target);
        }
        complaint.setStatus(target);
        if (target == ComplaintStatus.RESOLVED) {
            complaint.setResolvedAt(Instant.now());
        }
        String message = note == null || note.isBlank() ? "Status changed by staff" : note.trim();
        historyRepository.save(new ComplaintStatusHistory(
                complaint, oldStatus, target, userFor(auth), message));
        return complaint;
    }

    private void requireStaffAccess(Complaint complaint, AuthUser auth) {
        if (auth.role() == Role.SUPER_ADMIN) {
            return;
        }
        if (auth.role() == Role.ADMIN && adminCanView(complaint, auth.id())) {
            return;
        }
        if (auth.role() == Role.SUPERVISOR && complaint.getAssignedSupervisor() != null
                && complaint.getAssignedSupervisor().getId().equals(auth.id())) {
            return;
        }
        throw AppException.forbidden("COMPLAINT_ACTION_NOT_ALLOWED",
                "Only the assigned staff member or an authorized administrator can manage this complaint");
    }

    private void requireAdmin(AuthUser auth) {
        if (auth.role() != Role.ADMIN && auth.role() != Role.SUPER_ADMIN) {
            throw AppException.forbidden("ADMIN_REQUIRED", "Administrator access is required");
        }
    }

    private List<Long> adminDepartmentIds(AuthUser auth) {
        if (auth.role() == Role.SUPER_ADMIN) return List.of(-1L);
        User admin = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
        Set<Long> ids = admin.getAssignedDepartments().stream().map(Department::getId)
                .collect(java.util.stream.Collectors.toSet());
        if (admin.getDepartment() != null) ids.add(admin.getDepartment().getId());
        return ids.isEmpty() ? List.of(-1L) : List.copyOf(ids);
    }

    private boolean adminHasAllDepartments(AuthUser auth) {
        if (auth.role() == Role.SUPER_ADMIN) return true;
        return userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"))
                .hasAllDepartments();
    }

    private PageRequest pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw AppException.badRequest("INVALID_PAGE",
                    "Page must be non-negative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size);
    }

    public User departmentHeadFor(Department department) {
        User responsible = department.getDefaultResponsibleAdmin();
        return responsible != null && responsible.getRole() == Role.ADMIN
                && responsible.getAccountStatus() == AccountStatus.ACTIVE
                && userHandlesDepartment(responsible, department) ? responsible : null;
    }

    public User assigneeForRouting(ComplaintRoutingType routingType, Department department) {
        return routingType == ComplaintRoutingType.DEPARTMENT_HOD
                ? departmentHeadFor(department) : leastLoadedSupervisor(department);
    }

    private User leastLoadedSupervisor(Department department) {
        return userRepository.findByRoleAndAccountStatus(Role.SUPERVISOR, AccountStatus.ACTIVE)
                .stream()
                .filter(User::isAvailableForAssignment)
                .filter(user -> GENERAL_INFRASTRUCTURE_DEPARTMENT_NAMES.contains(department.getName())
                        ? !department.isRestricted() && isGeneralInfrastructureSupervisor(user)
                        : userHandlesDepartment(user, department))
                .min(Comparator
                        .comparingLong((User user) -> complaintRepository.countByAssignedSupervisorIdAndStatusNotIn(
                                user.getId(), List.of(ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED,
                                        ComplaintStatus.CANCELLED, ComplaintStatus.REJECTED,
                                        ComplaintStatus.ADMIN_REVIEW, ComplaintStatus.APPEAL_PENDING)))
                        .thenComparingLong(User::getId))
                .orElse(null);
    }

    private boolean isGeneralInfrastructureSupervisor(User user) {
        return GENERAL_INFRASTRUCTURE_DEPARTMENT_NAMES.stream()
                .allMatch(name -> user.getAssignedDepartments().stream()
                        .anyMatch(assigned -> assigned.getName().equalsIgnoreCase(name)));
    }

    private String roleLabel(ComplaintRoutingType routingType) {
        return routingType == ComplaintRoutingType.DEPARTMENT_HOD ? "department HOD" : "supervisor";
    }

    private boolean canReceive(Complaint complaint, User user) {
        if (user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        if (user.getRole() == Role.SUPERVISOR
                && complaint.getRoutingType() == ComplaintRoutingType.SUPERVISOR) {
            return userHandlesDepartment(user, complaint.getDepartment())
                    && !complaint.getDepartment().isRestricted();
        }
        if (user.getRole() == Role.ADMIN) {
            if (complaint.getRoutingType() == ComplaintRoutingType.DEPARTMENT_HOD
                    || complaint.getDepartment().isRestricted()) {
                return userHandlesDepartment(user, complaint.getDepartment());
            }
            return true;
        }
        return false;
    }

    private boolean userHandlesDepartment(User user, Department department) {
        if (department == null) {
            return false;
        }
        if (user.getDepartment() != null
                && Objects.equals(user.getDepartment().getId(), department.getId())) {
            return true;
        }
        if (user.hasAllDepartments()) return true;
        return user.getAssignedDepartments().stream()
                .anyMatch(assigned -> Objects.equals(assigned.getId(), department.getId()));
    }

    private User userFor(AuthUser auth) {
        return userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
    }

    // ------------------------------------------------------------------ helpers

    /*
     * Priority ka rule:
     *  1. Category "forceCritical" ho (exposed wiring, fire...) -> hamesha CRITICAL
     *  2. Warna user ka bataya priority sirf upar (zyada urgent) le ja sakta hai, neeche nahi
     *  3. User khud CRITICAL nahi maang sakta, uska maximum HIGH hai
     */
    private Priority decidePriority(Category category, Priority requested) {
        if (category.isForceCritical()) {
            return Priority.CRITICAL;
        }
        Priority result = category.getDefaultPriority();
        if (requested != null) {
            Priority capped = (requested == Priority.CRITICAL) ? Priority.HIGH : requested;
            if (capped.ordinal() < result.ordinal()) { // enum order: CRITICAL, HIGH, MEDIUM, LOW
                result = capped;
            }
        }
        return result;
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}