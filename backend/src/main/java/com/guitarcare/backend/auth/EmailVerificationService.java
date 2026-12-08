package com.guitarcare.backend.auth;

import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.mail.MailService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Issues and checks the 6-digit email verification code. Only a SHA-256 hash of the code is stored;
 * codes expire after 15 minutes, allow 5 attempts, and can be re-sent at most once a minute.
 */
@Service
public class EmailVerificationService {
    public static final String NOT_VERIFIED = "EMAIL_NOT_VERIFIED";
    static final Duration CODE_TTL = Duration.ofMinutes(15);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    static final int MAX_ATTEMPTS = 5;

    private final AppUserRepository users;
    private final MailService mail;
    private final SecureRandom random = new SecureRandom();

    public EmailVerificationService(AppUserRepository users, MailService mail) {
        this.users = users;
        this.mail = mail;
    }

    /** Creates a fresh code for the user and emails it. */
    @Transactional
    public void issueCode(AppUser user) {
        String code = String.format("%06d", random.nextInt(1_000_000));
        Instant now = Instant.now();
        user.startVerification(hash(code), now.plus(CODE_TTL), now);
        users.save(user);
        mail.sendVerificationCode(user.getEmail(), user.getFullName(), code);
    }

    /** Re-sends a code if the cooldown has passed. Returns seconds to wait (0 if a code was sent). */
    @Transactional
    public long resendIfAllowed(AppUser user) {
        Instant last = user.getVerificationSentAt();
        if (last != null) {
            long wait = RESEND_COOLDOWN.minus(Duration.between(last, Instant.now())).toSeconds();
            if (wait > 0) return wait;
        }
        issueCode(user);
        return 0;
    }

    /** Resend endpoint: same response for unknown and already-verified emails so accounts can't be probed. */
    @Transactional
    public void resend(String rawEmail) {
        users.findByEmail(normalize(rawEmail)).filter(u -> !u.isEmailVerified()).ifPresent(user -> {
            long wait = resendIfAllowed(user);
            if (wait > 0) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait " + wait + " seconds before requesting another code.");
            }
        });
    }

    /** Confirms the code and enables the account. */
    @Transactional(noRollbackFor = ApiException.class)
    public AppUser verify(String rawEmail, String code) {
        AppUser user = users.findByEmail(normalize(rawEmail))
                .orElseThrow(() -> ApiException.badRequest("That code is incorrect or has expired. Request a new one."));
        if (user.isEmailVerified()) {
            throw ApiException.conflict("This email address is already verified. You can sign in.");
        }
        if (user.getVerificationCodeHash() == null || user.getVerificationExpiresAt() == null
                || user.getVerificationExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("That code has expired. Request a new one.");
        }
        if (user.getVerificationAttempts() >= MAX_ATTEMPTS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many incorrect attempts. Request a new code.");
        }
        boolean matches = MessageDigest.isEqual(hash(code).getBytes(StandardCharsets.UTF_8),
                user.getVerificationCodeHash().getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            user.recordFailedVerification();
            users.save(user);
            int left = MAX_ATTEMPTS - user.getVerificationAttempts();
            throw ApiException.badRequest(left > 0
                    ? "That code is incorrect. " + left + (left == 1 ? " attempt" : " attempts") + " left."
                    : "Too many incorrect attempts. Request a new code.");
        }
        user.markEmailVerified();
        AppUser saved = users.save(user);
        mail.sendWelcome(saved.getEmail(), saved.getFullName());
        return saved;
    }

    static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
