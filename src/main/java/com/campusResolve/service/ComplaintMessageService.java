package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.CreateMessageRequest;
import com.campusResolve.dto.MessageResponse;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintMessage;
import com.campusResolve.entity.ComplaintStatusHistory;
import com.campusResolve.entity.User;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.MessageVisibility;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.ComplaintMessageRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ComplaintMessageService {

    private final ComplaintService complaintService;
    private final ComplaintMessageRepository messageRepository;
    private final ComplaintStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public ComplaintMessageService(ComplaintService complaintService,
                                   ComplaintMessageRepository messageRepository,
                                   ComplaintStatusHistoryRepository historyRepository,
                                   UserRepository userRepository) {
        this.complaintService = complaintService;
        this.messageRepository = messageRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public MessageResponse add(String trackingId, CreateMessageRequest request, AuthUser auth) {
        // Jo complaint dekh nahi sakta use 404 milta hai
        Complaint complaint = complaintService.findViewable(trackingId, auth);

        ComplaintStatus status = complaint.getStatus();
        if (status == ComplaintStatus.CLOSED || status == ComplaintStatus.CANCELLED) {
            throw AppException.conflict("COMPLAINT_NOT_OPEN",
                    "Messages cannot be added to a closed or cancelled complaint");
        }

        boolean staff = isStaff(auth);
        MessageVisibility visibility = (request.visibility() == null)
                ? MessageVisibility.PUBLIC : request.visibility();
        if (visibility == MessageVisibility.INTERNAL && !staff) {
            throw AppException.forbidden("INTERNAL_NOTE_NOT_ALLOWED", "Only staff can add internal notes");
        }

        User author = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));

        ComplaintMessage message = new ComplaintMessage(complaint, author, request.body().trim(), visibility);
        messageRepository.save(message);

        if (visibility == MessageVisibility.PUBLIC) {
            if (staff && complaint.getFirstResponseAt() == null) {
                complaint.setFirstResponseAt(Instant.now()); // response SLA poori hui
            }
            if (!staff && status == ComplaintStatus.WAITING_FOR_USER) {
                complaint.setStatus(ComplaintStatus.IN_PROGRESS);
                historyRepository.save(new ComplaintStatusHistory(
                        complaint, ComplaintStatus.WAITING_FOR_USER, ComplaintStatus.IN_PROGRESS,
                        author, "User replied"));
            }
        }
        return MessageResponse.from(message);
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> list(String trackingId, AuthUser auth) {
        Complaint complaint = complaintService.findViewable(trackingId, auth);

        // Student ko sirf PUBLIC, staff ko sab
        List<ComplaintMessage> messages = isStaff(auth)
                ? messageRepository.findByComplaintIdOrderByCreatedAtAsc(complaint.getId())
                : messageRepository.findByComplaintIdAndVisibilityOrderByCreatedAtAsc(
                complaint.getId(), MessageVisibility.PUBLIC);

        return messages.stream().map(MessageResponse::from).toList();
    }

    private boolean isStaff(AuthUser auth) {
        return auth.role() != Role.USER;
    }
}