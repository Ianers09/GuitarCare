package com.guitarcare.backend.core;

import com.guitarcare.backend.common.CurrentUser;
import com.guitarcare.backend.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.guitarcare.backend.core.CoreDtos.*;

@RestController
@RequestMapping("/api/guitars")
@PreAuthorize("hasRole('USER')")
public class GuitarController {
    private final GuitarService guitars;
    private final MaintenanceRecordService records;
    private final MaintenanceScheduleService schedules;
    private final CurrentUser currentUser;

    public GuitarController(GuitarService guitars, MaintenanceRecordService records, MaintenanceScheduleService schedules, CurrentUser currentUser) {
        this.guitars = guitars;
        this.records = records;
        this.schedules = schedules;
        this.currentUser = currentUser;
    }

    @GetMapping
    public PageResponse<GuitarResponse> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size,
                                             @RequestParam(required = false) String q) {
        return guitars.list(currentUser.id(), page, size, q);
    }

    @GetMapping("/options")
    public List<GuitarOption> options() {
        return guitars.options(currentUser.id());
    }

    @GetMapping("/{id}")
    public GuitarResponse get(@PathVariable UUID id) {
        return guitars.get(currentUser.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GuitarResponse create(@Valid @RequestBody GuitarInput input) {
        return guitars.create(currentUser.id(), input);
    }

    @PutMapping("/{id}")
    public GuitarResponse update(@PathVariable UUID id, @Valid @RequestBody GuitarInput input) {
        return guitars.update(currentUser.id(), id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        guitars.delete(currentUser.id(), id);
    }

    @GetMapping("/{id}/maintenance")
    public PageResponse<RecordResponse> history(@PathVariable UUID id, @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return records.history(currentUser.id(), id, page, size);
    }

    @PostMapping("/{id}/maintenance")
    @ResponseStatus(HttpStatus.CREATED)
    public RecordResponse addRecord(@PathVariable UUID id, @Valid @RequestBody RecordInput input) {
        return records.create(currentUser.id(), id, input);
    }

    @PostMapping("/{id}/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduleResponse addSchedule(@PathVariable UUID id, @Valid @RequestBody ScheduleInput input) {
        return schedules.create(currentUser.id(), id, input);
    }
}
