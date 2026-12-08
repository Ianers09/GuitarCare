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
@RequestMapping("/api/maintenance")
@PreAuthorize("hasRole('USER')")
public class MaintenanceController {
    private final MaintenanceRecordService records;
    private final CurrentUser currentUser;

    public MaintenanceController(MaintenanceRecordService records, CurrentUser currentUser) {
        this.records = records;
        this.currentUser = currentUser;
    }

    @GetMapping
    public PageResponse<RecordResponse> all(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return records.all(currentUser.id(), page, size);
    }

    @PutMapping("/{id}")
    public RecordResponse update(@PathVariable UUID id, @Valid @RequestBody RecordInput input) {
        return records.update(currentUser.id(), id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        records.delete(currentUser.id(), id);
    }
}
