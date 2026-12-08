package com.guitarcare.backend.core;

import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.PageResponse;
import com.guitarcare.backend.common.Pages;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static com.guitarcare.backend.core.CoreDtos.*;

@Service
public class MaintenanceScheduleService {
    private static final Sort SOONEST_FIRST = Sort.by(Sort.Order.asc("dueDate"), Sort.Order.asc("createdAt"));
    private final MaintenanceScheduleRepository schedules;
    private final MaintenanceRecordService recordService;
    private final AppUserRepository users;
    private final OwnershipGuard guard;

    public MaintenanceScheduleService(MaintenanceScheduleRepository schedules, MaintenanceRecordService recordService,
                                      AppUserRepository users, OwnershipGuard guard) {
        this.schedules = schedules;
        this.recordService = recordService;
        this.users = users;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public PageResponse<ScheduleResponse> list(UUID ownerId, ScheduleStatus status, UUID guitarId, int page, int size) {
        var pageable = Pages.of(page, size, SOONEST_FIRST);
        if (guitarId != null) guard.guitar(guitarId, ownerId);
        var result = guitarId != null
                ? (status == null ? schedules.findAllByOwnerIdAndGuitarId(ownerId, guitarId, pageable)
                                  : schedules.findAllByOwnerIdAndGuitarIdAndStatus(ownerId, guitarId, status, pageable))
                : (status == null ? schedules.findAllByOwnerId(ownerId, pageable) : schedules.findAllByOwnerIdAndStatus(ownerId, status, pageable));
        return PageResponse.from(result, ScheduleResponse::from);
    }

    @Transactional(readOnly = true)
    public ScheduleResponse get(UUID ownerId, UUID id) {
        return ScheduleResponse.from(guard.schedule(id, ownerId));
    }

    @Transactional
    public ScheduleResponse create(UUID ownerId, UUID guitarId, ScheduleInput in) {
        Guitar guitar = guard.guitar(guitarId, ownerId);
        rejectDoubleBooking(guitar.getId(), in.activityType(), in.dueDate(), null);
        var saved = schedules.save(new MaintenanceSchedule(users.getReferenceById(ownerId), guitar, in.activityType(), in.dueDate(), clean(in.notes())));
        return ScheduleResponse.from(saved);
    }

    @Transactional
    public ScheduleResponse update(UUID ownerId, UUID id, ScheduleInput in) {
        MaintenanceSchedule schedule = guard.schedule(id, ownerId);
        requireUpcoming(schedule);
        rejectDoubleBooking(schedule.getGuitar().getId(), in.activityType(), in.dueDate(), id);
        schedule.update(in.activityType(), in.dueDate(), clean(in.notes()));
        return ScheduleResponse.from(schedules.save(schedule));
    }

    /**
     * UPCOMING -> COMPLETED also writes the matching maintenance record. Both writes share one transaction,
     * so either both are saved or neither is.
     */
    @Transactional
    public StatusChangeResponse changeStatus(UUID ownerId, UUID id, ScheduleStatus target) {
        MaintenanceSchedule schedule = guard.schedule(id, ownerId);
        requireUpcoming(schedule);
        if (target == ScheduleStatus.UPCOMING) throw ApiException.badRequest("This schedule is already upcoming.");
        schedule.changeStatus(target);
        MaintenanceRecord created = null;
        if (target == ScheduleStatus.COMPLETED) {
            LocalDate today = LocalDate.now();
            LocalDate purchase = schedule.getGuitar().getPurchaseDate();
            created = recordService.logFromSchedule(schedule, purchase != null && today.isBefore(purchase) ? purchase : today);
        }
        schedules.save(schedule);
        return new StatusChangeResponse(ScheduleResponse.from(schedule), created == null ? null : RecordResponse.from(created));
    }

    @Transactional
    public void delete(UUID ownerId, UUID id) {
        schedules.delete(guard.schedule(id, ownerId));
    }

    private static void requireUpcoming(MaintenanceSchedule schedule) {
        if (schedule.getStatus() != ScheduleStatus.UPCOMING) {
            throw ApiException.conflict("This schedule is already " + schedule.getStatus().name().toLowerCase() + " and can no longer be changed.");
        }
    }

    private void rejectDoubleBooking(UUID guitarId, String activityType, LocalDate dueDate, UUID excludeId) {
        boolean taken = schedules.findAllByGuitarIdAndActivityTypeIgnoreCaseAndDueDateAndStatus(guitarId, activityType, dueDate, ScheduleStatus.UPCOMING)
                .stream().anyMatch(s -> !s.getId().equals(excludeId));
        if (taken) throw ApiException.conflict("'" + activityType + "' is already scheduled for this guitar on " + dueDate + ".");
    }
}
