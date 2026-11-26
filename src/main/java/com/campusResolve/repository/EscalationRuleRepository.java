package com.campusResolve.repository;

import com.campusResolve.entity.EscalationRule;
import com.campusResolve.enums.Priority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EscalationRuleRepository extends JpaRepository<EscalationRule, Long> {
    List<EscalationRule> findAllByOrderByFromPriorityAsc();
    Optional<EscalationRule> findByFromPriority(Priority fromPriority);
}
