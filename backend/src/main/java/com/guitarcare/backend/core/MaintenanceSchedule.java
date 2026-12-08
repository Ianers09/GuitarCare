package com.guitarcare.backend.core;

import com.guitarcare.backend.auth.AppUser;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "maintenance_schedules",
        indexes = @Index(name = "idx_schedules_user_status_due", columnList = "user_id, status, due_date"))
public class MaintenanceSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_schedules_user"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AppUser owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guitar_id", nullable = false, foreignKey = @ForeignKey(name = "fk_schedules_guitar"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Guitar guitar;

    @Column(name = "activity_type", nullable = false, length = 80)
    private String activityType;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(length = 1000)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScheduleStatus status = ScheduleStatus.UPCOMING;

    @Column(name = "google_event_id", length = 255)
    private String googleEventId;

    @Column(name = "google_event_link", length = 1000)
    private String googleEventLink;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected MaintenanceSchedule() {}

    public MaintenanceSchedule(AppUser owner, Guitar guitar, String activityType, LocalDate dueDate, String notes) {
        this.owner = owner;
        this.guitar = guitar;
        update(activityType, dueDate, notes);
    }

    public void update(String activityType, LocalDate dueDate, String notes) {
        this.activityType = activityType;
        this.dueDate = dueDate;
        this.notes = notes;
    }

    public void changeStatus(ScheduleStatus status) { this.status = status; }

    public void linkCalendarEvent(String eventId, String eventLink) {
        this.googleEventId = eventId;
        this.googleEventLink = eventLink;
    }

    public UUID getId() { return id; }
    public AppUser getOwner() { return owner; }
    public Guitar getGuitar() { return guitar; }
    public String getActivityType() { return activityType; }
    public LocalDate getDueDate() { return dueDate; }
    public String getNotes() { return notes; }
    public ScheduleStatus getStatus() { return status; }
    public String getGoogleEventId() { return googleEventId; }
    public String getGoogleEventLink() { return googleEventLink; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
