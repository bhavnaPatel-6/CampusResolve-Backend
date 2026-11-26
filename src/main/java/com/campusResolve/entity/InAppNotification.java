package com.campusResolve.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "in_app_notifications",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_notification_user_complaint_event",
                columnNames = {"user_id", "complaint_id", "event_key"}))
public class InAppNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @Column(name = "event_key", nullable = false, length = 60)
    private String eventKey;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant readAt;

    protected InAppNotification() {
    }

    public InAppNotification(User user, Complaint complaint, String eventKey, String title, String message) {
        this.user = user;
        this.complaint = complaint;
        this.eventKey = eventKey;
        this.title = title;
        this.message = message;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Complaint getComplaint() { return complaint; }
    public String getEventKey() { return eventKey; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }

    public void markRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }
}
