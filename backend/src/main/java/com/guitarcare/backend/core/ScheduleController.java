package com.guitarcare.backend.core;

import com.guitarcare.backend.common.CurrentUser;
import com.guitarcare.backend.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.guitarcare.backend.core.CoreDtos.*;

@RestController
@RequestMapping("/api/schedules")
@PreAuthorize("hasRole('USER')")
public class ScheduleController {
    private final MaintenanceScheduleService schedules;
    private final CurrentUser currentUser;

    public ScheduleController(MaintenanceScheduleService schedules, CurrentUser currentUser) {
        this.schedules = schedules;
        this.currentUser = currentUser;
    }

    @GetMapping
    public PageResponse<ScheduleResponse> list(@RequestParam(required = false) ScheduleStatus status,
                                               @RequestParam(required = false) UUID guitarId,
                                               @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return schedules.list(currentUser.id(), status, guitarId, page, size);
    }

    @GetMapping("/{id}")
    public ScheduleResponse get(@PathVariable UUID id) {
        return schedules.get(currentUser.id(), id);
    }

    @PutMapping("/{id}")
    public ScheduleResponse update(@PathVariable UUID id, @Valid @RequestBody ScheduleInput input) {
        return schedules.update(currentUser.id(), id, input);
    }

    @PatchMapping("/{id}/status")
    public StatusChangeResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusInput input) {
        return schedules.changeStatus(currentUser.id(), id, input.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        schedules.delete(currentUser.id(), id);
    }
}
