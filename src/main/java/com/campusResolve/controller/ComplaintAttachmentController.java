package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.AttachmentDownloadResponse;
import com.campusResolve.dto.AttachmentFileContent;
import com.campusResolve.dto.AttachmentResponse;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintAttachmentService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ComplaintAttachmentController {

    private final ComplaintAttachmentService attachmentService;

    public ComplaintAttachmentController(ComplaintAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping("/complaints/{complaintId}/attachments")
    public ApiResponse<List<AttachmentResponse>> list(@PathVariable Long complaintId,
                                                       @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(attachmentService.list(complaintId, auth));
    }

    @PostMapping(value = "/complaints/{complaintId}/attachments",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AttachmentResponse>> upload(
            @PathVariable Long complaintId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "COMPLAINT_EVIDENCE") @NotBlank String purpose,
            @AuthenticationPrincipal AuthUser auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.ok(attachmentService.upload(complaintId, file, purpose, auth)));
    }

    @GetMapping("/attachments/{attachmentId}/download")
    public ApiResponse<AttachmentDownloadResponse> download(@PathVariable Long attachmentId,
                                                             @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(attachmentService.downloadUrl(attachmentId, auth));
    }

    @GetMapping("/attachments/{attachmentId}/file")
    public ResponseEntity<byte[]> localFile(@PathVariable Long attachmentId,
                                            @AuthenticationPrincipal AuthUser auth) {
        AttachmentFileContent file = attachmentService.readLocalFile(attachmentId, auth);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(file.content());
    }
}
