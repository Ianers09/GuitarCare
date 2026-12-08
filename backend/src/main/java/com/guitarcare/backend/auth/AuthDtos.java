package com.guitarcare.backend.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Full name is required.") @Size(min = 2, max = 120, message = "Full name must be 2 to 120 characters.") String fullName,
            @NotBlank(message = "Email is required.") @Email(message = "Enter a valid email address.") @Size(max = 254) String email,
            @NotBlank(message = "Password is required.") @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters.")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Password must contain at least one letter and one number.") String password
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required.") @Email(message = "Enter a valid email address.") @Size(max = 254) String email,
            @NotBlank(message = "Password is required.") @Size(max = 72) String password
    ) {}

    public record ProfileRequest(
            @NotBlank(message = "Full name is required.") @Size(min = 2, max = 120, message = "Full name must be 2 to 120 characters.") String fullName) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required.") @Size(max = 72) String currentPassword,
            @NotBlank(message = "New password is required.") @Size(min = 8, max = 72, message = "New password must be 8 to 72 characters.")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "New password must contain at least one letter and one number.") String newPassword,
            @NotBlank(message = "Please confirm the new password.") String confirmPassword) {}

    public record ForgotRequest(@NotBlank(message = "Email is required.") @Email(message = "Enter a valid email address.") @Size(max = 254) String email) {}

    public record ResetRequest(
            @NotBlank(message = "The reset token is missing.") @Size(max = 200) String token,
            @NotBlank(message = "New password is required.") @Size(min = 8, max = 72, message = "New password must be 8 to 72 characters.")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "New password must contain at least one letter and one number.") String newPassword,
            @NotBlank(message = "Please confirm the new password.") String confirmPassword) {}

    /** Public view of a user: never includes the password hash. */
    public record UserResponse(UUID id, String fullName, String email, String role, Instant createdAt) {
        public static UserResponse from(AppUser user) {
            return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(), user.getCreatedAt());
        }
    }

    public record MessageResponse(String message) {}
}
