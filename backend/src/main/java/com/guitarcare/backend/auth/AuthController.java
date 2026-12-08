package com.guitarcare.backend.auth;

import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.SessionKeys;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.UUID;

import static com.guitarcare.backend.auth.AuthDtos.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService verification;

    public AuthController(AppUserRepository users, PasswordEncoder passwordEncoder, EmailVerificationService verification) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.verification = verification;
    }

    /** Creates a disabled account and emails a 6-digit code. The account can't sign in until the code is confirmed. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(noRollbackFor = ApiException.class)
    public RegistrationResponse register(@Valid @RequestBody RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        AppUser existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            if (!existing.isEmailVerified()) {
                verification.resendIfAllowed(existing);
                throw new ApiException(HttpStatus.CONFLICT,
                        "This email is registered but not verified yet. Enter the code we sent to finish setting up the account.",
                        EmailVerificationService.NOT_VERIFIED);
            }
            throw ApiException.conflict("An account with this email already exists.");
        }
        AppUser user = users.save(new AppUser(request.fullName().trim(), email, passwordEncoder.encode(request.password())));
        verification.issueCode(user);
        return new RegistrationResponse(email, true, "We sent a 6-digit code to " + email + ".");
    }

    /** Confirms the code, enables the account and signs the user in. */
    @PostMapping("/verify-email")
    public UserResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request, HttpServletRequest servletRequest) {
        AppUser user = verification.verify(request.email(), request.code());
        startSession(servletRequest, user);
        return UserResponse.from(user);
    }

    @PostMapping("/resend-code")
    public MessageResponse resendCode(@Valid @RequestBody ResendCodeRequest request) {
        verification.resend(request.email());
        return new MessageResponse("If that account is waiting for verification, a new code has been sent.");
    }

    @PostMapping("/login")
    @Transactional(noRollbackFor = ApiException.class)
    public UserResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password.");
        }
        if (!user.isEmailVerified()) {
            verification.resendIfAllowed(user);
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Confirm your email address first. We sent a 6-digit code to " + user.getEmail() + ".",
                    EmailVerificationService.NOT_VERIFIED);
        }
        startSession(servletRequest, user);
        return UserResponse.from(user);
    }

    @GetMapping("/me")
    public UserResponse me(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object raw = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(raw instanceof String id)) throw ApiException.unauthorized("Not signed in.");
        try {
            return users.findById(UUID.fromString(id)).filter(AppUser::isEmailVerified).map(UserResponse::from)
                    .orElseThrow(() -> ApiException.unauthorized("Your account is no longer available."));
        } catch (IllegalArgumentException ex) {
            session.invalidate();
            throw ApiException.unauthorized("Invalid session.");
        }
    }

    @PostMapping("/logout")
    public MessageResponse logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return new MessageResponse("Signed out successfully.");
    }

    /** New session on every sign-in (session fixation protection). */
    private static void startSession(HttpServletRequest request, AppUser user) {
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true).setAttribute(SessionKeys.USER_ID, user.getId().toString());
    }
}
