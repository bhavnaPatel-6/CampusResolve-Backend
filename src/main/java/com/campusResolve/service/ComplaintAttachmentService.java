package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.AttachmentDownloadResponse;
import com.campusResolve.dto.AttachmentFileContent;
import com.campusResolve.dto.AttachmentResponse;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.ComplaintAttachment;
import com.campusResolve.entity.User;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.ComplaintAttachmentRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ComplaintAttachmentService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final long MAX_ATTACHMENTS_PER_COMPLAINT = 5;

    private final ComplaintService complaintService;
    private final ComplaintAttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final AttachmentStorage attachmentStorage;

    public ComplaintAttachmentService(ComplaintService complaintService,
                                      ComplaintAttachmentRepository attachmentRepository,
                                      UserRepository userRepository,
                                      AttachmentStorage attachmentStorage) {
        this.complaintService = complaintService;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
        this.attachmentStorage = attachmentStorage;
    }

    @Transactional
    public AttachmentResponse upload(Long complaintId, MultipartFile file, String purpose, AuthUser auth) {
        Complaint complaint = complaintService.findViewableForUpdate(complaintId, auth);
        if (file == null || file.isEmpty()) {
            throw AppException.badRequest("EMPTY_FILE", "An image file is required");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw AppException.badRequest("FILE_TOO_LARGE", "Image size must not exceed 5 MB");
        }
        if (attachmentRepository.countByComplaintIdAndDeletedAtIsNull(complaintId)
                >= MAX_ATTACHMENTS_PER_COMPLAINT) {
            throw AppException.conflict("ATTACHMENT_LIMIT_REACHED",
                    "A complaint can have at most 5 active images");
        }
        String normalizedPurpose = purpose == null ? "" : purpose.trim().toUpperCase(Locale.ROOT);
        if ("RESOLUTION_PROOF".equals(normalizedPurpose)) {
            if (auth.role() == Role.USER) {
                throw AppException.forbidden("RESOLUTION_PROOF_FORBIDDEN",
                        "Only assigned staff can upload resolution proof");
            }
            if (complaint.getStatus() != ComplaintStatus.IN_PROGRESS) {
                throw AppException.conflict("INVALID_RESOLUTION_PROOF_STATUS",
                        "Resolution proof can only be uploaded while work is in progress");
            }
        } else if (!"COMPLAINT_EVIDENCE".equals(normalizedPurpose)) {
            throw AppException.badRequest("INVALID_ATTACHMENT_PURPOSE",
                    "Purpose must be COMPLAINT_EVIDENCE or RESOLUTION_PROOF");
        }

        byte[] content = readFile(file);
        ImageFormat format = detectImage(content);
        String fileName = sanitizeFileName(file.getOriginalFilename(), format.extension());
        String storageKey = "complaints/" + complaintId + "/" + UUID.randomUUID() + "." + format.extension();
        User uploadedBy = userRepository.findById(auth.id())
                .orElseThrow(() -> AppException.unauthorized("USER_NOT_FOUND", "User not found"));
        ComplaintAttachment attachment = attachmentRepository.saveAndFlush(new ComplaintAttachment(
                complaint, uploadedBy, fileName, storageKey, format.contentType(), content.length, normalizedPurpose));
        try {
            attachmentStorage.put(storageKey, content, format.contentType());
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store complaint evidence", ex);
        }
        return AttachmentResponse.from(attachment);
    }

    @Transactional(readOnly = true)
    public AttachmentDownloadResponse downloadUrl(Long attachmentId, AuthUser auth) {
        ComplaintAttachment attachment = findAuthorizedAttachment(attachmentId, auth);
        String url = attachmentStorage.downloadUrl(attachment.getStorageKey(), attachment.getId());
        return new AttachmentDownloadResponse(url, attachmentStorage.downloadUrlExpiresAt());
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(Long complaintId, AuthUser auth) {
        complaintService.findViewable(complaintId, auth);
        return attachmentRepository.findByComplaintIdAndDeletedAtIsNullOrderByCreatedAtAsc(complaintId)
                .stream().map(AttachmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AttachmentFileContent readLocalFile(Long attachmentId, AuthUser auth) {
        ComplaintAttachment attachment = findAuthorizedAttachment(attachmentId, auth);
        try {
            byte[] content = attachmentStorage.readLocal(attachment.getStorageKey())
                    .orElseThrow(() -> AppException.notFound("ATTACHMENT_FILE_NOT_FOUND",
                            "The local attachment file was not found"));
            return new AttachmentFileContent(content, attachment.getContentType(), attachment.getFileName());
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read complaint evidence", ex);
        }
    }

    private ComplaintAttachment findAuthorizedAttachment(Long attachmentId, AuthUser auth) {
        ComplaintAttachment attachment = attachmentRepository.findByIdAndDeletedAtIsNull(attachmentId)
                .orElseThrow(() -> AppException.notFound("ATTACHMENT_NOT_FOUND", "Attachment was not found"));
        complaintService.findViewable(attachment.getComplaint().getId(), auth);
        return attachment;
    }

    private byte[] readFile(MultipartFile file) {
        try {
            byte[] content = file.getBytes();
            if (content.length > MAX_FILE_SIZE) {
                throw AppException.badRequest("FILE_TOO_LARGE", "Image size must not exceed 5 MB");
            }
            return content;
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read uploaded image", ex);
        }
    }

    private ImageFormat detectImage(byte[] content) {
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N'
                && content[3] == 'G' && content[4] == 0x0D && content[5] == 0x0A
                && content[6] == 0x1A && content[7] == 0x0A) {
            return new ImageFormat("png", "image/png");
        }
        if (content.length >= 3 && (content[0] & 0xFF) == 0xFF
                && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
            return new ImageFormat("jpg", "image/jpeg");
        }
        if (content.length >= 12 && content[0] == 'R' && content[1] == 'I'
                && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E'
                && content[10] == 'B' && content[11] == 'P') {
            return new ImageFormat("webp", "image/webp");
        }
        throw AppException.badRequest("UNSUPPORTED_IMAGE_TYPE", "Only JPG, PNG, and WEBP images are allowed");
    }

    private String sanitizeFileName(String originalName, String extension) {
        String candidate = originalName == null ? "" : originalName.replace('\\', '/');
        int separator = candidate.lastIndexOf('/');
        if (separator >= 0) {
            candidate = candidate.substring(separator + 1);
        }
        candidate = candidate.replaceAll("[\\p{Cntrl}]", "").trim();
        if (candidate.isBlank()) {
            candidate = "evidence." + extension;
        }
        return candidate.length() > 255 ? candidate.substring(candidate.length() - 255) : candidate;
    }

    private record ImageFormat(String extension, String contentType) {
    }
}
