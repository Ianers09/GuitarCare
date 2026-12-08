package com.guitarcare.backend.admin;

import com.guitarcare.backend.common.CurrentUser;
import com.guitarcare.backend.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.guitarcare.backend.admin.AdminDtos.*;

/** Admin-only user management. Enforced by URL rules (/api/admin/**) and @PreAuthorize. */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final AdminUserService service;
    private final CurrentUser currentUser;

    public AdminUserController(AdminUserService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public PageResponse<AdminUserResponse> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
                                                @RequestParam(required = false) String q) {
        return service.list(page, size, q);
    }

    @GetMapping("/stats")
    public AdminStats stats() {
        return service.stats();
    }

    @GetMapping("/{id}")
    public AdminUserResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public AdminUserResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request) {
        return service.update(currentUser.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(currentUser.id(), id);
    }
}
