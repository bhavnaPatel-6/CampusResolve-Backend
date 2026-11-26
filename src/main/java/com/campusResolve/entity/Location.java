package com.campusResolve.entity;

import com.campusResolve.enums.LocationType;
import jakarta.persistence.*;

@Entity
@Table(name = "locations")
public class Location {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LocationType type;

    // Campus ka parent null hota hai. Building ka parent campus, floor ka parent building, waghera.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Location parent;

    private boolean active = true;

    protected Location() {
    }

    public Location(String name, LocationType type, Location parent) {
        this.name = name;
        this.type = type;
        this.parent = parent;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public LocationType getType() { return type; }
    public Location getParent() { return parent; }
    public boolean isActive() { return active; }
    public void update(String name, LocationType type, Location parent) {
        this.name = name;
        this.type = type;
        this.parent = parent;
    }
    public void setActive(boolean active) { this.active = active; }
}