package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.ChecklistItemRequest;
import com.campusResolve.dto.ChecklistStepResponse;
import com.campusResolve.entity.Category;
import com.campusResolve.entity.CategoryChecklistItem;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintChecklistStep;
import com.campusResolve.entity.User;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.CategoryChecklistItemRepository;
import com.campusResolve.repository.ComplaintChecklistStepRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ComplaintChecklistService {
    private final CategoryChecklistItemRepository categoryItems;
    private final ComplaintChecklistStepRepository complaintSteps;
    private final UserRepository userRepository;

    public ComplaintChecklistService(CategoryChecklistItemRepository categoryItems,
                                     ComplaintChecklistStepRepository complaintSteps,
                                     UserRepository userRepository) {
        this.categoryItems = categoryItems;
        this.complaintSteps = complaintSteps;
        this.userRepository = userRepository;
    }

    @Transactional
    public void initializeForComplaint(Complaint complaint) {
        List<CategoryChecklistItem> items =
                categoryItems.findByCategoryIdAndActiveTrueOrderByDisplayOrderAsc(
                        complaint.getCategory().getId());
        if (items.isEmpty()) {
            return;
        }
        complaintSteps.saveAll(items.stream()
                .map(item -> new ComplaintChecklistStep(
                        complaint, item.getLabel(), item.getDisplayOrder()))
                .toList());
    }

    @Transactional(readOnly = true)
    public List<ChecklistStepResponse> getChecklist(Complaint complaint) {
        return complaintSteps.findByComplaintIdOrderByDisplayOrderAsc(complaint.getId())
                .stream().map(ChecklistStepResponse::from).toList();
    }

    @Transactional
    public List<ChecklistStepResponse> setCompletion(Complaint complaint, Long stepId,
                                                     boolean completed, AuthUser auth) {
        requireStaff(auth);
        ComplaintChecklistStep step = complaintSteps.findById(stepId)
                .filter(item -> item.getComplaint().getId().equals(complaint.getId()))
                .orElseThrow(() -> AppException.notFound("CHECKLIST_STEP_NOT_FOUND",
                        "Checklist step was not found"));
        User actor = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
        if (completed) {
            step.complete(actor);
        } else {
            step.reopen();
        }
        return getChecklist(complaint);
    }

    @Transactional(readOnly = true)
    public void assertComplete(Long complaintId) {
        if (complaintSteps.countByComplaintIdAndCompletedAtIsNull(complaintId) > 0) {
            throw AppException.conflict("RESOLUTION_CHECKLIST_INCOMPLETE",
                    "Complete all resolution checklist steps before resolving this complaint");
        }
    }

    @Transactional
    public List<ChecklistStepResponse> replaceCategoryChecklist(Category category,
                                                                List<ChecklistItemRequest> requests) {
        if (requests == null) {
            throw AppException.badRequest("INVALID_CHECKLIST", "A checklist item list is required");
        }
        if (requests.size() > 30) {
            throw AppException.badRequest("INVALID_CHECKLIST", "A category can have at most 30 checklist items");
        }
        List<CategoryChecklistItem> existing =
                categoryItems.findByCategoryIdOrderByDisplayOrderAsc(category.getId());
        existing.forEach(item -> item.setActive(false));
        List<CategoryChecklistItem> created = new java.util.ArrayList<>();
        for (int index = 0; index < requests.size(); index++) {
            String label = requests.get(index).label().trim();
            if (label.isBlank()) {
                throw AppException.badRequest("INVALID_CHECKLIST", "Checklist labels cannot be blank");
            }
            created.add(new CategoryChecklistItem(category, label, index + 1));
        }
        categoryItems.saveAll(created);
        return created.stream().map(ChecklistStepResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ChecklistStepResponse> categoryChecklist(Category category) {
        return categoryItems.findByCategoryIdAndActiveTrueOrderByDisplayOrderAsc(category.getId())
                .stream().map(ChecklistStepResponse::from).toList();
    }

    private void requireStaff(AuthUser auth) {
        if (auth.role() != Role.SUPERVISOR && auth.role() != Role.ADMIN
                && auth.role() != Role.SUPER_ADMIN) {
            throw AppException.forbidden("STAFF_REQUIRED", "Staff access is required");
        }
    }
}
