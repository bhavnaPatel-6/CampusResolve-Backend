package com.campusResolve.dto;

import com.campusResolve.enums.ComplaintStatus;
import java.time.Instant;
import java.util.List;

public record ComplaintProgressResponse(String trackingId, ComplaintStatus currentStatus,
                                        Instant expectedResolutionAt,
                                        List<ComplaintProgressStepResponse> steps) {
}
