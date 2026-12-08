package com.guitarcare.backend.auth;

import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.CurrentUser;
import com.guitarcare.backend.mail.MailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import static com.guitarcare.backend.auth.AuthDtos.*;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    private final AppUserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final CurrentUser currentUser;
    private final String publicAppUrl;
    private final SecureRandom random = new SecureRandom();

    public AccountController(AppUserRepository users, PasswordResetTokenRepository tokens, PasswordEncoder encoder,
                             MailService mail, CurrentUser currentUser,
                             @Value("${app.public-url:http://localhost:5173}") String publicAppUrl) {
        this.users = users;
        this.tokens = tokens;
        this.encoder = encoder;
        this.mail = mail;
        this.currentUser = currentUser;
        this.publicAppUrl = publicAppUrl;
    }

    private AppUser me() {
        return users.findById(currentUser.id()).orElseThrow(() -> ApiException.unauthorized("Please sign in again."));
    }

    @GetMapping("/profile")
    @PreAuthorize("hasRole('USER')")
    public UserResponse profile() {
        return UserResponse.from(me());
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('USER')")
    @Transactional
    public UserResponse updateProfile(@Valid @RequestBody ProfileRequest body) {
        AppUser user = me();
        user.updateFullName(body.fullName().trim());
        return UserResponse.from(users.save(user));
    }

    @PutMapping("/avatar")
    @PreAuthorize("hasRole('USER')")
    @Transactional
    public UserResponse updateAvatar(@Valid @RequestBody AvatarRequest body) {
        AppUser user = me();
        String url = body.avatarUrl() == null || body.avatarUrl().isBlank() ? null : body.avatarUrl().trim();
        user.updateAvatarUrl(url);
        return UserResponse.from(users.save(user));
    }

    @PostMapping("/change-password")
    @PreAuthorize("hasRole('USER')")
    @Transactional
    public MessageResponse changePassword(@Valid @RequestBody ChangePasswordRequest body, HttpServletRequest request) {
        AppUser user = me();
        if (!encoder.matches(body.currentPassword(), user.getPasswordHash()))
            throw ApiException.badRequest("Your current password is incorrect.");
        if (!body.newPassword().equals(body.confirmPassword()))
            throw ApiException.badRequest("New password and confirmation do not match.");
        if (encoder.matches(body.newPassword(), user.getPasswordHash()))
            throw ApiException.badRequest("Choose a password different from your current password.");
        user.updatePasswordHash(encoder.encode(body.newPassword()));
        users.save(user);
        tokens.deleteByUserId(user.getId());
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return new MessageResponse("Password changed. Please sign in with your new password.");
    }

    @PostMapping("/forgot-password")
    @Transactional
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotRequest body) {
        String email = body.email().trim().toLowerCase(Locale.ROOT);
        // Same response for known and unknown emails so accounts cannot be enumerated.
        users.findByEmail(email).ifPresent(user -> {
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            tokens.deleteByUserId(user.getId());
            tokens.save(new PasswordResetToken(user.getId(), sha256(raw), Instant.now().plusSeconds(30 * 60)));
            mail.sendPasswordReset(user.getEmail(), publicAppUrl.replaceAll("/+$", "") + "/reset-password?token=" + raw);
        });
        return new MessageResponse("If an account exists for that email, a password reset link has been sent.");
    }

    @PostMapping("/reset-password")
    @Transactional
    public MessageResponse resetPassword(@Valid @RequestBody ResetRequest body) {
        if (!body.newPassword().equals(body.confirmPassword()))
            throw ApiException.badRequest("New password and confirmation do not match.");
        PasswordResetToken token = tokens.findByTokenHash(sha256(body.token())).orElse(null);
        if (token == null || token.getUsedAt() != null || token.getExpiresAt().isBefore(Instant.now()))
            throw ApiException.badRequest("This password reset link is invalid or has expired. Request a new one.");
        AppUser user = users.findById(token.getUserId())
                .orElseThrow(() -> ApiException.badRequest("This password reset link is invalid or has expired."));
        user.updatePasswordHash(encoder.encode(body.newPassword()));
        users.save(user);
        token.markUsed();
        tokens.save(token);
        return new MessageResponse("Password reset successfully. You can now sign in.");
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
