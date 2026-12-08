package com.guitarcare.backend.integration;

import com.guitarcare.backend.auth.AppUser;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.util.UUID;

/** OAuth tokens for one user's Google Calendar. Never returned by the API. */
@Entity
@Table(name = "google_calendar_connections")
public class GoogleCalendarConnection {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_gcal_user"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AppUser user;

    @Column(name = "refresh_token", nullable = false, length = 512)
    private String refreshToken;

    @Column(name = "access_token", length = 4096)
    private String accessToken;

    @Column(name = "access_token_expires_at")
    private Instant accessTokenExpiresAt;

    @Column(name = "connected_at", nullable = false)
    private Instant connectedAt = Instant.now();

    protected GoogleCalendarConnection() {}

    public GoogleCalendarConnection(AppUser user, String refreshToken) {
        this.user = user;
        this.refreshToken = refreshToken;
    }

    public void updateAccessToken(String token, Instant expiresAt) {
        this.accessToken = token;
        this.accessTokenExpiresAt = expiresAt;
    }

    public void updateRefreshToken(String token) { this.refreshToken = token; }

    public UUID getUserId() { return userId; }
    public String getRefreshToken() { return refreshToken; }
    public String getAccessToken() { return accessToken; }
    public Instant getAccessTokenExpiresAt() { return accessTokenExpiresAt; }
    public Instant getConnectedAt() { return connectedAt; }
}
