package com.campusResolve.dto;

import com.campusResolve.entity.SlaRule;
import com.campusResolve.enums.Priority;

public record SlaRuleResponse(Priority priority, int responseMinutes, int resolutionMinutes) {
    public static SlaRuleResponse from(SlaRule rule) {
        return new SlaRuleResponse(rule.getPriority(), rule.getResponseMinutes(), rule.getResolutionMinutes());
    }
}
