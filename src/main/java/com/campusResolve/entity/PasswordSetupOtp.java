package com.campusResolve.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "password_setup_otps",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_password_setup_otp_user",
                columnNames = "user_id"))
public class PasswordSetupOtp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "code_hash", nullable = false, length = 100)
    private String codeHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant lastSentAt;

    private Instant sendWindowStartedAt;

    @Column(nullable = false)
    private int sendsInWindow;

    @Column(nullable = false)
    private int failedAttempts;

    protected PasswordSetupOtp() {
    }

    public PasswordSetupOtp(User user, String codeHash, Instant expiresAt,
                            Instant lastSentAt, Instant sendWindowStartedAt, int sendsInWindow) {
        this.user = user;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.lastSentAt = lastSentAt;
        this.sendWindowStartedAt = sendWindowStartedAt;
        this.sendsInWindow = sendsInWindow;
        this.failedAttempts = 0;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getCodeHash() { return codeHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getLastSentAt() { return lastSentAt; }
    public Instant getSendWindowStartedAt() { return sendWindowStartedAt; }
    public int getSendsInWindow() { return sendsInWindow; }
    public int getFailedAttempts() { return failedAttempts; }

    public void replaceCode(String codeHash, Instant expiresAt, Instant sentAt,
                            Instant windowStartedAt, int sendsInWindow) {
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.lastSentAt = sentAt;
        this.sendWindowStartedAt = windowStartedAt;
        this.sendsInWindow = sendsInWindow;
        this.failedAttempts = 0;
    }

    public void incrementFailedAttempts() {
        failedAttempts++;
    }
}
