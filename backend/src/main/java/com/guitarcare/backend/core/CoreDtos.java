package com.guitarcare.backend.core;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class CoreDtos {
    private CoreDtos() {}

    /** Photos may only point at our own upload endpoint or the Cloudinary CDN (no arbitrary external URLs). */
    public static final String PHOTO_URL_PATTERN =
            "^$|^/api/uploads/images/[A-Fa-f0-9-]{36}\\.(jpg|png|webp)$|^https://res\\.cloudinary\\.com/[A-Za-z0-9_\\-./]+$";
    public static final String GUITAR_TYPES = "Electric|Acoustic|Classical|Bass|Other";
    public static final String ACTIVITY_TYPES = "String replacement|Cleaning|Fretboard maintenance|Setup|Repair|Other";

    public record GuitarInput(
            @NotBlank(message = "Brand is required.") @Size(max = 100, message = "Brand must be at most 100 characters.") String brand,
            @NotBlank(message = "Model is required.") @Size(max = 120, message = "Model must be at most 120 characters.") String model,
            @NotBlank(message = "Type is required.") @Pattern(regexp = GUITAR_TYPES, message = "Choose a valid guitar type.") String type,
            @PastOrPresent(message = "Purchase date cannot be in the future.") LocalDate purchaseDate,
            @Size(max = 1000) @Pattern(regexp = PHOTO_URL_PATTERN, message = "Upload the photo through GuitarCare.") String photoUrl) {}

    public record RecordInput(
            @NotBlank(message = "Activity is required.") @Pattern(regexp = ACTIVITY_TYPES, message = "Choose a valid maintenance activity.") String activityType,
            @NotNull(message = "Activity date is required.") @PastOrPresent(message = "Activity date cannot be in the future.") LocalDate activityDate,
            @Size(max = 2000, message = "Notes must be at most 2000 characters.") String notes,
            @Size(max = 1000) @Pattern(regexp = PHOTO_URL_PATTERN, message = "Upload the photo through GuitarCare.") String photoUrl) {}

    public record ScheduleInput(
            @NotBlank(message = "Activity is required.") @Pattern(regexp = ACTIVITY_TYPES, message = "Choose a valid maintenance activity.") String activityType,
            @NotNull(message = "Due date is required.") @FutureOrPresent(message = "Due date must be today or later.") LocalDate dueDate,
            @Size(max = 1000, message = "Notes must be at most 1000 characters.") String notes) {}

    public record StatusInput(@NotNull(message = "Status is required.") ScheduleStatus status) {}

    public record GuitarResponse(UUID id, String brand, String model, String type, LocalDate purchaseDate, String photoUrl,
                                 OffsetDateTime createdAt, long recordCount, LocalDate lastServiceDate, LocalDate nextDueDate) {
        static GuitarResponse from(Guitar g, long recordCount, LocalDate lastService, LocalDate nextDue) {
            return new GuitarResponse(g.getId(), g.getBrand(), g.getModel(), g.getType(), g.getPurchaseDate(), g.getPhotoUrl(),
                    g.getCreatedAt(), recordCount, lastService, nextDue);
        }
    }

    public record GuitarOption(UUID id, String name, String type) {
        static GuitarOption from(Guitar g) { return new GuitarOption(g.getId(), g.getDisplayName(), g.getType()); }
    }

    public record RecordResponse(UUID id, UUID guitarId, String guitarName, String activityType, LocalDate activityDate,
                                 String notes, String photoUrl, OffsetDateTime createdAt) {
        static RecordResponse from(MaintenanceRecord m) {
            return new RecordResponse(m.getId(), m.getGuitar().getId(), m.getGuitar().getDisplayName(), m.getActivityType(),
                    m.getActivityDate(), m.getNotes(), m.getPhotoUrl(), m.getCreatedAt());
        }
    }

    public record ScheduleResponse(UUID id, UUID guitarId, String guitarName, String activityType, LocalDate dueDate, String notes,
                                   ScheduleStatus status, boolean overdue, boolean calendarSynced, String calendarEventUrl,
                                   OffsetDateTime createdAt) {
        static ScheduleResponse from(MaintenanceSchedule s) {
            boolean overdue = s.getStatus() == ScheduleStatus.UPCOMING && s.getDueDate().isBefore(LocalDate.now());
            return new ScheduleResponse(s.getId(), s.getGuitar().getId(), s.getGuitar().getDisplayName(), s.getActivityType(),
                    s.getDueDate(), s.getNotes(), s.getStatus(), overdue, s.getGoogleEventId() != null, s.getGoogleEventLink(),
                    s.getCreatedAt());
        }
    }

    public record StatusChangeResponse(ScheduleResponse schedule, RecordResponse createdRecord) {}

    public record DashboardResponse(long guitarCount, long recordCount, long upcomingCount, long overdueCount,
                                    List<ScheduleResponse> nextDue, List<RecordResponse> recentActivity) {}

    static String clean(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
