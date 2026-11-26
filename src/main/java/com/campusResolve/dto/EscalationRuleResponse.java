package com.campusResolve.dto;

import com.campusResolve.entity.EscalationRule;
import com.campusResolve.enums.Priority;

public record EscalationRuleResponse(Priority fromPriority, Priority targetPriority, boolean active) {
    public static EscalationRuleResponse from(EscalationRule rule) {
        return new EscalationRuleResponse(rule.getFromPriority(), rule.getTargetPriority(), rule.isActive());
    }
}
