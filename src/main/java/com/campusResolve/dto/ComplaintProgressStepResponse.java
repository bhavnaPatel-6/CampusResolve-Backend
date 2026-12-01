package com.campusResolve.dto;

import com.campusResolve.enums.ComplaintStatus;
import java.time.Instant;

public record ComplaintProgressStepResponse(String label, ComplaintStatus status,
                                            boolean complete, boolean current,
                                            Instant reachedAt) {
}
