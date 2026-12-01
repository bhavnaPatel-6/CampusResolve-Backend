package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.ComplaintUpvoteResponse;
import com.campusResolve.dto.DuplicateCheckRequest;
import com.campusResolve.dto.DuplicateComplaintResponse;
import com.campusResolve.entity.Category;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintUpvote;
import com.campusResolve.entity.User;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintUpvoteRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ComplaintEngagementService {

    private static final List<ComplaintStatus> OPEN_STATUSES = List.of(
            ComplaintStatus.SUBMITTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.WAITING_FOR_USER,
            ComplaintStatus.REOPENED);
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "from", "this", "that", "there", "have",
            "has", "not", "are", "was", "were", "issue", "problem", "please", "near");
    private static final int CANDIDATE_LOOKBACK_DAYS = 7;
    private static final int MAX_CANDIDATES = 100;
    private static final int MAX_MATCHES = 10;
    private static final int MIN_SHARED_KEYWORDS = 2;
    private static final double MIN_KEYWORD_OVERLAP = 0.35;

    private final ComplaintRepository complaintRepository;
    private final ComplaintUpvoteRepository upvoteRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;

    public ComplaintEngagementService(ComplaintRepository complaintRepository,
                                     ComplaintUpvoteRepository upvoteRepository,
                                     CategoryRepository categoryRepository,
                                     LocationRepository locationRepository,
                                     UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.upvoteRepository = upvoteRepository;
        this.categoryRepository = categoryRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<DuplicateComplaintResponse> findPossibleDuplicates(DuplicateCheckRequest request, AuthUser auth) {
        requireUserRole(auth);
        User user = findUser(auth.id());
        Category category = categoryRepository.findById(request.categoryId())
            .filter(candidate -> candidate.isActive())
                .orElseThrow(() -> AppException.badRequest("INVALID_CATEGORY", "Category not found"));

        if (request.locationId() != null
                && locationRepository.findById(request.locationId()).filter(location -> location.isActive()).isEmpty()) {
            throw AppException.badRequest("INVALID_LOCATION", "Location not found");
        }
        if (user.getCampus() == null || category.isRestricted() || category.getDepartment().isRestricted()) {
            return List.of();
        }

        Instant createdAfter = Instant.now().minus(Duration.ofDays(CANDIDATE_LOOKBACK_DAYS));
        Set<String> requestKeywords = keywords(request.title() + " " + request.description());
        if (requestKeywords.size() < MIN_SHARED_KEYWORDS) {
            return List.of();
        }

        return complaintRepository.findDuplicateCandidates(
                        user.getCampus().getId(), user.getId(), category.getId(), request.locationId(),
                        OPEN_STATUSES, createdAfter, PageRequest.of(0, MAX_CANDIDATES))
                .stream()
                .map(complaint -> new ScoredComplaint(
                        complaint, keywordOverlap(requestKeywords,
                        keywords(complaint.getTitle() + " " + complaint.getDescription()))))
                .filter(candidate -> candidate.overlap() >= MIN_KEYWORD_OVERLAP)
                .sorted(Comparator.comparingDouble((ScoredComplaint candidate) -> candidate.overlap()).reversed()
                        .thenComparing(candidate -> candidate.complaint().getCreatedAt(),
                                Comparator.reverseOrder()))
                .limit(MAX_MATCHES)
                .map(candidate -> {
                    Complaint complaint = candidate.complaint();
                    return DuplicateComplaintResponse.from(
                            complaint,
                            upvoteRepository.countByComplaintId(complaint.getId()),
                            upvoteRepository.existsByComplaintIdAndUserId(complaint.getId(), user.getId()));
                })
                .toList();
    }

    @Transactional
    public ComplaintUpvoteResponse upvote(String trackingId, AuthUser auth) {
        requireUserRole(auth);
        Complaint complaint = findEligibleComplaintForUpdate(trackingId, auth.id());
        User user = findUser(auth.id());

        if (complaint.getSubmittedBy().getId().equals(user.getId())) {
            throw AppException.forbidden("CANNOT_UPVOTE_OWN_COMPLAINT",
                    "You cannot upvote your own complaint");
        }
        if (!upvoteRepository.existsByComplaintIdAndUserId(complaint.getId(), user.getId())) {
            upvoteRepository.saveAndFlush(new ComplaintUpvote(complaint, user));
        }
        return new ComplaintUpvoteResponse(
                complaint.getTrackingId(), upvoteRepository.countByComplaintId(complaint.getId()), true);
    }

    @Transactional
    public ComplaintUpvoteResponse removeUpvote(String trackingId, AuthUser auth) {
        requireUserRole(auth);
        Complaint complaint = findEligibleComplaintForUpdate(trackingId, auth.id());
        upvoteRepository.findByComplaintIdAndUserId(complaint.getId(), auth.id())
                .ifPresent(upvoteRepository::delete);
        return new ComplaintUpvoteResponse(
                complaint.getTrackingId(),
                upvoteRepository.countByComplaintId(complaint.getId()),
                false);
    }

    private Complaint findEligibleComplaintForUpdate(String trackingId, Long userId) {
        Complaint complaint = complaintRepository.findByTrackingIdForUpdate(trackingId)
                .orElseThrow(() -> AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found"));
        User user = findUser(userId);
        if (user.getCampus() == null || user.getCampus().getId() == null
                || complaint.getSubmittedBy().getCampus() == null
                || !user.getCampus().getId().equals(complaint.getSubmittedBy().getCampus().getId())
                || !complaint.isShared()
                || complaint.getDepartment().isRestricted()
                || complaint.getCategory().isRestricted()) {
            throw AppException.notFound("COMPLAINT_NOT_FOUND", "Complaint was not found");
        }
        if (!OPEN_STATUSES.contains(complaint.getStatus())) {
            throw AppException.conflict("COMPLAINT_NOT_OPEN", "Only open complaints can be upvoted");
        }
        return complaint;
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
    }

    private void requireUserRole(AuthUser auth) {
        if (auth.role() != Role.USER) {
            throw AppException.forbidden("USER_REQUIRED", "Student access is required");
        }
    }

    private Set<String> keywords(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() >= 3 && !STOP_WORDS.contains(word))
                .collect(Collectors.toSet());
    }

    private double keywordOverlap(Set<String> requestKeywords, Set<String> complaintKeywords) {
        if (requestKeywords.isEmpty() || complaintKeywords.isEmpty()) {
            return 0;
        }
        long commonKeywords = requestKeywords.stream().filter(complaintKeywords::contains).count();
        if (commonKeywords < MIN_SHARED_KEYWORDS) {
            return 0;
        }
        return (double) commonKeywords / Math.min(requestKeywords.size(), complaintKeywords.size());
    }

    private record ScoredComplaint(Complaint complaint, double overlap) {
    }
}
