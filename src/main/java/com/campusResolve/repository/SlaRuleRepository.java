package com.campusResolve.repository;

import com.campusResolve.entity.SlaRule;
import com.campusResolve.enums.Priority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SlaRuleRepository extends JpaRepository<SlaRule, Long> {
    Optional<SlaRule> findByPriority(Priority priority);
}