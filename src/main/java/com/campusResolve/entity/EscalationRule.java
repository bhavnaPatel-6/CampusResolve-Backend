package com.campusResolve.entity;

import com.campusResolve.enums.Priority;
import jakarta.persistence.*;

@Entity
@Table(name = "escalation_rules", uniqueConstraints = @UniqueConstraint(
        name = "uk_escalation_from_priority", columnNames = "from_priority"))
public class EscalationRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_priority", nullable = false, length = 20)
    private Priority fromPriority;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_priority", nullable = false, length = 20)
    private Priority targetPriority;

    @Column(nullable = false)
    private boolean active = true;

    protected EscalationRule() {
    }

    public EscalationRule(Priority fromPriority, Priority targetPriority) {
        this.fromPriority = fromPriority;
        this.targetPriority = targetPriority;
    }

    public Priority getFromPriority() { return fromPriority; }
    public Priority getTargetPriority() { return targetPriority; }
    public boolean isActive() { return active; }
    public void updateTarget(Priority targetPriority) { this.targetPriority = targetPriority; }
    public void setActive(boolean active) { this.active = active; }
}
