package com.campusResolve.entity;

import com.campusResolve.enums.MessageVisibility;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "complaint_messages",
        indexes = @Index(name = "idx_message_complaint", columnList = "complaint_id"))
public class ComplaintMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id")
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageVisibility visibility = MessageVisibility.PUBLIC;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ComplaintMessage() {
    }

    public ComplaintMessage(Complaint complaint, User author, String body, MessageVisibility visibility) {
        this.complaint = complaint;
        this.author = author;
        this.body = body;
        this.visibility = visibility;
    }

    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public User getAuthor() { return author; }
    public String getBody() { return body; }
    public MessageVisibility getVisibility() { return visibility; }
    public Instant getCreatedAt() { return createdAt; }
}