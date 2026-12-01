package com.campusResolve.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "category_checklist_items",
        indexes = @Index(name = "idx_checklist_category_order", columnList = "category_id,display_order"))
public class CategoryChecklistItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean active = true;

    protected CategoryChecklistItem() {
    }

    public CategoryChecklistItem(Category category, String label, int displayOrder) {
        this.category = category;
        this.label = label;
        this.displayOrder = displayOrder;
    }

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public String getLabel() { return label; }
    public int getDisplayOrder() { return displayOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public void update(String label, int displayOrder) {
        this.label = label;
        this.displayOrder = displayOrder;
        this.active = true;
    }
}
