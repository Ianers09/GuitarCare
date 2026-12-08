package com.guitarcare.backend.core;

import com.guitarcare.backend.auth.AppUser;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "maintenance_records",
        indexes = @Index(name = "idx_records_user_guitar_date", columnList = "user_id, guitar_id, activity_date"))
public class MaintenanceRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_records_user"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AppUser owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guitar_id", nullable = false, foreignKey = @ForeignKey(name = "fk_records_guitar"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Guitar guitar;

    @Column(name = "activity_type", nullable = false, length = 80)
    private String activityType;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(length = 2000)
    private String notes;

    @Column(name = "photo_url", length = 1000)
    private String photoUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected MaintenanceRecord() {}

    public MaintenanceRecord(AppUser owner, Guitar guitar, String activityType, LocalDate activityDate, String notes, String photoUrl) {
        this.owner = owner;
        this.guitar = guitar;
        update(activityType, activityDate, notes, photoUrl);
    }

    public void update(String activityType, LocalDate activityDate, String notes, String photoUrl) {
        this.activityType = activityType;
        this.activityDate = activityDate;
        this.notes = notes;
        this.photoUrl = photoUrl;
    }

    public UUID getId() { return id; }
    public AppUser getOwner() { return owner; }
    public Guitar getGuitar() { return guitar; }
    public String getActivityType() { return activityType; }
    public LocalDate getActivityDate() { return activityDate; }
    public String getNotes() { return notes; }
    public String getPhotoUrl() { return photoUrl; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
