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
public class MaintenanceRecordService {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("activityDate"), Sort.Order.desc("createdAt"));
    private final MaintenanceRecordRepository records;
    private final AppUserRepository users;
    private final OwnershipGuard guard;

    public MaintenanceRecordService(MaintenanceRecordRepository records, AppUserRepository users, OwnershipGuard guard) {
        this.records = records;
        this.users = users;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public PageResponse<RecordResponse> history(UUID ownerId, UUID guitarId, int page, int size) {
        guard.guitar(guitarId, ownerId);
        return PageResponse.from(records.findAllByOwnerIdAndGuitarId(ownerId, guitarId, Pages.of(page, size, NEWEST_FIRST)), RecordResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<RecordResponse> all(UUID ownerId, int page, int size) {
        return PageResponse.from(records.findAllByOwnerId(ownerId, Pages.of(page, size, NEWEST_FIRST)), RecordResponse::from);
    }

    @Transactional
    public RecordResponse create(UUID ownerId, UUID guitarId, RecordInput in) {
        Guitar guitar = guard.guitar(guitarId, ownerId);
        validate(guitar, in.activityType(), in.activityDate(), null);
        MaintenanceRecord saved = records.save(new MaintenanceRecord(users.getReferenceById(ownerId), guitar, in.activityType(),
                in.activityDate(), clean(in.notes()), clean(in.photoUrl())));
        return RecordResponse.from(saved);
    }

    @Transactional
    public RecordResponse update(UUID ownerId, UUID recordId, RecordInput in) {
        MaintenanceRecord record = guard.record(recordId, ownerId);
        validate(record.getGuitar(), in.activityType(), in.activityDate(), recordId);
        record.update(in.activityType(), in.activityDate(), clean(in.notes()), clean(in.photoUrl()));
        return RecordResponse.from(records.save(record));
    }

    @Transactional
    public void delete(UUID ownerId, UUID recordId) {
        records.delete(guard.record(recordId, ownerId));
    }

    /** Package-visible so schedule completion can log a record inside its own transaction. */
    MaintenanceRecord logFromSchedule(MaintenanceSchedule schedule, LocalDate date) {
        boolean exists = !records.findAllByGuitarIdAndActivityTypeIgnoreCaseAndActivityDate(
                schedule.getGuitar().getId(), schedule.getActivityType(), date).isEmpty();
        if (exists) return null;
        String notes = schedule.getNotes() == null ? "Completed from maintenance schedule." : schedule.getNotes();
        return records.save(new MaintenanceRecord(schedule.getOwner(), schedule.getGuitar(), schedule.getActivityType(), date, notes, null));
    }

    private void validate(Guitar guitar, String activityType, LocalDate date, UUID excludeId) {
        if (guitar.getPurchaseDate() != null && date.isBefore(guitar.getPurchaseDate())) {
            throw ApiException.badRequest("Activity date cannot be before the guitar's purchase date (" + guitar.getPurchaseDate() + ").");
        }
        boolean duplicate = records.findAllByGuitarIdAndActivityTypeIgnoreCaseAndActivityDate(guitar.getId(), activityType, date)
                .stream().anyMatch(r -> !r.getId().equals(excludeId));
        if (duplicate) throw ApiException.conflict("A '" + activityType + "' record already exists for this guitar on " + date + ".");
    }
}
