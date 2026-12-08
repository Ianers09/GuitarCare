package com.guitarcare.backend.admin;

import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.PageResponse;
import com.guitarcare.backend.common.Pages;
import com.guitarcare.backend.core.GuitarRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

import static com.guitarcare.backend.admin.AdminDtos.*;

/** User management for administrators. Admins cannot lock themselves out or remove the last admin. */
@Service
public class AdminUserService {
    private final AppUserRepository users;
    private final GuitarRepository guitars;
    private final PasswordEncoder encoder;

    public AdminUserService(AppUserRepository users, GuitarRepository guitars, PasswordEncoder encoder) {
        this.users = users;
        this.guitars = guitars;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(int page, int size, String query) {
        var pageable = Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Page<AppUser> result = q.isEmpty() ? users.findAll(pageable) : users.search("%" + q.replace("%", "\\%") + "%", pageable);
        return PageResponse.from(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public AdminStats stats() {
        long total = users.count();
        long unverified = users.findAll().stream().filter(u -> !u.isEmailVerified()).count();
        return new AdminStats(total, users.countByRole(AppUser.ROLE_ADMIN), unverified);
    }

    @Transactional(readOnly = true)
    public AdminUserResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public AdminUserResponse create(CreateUserRequest in) {
        String email = normalize(in.email());
        if (users.existsByEmail(email)) throw ApiException.conflict("An account with this email already exists.");
        AppUser user = new AppUser(in.fullName().trim(), email, encoder.encode(in.password()));
        user.updateRole(in.role());
        user.setEmailVerified(in.emailVerified());
        return toResponse(users.save(user));
    }

    @Transactional
    public AdminUserResponse update(UUID actingAdminId, UUID id, UpdateUserRequest in) {
        AppUser user = find(id);
        String email = normalize(in.email());
        if (!email.equals(user.getEmail()) && users.existsByEmail(email)) {
            throw ApiException.conflict("Another account already uses this email.");
        }
        boolean demoting = user.isAdmin() && !AppUser.ROLE_ADMIN.equals(in.role());
        if (demoting && user.getId().equals(actingAdminId)) {
            throw ApiException.conflict("You can't remove your own admin access.");
        }
        if (demoting && users.countByRole(AppUser.ROLE_ADMIN) <= 1) {
            throw ApiException.conflict("There must be at least one admin.");
        }
        if (!in.emailVerified() && user.getId().equals(actingAdminId)) {
            throw ApiException.conflict("You can't mark your own account as unverified.");
        }
        user.updateFullName(in.fullName().trim());
        user.updateEmail(email);
        user.updateRole(in.role());
        user.setEmailVerified(in.emailVerified());
        if (in.password() != null && !in.password().isBlank()) user.updatePasswordHash(encoder.encode(in.password()));
        return toResponse(users.save(user));
    }

    /** Deletes the account; the database cascades to the user's guitars, records, schedules and tokens. */
    @Transactional
    public void delete(UUID actingAdminId, UUID id) {
        AppUser user = find(id);
        if (user.getId().equals(actingAdminId)) throw ApiException.conflict("You can't delete your own account here.");
        if (user.isAdmin() && users.countByRole(AppUser.ROLE_ADMIN) <= 1) {
            throw ApiException.conflict("There must be at least one admin.");
        }
        users.delete(user);
    }

    private AppUser find(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
    }

    private AdminUserResponse toResponse(AppUser u) {
        return AdminUserResponse.from(u, guitars.countByOwnerId(u.getId()));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
