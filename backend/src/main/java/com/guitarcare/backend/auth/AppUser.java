package com.guitarcare.backend.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_users", uniqueConstraints = @UniqueConstraint(name = "uk_app_users_email", columnNames = "email"))
public class AppUser {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 20)
    private String role = ROLE_USER;

    @Column(name = "avatar_url", length = 1000)
    private String avatarUrl;

    /** New accounts stay disabled until the emailed 6-digit code is confirmed. */
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    @Column(name = "verification_code_hash", length = 64)
    private String verificationCodeHash;

    @Column(name = "verification_expires_at")
    private Instant verificationExpiresAt;

    @Column(name = "verification_attempts", nullable = false)
    private int verificationAttempts = 0;

    @Column(name = "verification_sent_at")
    private Instant verificationSentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AppUser() {}

    public AppUser(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (role == null) role = ROLE_USER;
    }

    public UUID getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getRole() { return role == null ? ROLE_USER : role; }
    public boolean isAdmin() { return ROLE_ADMIN.equals(getRole()); }
    public String getPasswordHash() { return passwordHash; }
    public Instant getCreatedAt() { return createdAt; }
    public String getAvatarUrl() { return avatarUrl; }
    public boolean isEmailVerified() { return emailVerified; }
    public String getVerificationCodeHash() { return verificationCodeHash; }
    public Instant getVerificationExpiresAt() { return verificationExpiresAt; }
    public int getVerificationAttempts() { return verificationAttempts; }
    public Instant getVerificationSentAt() { return verificationSentAt; }

    public void updateFullName(String fullName) { this.fullName = fullName; }
    public void updateEmail(String email) { this.email = email; }
    public void updateRole(String role) { this.role = role; }
    public void updatePasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void updateAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public void startVerification(String codeHash, Instant expiresAt, Instant sentAt) {
        this.verificationCodeHash = codeHash;
        this.verificationExpiresAt = expiresAt;
        this.verificationSentAt = sentAt;
        this.verificationAttempts = 0;
    }

    public void recordFailedVerification() { this.verificationAttempts++; }

    public void markEmailVerified() {
        this.emailVerified = true;
        this.verificationCodeHash = null;
        this.verificationExpiresAt = null;
        this.verificationAttempts = 0;
    }

    public void setEmailVerified(boolean verified) {
        if (verified) markEmailVerified();
        else this.emailVerified = false;
    }
}
