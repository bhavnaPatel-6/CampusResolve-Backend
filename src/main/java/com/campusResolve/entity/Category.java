package com.campusResolve.entity;

import com.campusResolve.enums.Priority;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id")
    private Department department;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority defaultPriority = Priority.MEDIUM;

    // true = hamesha CRITICAL banegi, user kuch bhi likhe (e.g. exposed wiring, fire)
    private boolean forceCritical;

    // true = restricted category (confidential / health-sensitive)
    private boolean restricted;

    private boolean active = true;

    @OneToMany(mappedBy = "category", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC")
    private List<CategoryChecklistItem> resolutionChecklist = new ArrayList<>();

    protected Category() {
    }

    public Category(String name, Department department, Priority defaultPriority,
                    boolean forceCritical, boolean restricted) {
        this.name = name;
        this.department = department;
        this.defaultPriority = defaultPriority;
        this.forceCritical = forceCritical;
        this.restricted = restricted;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public Department getDepartment() { return department; }
    public Priority getDefaultPriority() { return defaultPriority; }
    public boolean isForceCritical() { return forceCritical; }
    public boolean isRestricted() { return restricted; }
    public boolean isActive() { return active; }
    public List<CategoryChecklistItem> getResolutionChecklist() { return resolutionChecklist; }
    public void update(String name, Department department, Priority defaultPriority,
                       boolean forceCritical, boolean restricted) {
        this.name = name;
        this.department = department;
        this.defaultPriority = defaultPriority;
        this.forceCritical = forceCritical;
        this.restricted = restricted;
    }
    public void setActive(boolean active) { this.active = active; }
}