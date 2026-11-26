package com.campusResolve.entity;

import com.campusResolve.enums.Priority;
import jakarta.persistence.*;

@Entity
@Table(name = "sla_rules")
public class SlaRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 20)
    private Priority priority;

    private int responseMinutes;
    private int resolutionMinutes;

    protected SlaRule() {
    }

    public SlaRule(Priority priority, int responseMinutes, int resolutionMinutes) {
        this.priority = priority;
        this.responseMinutes = responseMinutes;
        this.resolutionMinutes = resolutionMinutes;
    }

    public Long getId() { return id; }
    public Priority getPriority() { return priority; }
    public int getResponseMinutes() { return responseMinutes; }
    public int getResolutionMinutes() { return resolutionMinutes; }
    public void update(int responseMinutes, int resolutionMinutes) {
        this.responseMinutes = responseMinutes;
        this.resolutionMinutes = resolutionMinutes;
    }
}