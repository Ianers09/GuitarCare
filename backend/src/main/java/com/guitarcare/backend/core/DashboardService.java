package com.guitarcare.backend.core;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static com.guitarcare.backend.core.CoreDtos.*;

@Service
public class DashboardService {
    private final GuitarRepository guitars;
    private final MaintenanceRecordRepository records;
    private final MaintenanceScheduleRepository schedules;

    public DashboardService(GuitarRepository guitars, MaintenanceRecordRepository records, MaintenanceScheduleRepository schedules) {
        this.guitars = guitars;
        this.records = records;
        this.schedules = schedules;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary(UUID ownerId) {
        var recent = records.findAllByOwnerId(ownerId, PageRequest.of(0, 5,
                Sort.by(Sort.Order.desc("activityDate"), Sort.Order.desc("createdAt"))));
        return new DashboardResponse(
                guitars.countByOwnerId(ownerId),
                records.countByOwnerId(ownerId),
                schedules.countByOwnerIdAndStatus(ownerId, ScheduleStatus.UPCOMING),
                schedules.countByOwnerIdAndStatusAndDueDateBefore(ownerId, ScheduleStatus.UPCOMING, LocalDate.now()),
                schedules.findTop5ByOwnerIdAndStatusOrderByDueDateAsc(ownerId, ScheduleStatus.UPCOMING).stream().map(ScheduleResponse::from).toList(),
                recent.getContent().stream().map(RecordResponse::from).toList());
    }
}
