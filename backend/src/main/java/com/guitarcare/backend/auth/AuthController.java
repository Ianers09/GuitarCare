package com.guitarcare.backend.auth;

import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.SessionKeys;
import com.guitarcare.backend.mail.MailService;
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
    private final MailService mail;

    public AuthController(AppUserRepository users, PasswordEncoder passwordEncoder, MailService mail) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw ApiException.conflict("An account with this email already exists.");
        AppUser user = users.save(new AppUser(request.fullName().trim(), email, passwordEncoder.encode(request.password())));
        mail.sendWelcome(user.getEmail(), user.getFullName());
        return UserResponse.from(user);
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password.");
        }
        HttpSession old = servletRequest.getSession(false);
        if (old != null) old.invalidate();
        servletRequest.getSession(true).setAttribute(SessionKeys.USER_ID, user.getId().toString());
        return UserResponse.from(user);
    }

    @GetMapping("/me")
    public UserResponse me(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object raw = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(raw instanceof String id)) throw ApiException.unauthorized("Not signed in.");
        try {
            return users.findById(UUID.fromString(id)).map(UserResponse::from)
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
}
