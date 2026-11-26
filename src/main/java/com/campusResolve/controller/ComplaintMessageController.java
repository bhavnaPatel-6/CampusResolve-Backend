package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.CreateMessageRequest;
import com.campusResolve.dto.MessageResponse;
import com.campusResolve.security.AuthUser;
import com.campusResolve.service.ComplaintMessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/complaints/{trackingId}/messages")
public class ComplaintMessageController {

    private final ComplaintMessageService messageService;

    public ComplaintMessageController(ComplaintMessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MessageResponse> add(@PathVariable String trackingId,
                                            @Valid @RequestBody CreateMessageRequest request,
                                            @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(messageService.add(trackingId, request, auth), "Message added");
    }

    @GetMapping
    public ApiResponse<List<MessageResponse>> list(@PathVariable String trackingId,
                                                   @AuthenticationPrincipal AuthUser auth) {
        return ApiResponse.ok(messageService.list(trackingId, auth));
    }
}