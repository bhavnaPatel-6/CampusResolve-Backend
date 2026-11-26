package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.DuplicateCheckRequest;
import com.campusResolve.entity.Category;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.Location;
import com.campusResolve.entity.User;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.ComplaintUpvoteRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ComplaintEngagementServiceTest {

    private ComplaintRepository complaintRepository;
    private ComplaintUpvoteRepository upvoteRepository;
    private CategoryRepository categoryRepository;
    private LocationRepository locationRepository;
    private UserRepository userRepository;
    private ComplaintEngagementService service;

    @BeforeEach
    void setUp() {
        complaintRepository = mock(ComplaintRepository.class);
        upvoteRepository = mock(ComplaintUpvoteRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        locationRepository = mock(LocationRepository.class);
        userRepository = mock(UserRepository.class);
        service = new ComplaintEngagementService(complaintRepository, upvoteRepository,
                categoryRepository, locationRepository, userRepository);
    }

    @Test
    void duplicateCheckReturnsOnlyTextuallySimilarCandidateSummaries() {
        User user = mock(User.class);
        Location campus = mock(Location.class);
        when(campus.getId()).thenReturn(50L);
        when(user.getId()).thenReturn(10L);
        when(user.getCampus()).thenReturn(campus);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));

        Department department = mock(Department.class);
        when(department.isRestricted()).thenReturn(false);
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(4L);
        when(category.isActive()).thenReturn(true);
        when(category.isRestricted()).thenReturn(false);
        when(category.getDepartment()).thenReturn(department);
        when(categoryRepository.findById(4L)).thenReturn(Optional.of(category));

        Complaint candidate = mock(Complaint.class);
        Category candidateCategory = mock(Category.class);
        when(candidateCategory.getName()).thenReturn("Plumbing");
        when(candidate.getId()).thenReturn(90L);
        when(candidate.getTrackingId()).thenReturn("CMP-2026-000090");
        when(candidate.getTitle()).thenReturn("Water pipe leakage");
        when(candidate.getDescription()).thenReturn("Leakage near the library washroom");
        when(candidate.getStatus()).thenReturn(ComplaintStatus.ASSIGNED);
        when(candidate.getPriority()).thenReturn(Priority.HIGH);
        when(candidate.getCategory()).thenReturn(candidateCategory);
        when(candidate.getCreatedAt()).thenReturn(Instant.now());
        when(complaintRepository.findDuplicateCandidates(eq(50L), eq(10L), eq(4L), eq(null),
                anyCollection(), any(Instant.class), any(PageRequest.class))).thenReturn(List.of(candidate));
        when(upvoteRepository.countByComplaintId(90L)).thenReturn(2L);
        when(upvoteRepository.existsByComplaintIdAndUserId(90L, 10L)).thenReturn(false);

        var matches = service.findPossibleDuplicates(
                new DuplicateCheckRequest("Water pipe problem", "Leakage near library building", 4L, null),
                new AuthUser(10L, "user@example.test", Role.USER));

        assertEquals(1, matches.size());
        assertEquals("CMP-2026-000090", matches.get(0).trackingId());
        assertEquals(2, matches.get(0).upvoteCount());
        assertFalse(matches.get(0).upvotedByMe());
    }

    @Test
    void upvoteIsIdempotentAndDoesNotSaveAnotherVote() {
        User user = mock(User.class);
        Location campus = mock(Location.class);
        when(campus.getId()).thenReturn(50L);
        when(user.getId()).thenReturn(10L);
        when(user.getCampus()).thenReturn(campus);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));

        User owner = mock(User.class);
        when(owner.getId()).thenReturn(20L);
        when(owner.getCampus()).thenReturn(campus);
        Department department = mock(Department.class);
        Category category = mock(Category.class);
        Complaint complaint = mock(Complaint.class);
        when(complaint.getId()).thenReturn(90L);
        when(complaint.getTrackingId()).thenReturn("CMP-2026-000090");
        when(complaint.getSubmittedBy()).thenReturn(owner);
        when(complaint.getStatus()).thenReturn(ComplaintStatus.ASSIGNED);
        when(complaint.isShared()).thenReturn(true);
        when(complaint.getDepartment()).thenReturn(department);
        when(department.isRestricted()).thenReturn(false);
        when(complaint.getCategory()).thenReturn(category);
        when(category.isRestricted()).thenReturn(false);
        when(complaintRepository.findByTrackingIdForUpdate("CMP-2026-000090"))
                .thenReturn(Optional.of(complaint));
        when(upvoteRepository.existsByComplaintIdAndUserId(90L, 10L)).thenReturn(true);
        when(upvoteRepository.countByComplaintId(90L)).thenReturn(3L);

        var response = service.upvote("CMP-2026-000090",
                new AuthUser(10L, "user@example.test", Role.USER));

        assertEquals(3, response.upvoteCount());
        assertTrue(response.upvoted());
        verify(upvoteRepository, never()).saveAndFlush(any());
        verify(complaintRepository).findByTrackingIdForUpdate("CMP-2026-000090");
    }

    @Test
    void complaintOwnerCannotUpvoteOwnComplaint() {
        User owner = mock(User.class);
        Location campus = mock(Location.class);
        when(campus.getId()).thenReturn(50L);
        when(owner.getId()).thenReturn(10L);
        when(owner.getCampus()).thenReturn(campus);
        when(userRepository.findById(10L)).thenReturn(Optional.of(owner));

        Department department = mock(Department.class);
        Category category = mock(Category.class);
        Complaint complaint = mock(Complaint.class);
        when(complaint.getId()).thenReturn(90L);
        when(complaint.getSubmittedBy()).thenReturn(owner);
        when(complaint.getStatus()).thenReturn(ComplaintStatus.ASSIGNED);
        when(complaint.isShared()).thenReturn(true);
        when(complaint.getDepartment()).thenReturn(department);
        when(department.isRestricted()).thenReturn(false);
        when(complaint.getCategory()).thenReturn(category);
        when(category.isRestricted()).thenReturn(false);
        when(complaintRepository.findByTrackingIdForUpdate("CMP-2026-000090"))
                .thenReturn(Optional.of(complaint));

        assertThrows(AppException.class, () -> service.upvote("CMP-2026-000090",
                new AuthUser(10L, "user@example.test", Role.USER)));
        verify(upvoteRepository, never()).saveAndFlush(any());
    }
}
