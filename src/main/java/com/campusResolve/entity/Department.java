package com.campusResolve.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "departments")
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    // true = Confidential Grievance Cell (restricted access, used later)
    private boolean restricted;

    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_responsible_admin_id")
    private User defaultResponsibleAdmin;

    protected Department() {
    }

    public Department(String name, String code, boolean restricted) {
        this.name = name;
        this.code = code;
        this.restricted = restricted;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCode() { return code; }
    public boolean isRestricted() { return restricted; }
    public boolean isActive() { return active; }
    public User getDefaultResponsibleAdmin() { return defaultResponsibleAdmin; }
    public void update(String name, String code, boolean restricted) {
        this.name = name;
        this.code = code;
        this.restricted = restricted;
    }
    public void setActive(boolean active) { this.active = active; }
    public void setDefaultResponsibleAdmin(User admin) { this.defaultResponsibleAdmin = admin; }
}