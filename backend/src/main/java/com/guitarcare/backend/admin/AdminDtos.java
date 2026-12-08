package com.guitarcare.backend.admin;

import com.guitarcare.backend.auth.AppUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AdminDtos {
    private AdminDtos() {}

    static final String ROLES = "USER|ADMIN";
    static final String PASSWORD_RULE = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$";
    /** An email address, or the administrator username "admin". */
    static final String LOGIN_ID = "^(admin|[^@\\s]+@[^@\\s]+\\.[^@\\s]+)$";

    public record CreateUserRequest(
            @NotBlank(message = "Full name is required.") @Size(min = 2, max = 120, message = "Full name must be 2 to 120 characters.") String fullName,
            @NotBlank(message = "Email is required.") @Pattern(regexp = LOGIN_ID, message = "Enter a valid email address.") @Size(max = 254) String email,
            @NotBlank(message = "Password is required.")
            @Pattern(regexp = PASSWORD_RULE, message = "Password must be 8 to 72 characters with at least one letter and one number.") String password,
            @NotBlank(message = "Role is required.") @Pattern(regexp = ROLES, message = "Role must be USER or ADMIN.") String role,
            @NotNull(message = "Choose whether the email is verified.") Boolean emailVerified) {}

    /** Password is optional on update: leave it empty to keep the current one. */
    public record UpdateUserRequest(
            @NotBlank(message = "Full name is required.") @Size(min = 2, max = 120, message = "Full name must be 2 to 120 characters.") String fullName,
            @NotBlank(message = "Email is required.") @Pattern(regexp = LOGIN_ID, message = "Enter a valid email address.") @Size(max = 254) String email,
            @Pattern(regexp = "^$|" + PASSWORD_RULE, message = "Password must be 8 to 72 characters with at least one letter and one number.") String password,
            @NotBlank(message = "Role is required.") @Pattern(regexp = ROLES, message = "Role must be USER or ADMIN.") String role,
            @NotNull(message = "Choose whether the email is verified.") Boolean emailVerified) {}

    public record AdminUserResponse(UUID id, String fullName, String email, String role, boolean emailVerified,
                                    String avatarUrl, long guitarCount, Instant createdAt) {
        static AdminUserResponse from(AppUser u, long guitarCount) {
            return new AdminUserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.isEmailVerified(),
                    u.getAvatarUrl(), guitarCount, u.getCreatedAt());
        }
    }

    public record AdminStats(long totalUsers, long admins, long unverified) {}
}
