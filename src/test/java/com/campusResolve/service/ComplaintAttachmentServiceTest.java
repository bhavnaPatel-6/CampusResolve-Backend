package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.User;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.repository.ComplaintAttachmentRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ComplaintAttachmentServiceTest {

    private ComplaintService complaintService;
    private ComplaintAttachmentRepository attachmentRepository;
    private UserRepository userRepository;
    private AttachmentStorage storage;
    private ComplaintAttachmentService attachmentService;
    private AuthUser auth;

    @BeforeEach
    void setUp() {
        complaintService = mock(ComplaintService.class);
        attachmentRepository = mock(ComplaintAttachmentRepository.class);
        userRepository = mock(UserRepository.class);
        storage = mock(AttachmentStorage.class);
        attachmentService = new ComplaintAttachmentService(
                complaintService, attachmentRepository, userRepository, storage);
        auth = new AuthUser(3L, "student@example.test", Role.USER);

        Complaint complaint = mock(Complaint.class);
        when(complaintService.findViewableForUpdate(4L, auth)).thenReturn(complaint);
        when(attachmentRepository.countByComplaintIdAndDeletedAtIsNull(4L)).thenReturn(0L);
        when(userRepository.findById(3L))
                .thenReturn(Optional.of(new User("Student", "student@example.test", "hash", Role.USER)));
        when(attachmentRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void acceptsImageBytesAndStoresOnlyMetadataInTheRepository() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "C:\\client\\evidence.png",
                "text/plain", pngSignature());

        var result = attachmentService.upload(4L, file, "COMPLAINT_EVIDENCE", auth);

        assertEquals("image/png", result.contentType());
        assertEquals("evidence.png", result.fileName());
        verify(storage).put(any(String.class), any(byte[].class), org.mockito.ArgumentMatchers.eq("image/png"));
    }

    @Test
    void rejectsUnsupportedContentEvenWhenFileNameLooksLikeAnImage() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "evidence.png",
                "image/png", "<html>not an image</html>".getBytes());

        assertThrows(AppException.class, () -> attachmentService.upload(
                4L, file, "COMPLAINT_EVIDENCE", auth));

        verify(storage, never()).put(any(), any(), any());
    }

    @Test
    void enforcesTheFiveActiveImageLimit() throws Exception {
        when(attachmentRepository.countByComplaintIdAndDeletedAtIsNull(4L)).thenReturn(5L);
        MockMultipartFile file = new MockMultipartFile("file", "evidence.png",
                "image/png", pngSignature());

        assertThrows(AppException.class, () -> attachmentService.upload(
                4L, file, "COMPLAINT_EVIDENCE", auth));

        verify(storage, never()).put(any(), any(), any());
    }

    @Test
    void onlyStaffCanUploadResolutionProofWhileComplaintIsInProgress() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "proof.png",
                "image/png", pngSignature());

        AppException forbidden = assertThrows(AppException.class, () -> attachmentService.upload(
                4L, file, "RESOLUTION_PROOF", auth));
        assertEquals("RESOLUTION_PROOF_FORBIDDEN", forbidden.getCode());

        AuthUser supervisorAuth = new AuthUser(8L, "supervisor@example.test", Role.SUPERVISOR);
        Complaint complaint = mock(Complaint.class);
        when(complaint.getStatus()).thenReturn(ComplaintStatus.IN_PROGRESS);
        when(complaintService.findViewableForUpdate(4L, supervisorAuth)).thenReturn(complaint);
        when(userRepository.findById(8L))
                .thenReturn(Optional.of(new User("Supervisor", "supervisor@example.test", "hash", Role.SUPERVISOR)));

        var result = attachmentService.upload(4L, file, "RESOLUTION_PROOF", supervisorAuth);

        assertEquals("RESOLUTION_PROOF", result.purpose());
        verify(storage).put(any(String.class), any(byte[].class),
                org.mockito.ArgumentMatchers.eq("image/png"));
    }

    @Test
    void resolutionProofCannotBeUploadedAfterWorkLeavesInProgress() throws Exception {
        AuthUser supervisorAuth = new AuthUser(8L, "supervisor@example.test", Role.SUPERVISOR);
        Complaint complaint = mock(Complaint.class);
        when(complaint.getStatus()).thenReturn(ComplaintStatus.RESOLVED);
        when(complaintService.findViewableForUpdate(4L, supervisorAuth)).thenReturn(complaint);
        MockMultipartFile file = new MockMultipartFile("file", "proof.png",
                "image/png", pngSignature());

        AppException error = assertThrows(AppException.class, () -> attachmentService.upload(
                4L, file, "RESOLUTION_PROOF", supervisorAuth));

        assertEquals("INVALID_RESOLUTION_PROOF_STATUS", error.getCode());
        verify(storage, never()).put(any(), any(), any());
    }

    private byte[] pngSignature() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    }
}
