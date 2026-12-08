package com.guitarcare.backend.core;

import com.guitarcare.backend.common.ApiException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Every lookup is scoped by the signed-in owner. A record that belongs to someone else is reported as
 * "not found" (404) so the API never confirms that another user's id exists.
 */
@Component
public class OwnershipGuard {
    private final GuitarRepository guitars;
    private final MaintenanceRecordRepository records;
    private final MaintenanceScheduleRepository schedules;

    public OwnershipGuard(GuitarRepository guitars, MaintenanceRecordRepository records, MaintenanceScheduleRepository schedules) {
        this.guitars = guitars;
        this.records = records;
        this.schedules = schedules;
    }

    public Guitar guitar(UUID id, UUID ownerId) {
        return guitars.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> ApiException.notFound("Guitar not found."));
    }

    public MaintenanceRecord record(UUID id, UUID ownerId) {
        return records.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> ApiException.notFound("Maintenance record not found."));
    }

    public MaintenanceSchedule schedule(UUID id, UUID ownerId) {
        return schedules.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> ApiException.notFound("Schedule not found."));
    }
}
