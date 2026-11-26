package com.campusResolve.seed;

import com.campusResolve.entity.SlaRule;
import com.campusResolve.entity.EscalationRule;
import com.campusResolve.enums.Priority;
import com.campusResolve.repository.SlaRuleRepository;
import com.campusResolve.repository.EscalationRuleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class SlaSeeder implements CommandLineRunner {

    private final SlaRuleRepository slaRuleRepository;
    private final EscalationRuleRepository escalationRuleRepository;

    public SlaSeeder(SlaRuleRepository slaRuleRepository, EscalationRuleRepository escalationRuleRepository) {
        this.slaRuleRepository = slaRuleRepository;
        this.escalationRuleRepository = escalationRuleRepository;
    }

    @Override
    public void run(String... args) {
        if (slaRuleRepository.count() == 0) {
            // Working hours are currently represented as elapsed minutes.
            slaRuleRepository.save(new SlaRule(Priority.CRITICAL, 15, 120));
            slaRuleRepository.save(new SlaRule(Priority.HIGH, 60, 8 * 60));
            slaRuleRepository.save(new SlaRule(Priority.MEDIUM, 4 * 60, 2 * 8 * 60));
            slaRuleRepository.save(new SlaRule(Priority.LOW, 8 * 60, 5 * 8 * 60));
        }
        if (escalationRuleRepository.count() == 0) {
            escalationRuleRepository.save(new EscalationRule(Priority.CRITICAL, Priority.CRITICAL));
            escalationRuleRepository.save(new EscalationRule(Priority.HIGH, Priority.CRITICAL));
            escalationRuleRepository.save(new EscalationRule(Priority.MEDIUM, Priority.HIGH));
            escalationRuleRepository.save(new EscalationRule(Priority.LOW, Priority.MEDIUM));
        }
    }
}