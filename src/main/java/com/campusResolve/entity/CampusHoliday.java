package com.campusResolve.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "campus_holidays",
        uniqueConstraints = @UniqueConstraint(name = "uk_campus_holiday_date", columnNames = {"campus_id", "holiday_date"}))
public class CampusHoliday {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id")
    private Location campus;
    @Column(name = "holiday_date", nullable = false)
    private LocalDate date;
    @Column(nullable = false, length = 150)
    private String name;

    protected CampusHoliday() {
    }

    public CampusHoliday(Location campus, LocalDate date, String name) {
        this.campus = campus;
        this.date = date;
        this.name = name;
    }
    public Long getId() { return id; }
    public Location getCampus() { return campus; }
    public LocalDate getDate() { return date; }
    public String getName() { return name; }
}
