package com.guitarcare.backend.admin;

import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Creates the administrator account from ADMIN_EMAIL / ADMIN_PASSWORD on startup (credentials never live in code).
 * An existing account with that email is promoted to ADMIN and its password is synced with ADMIN_PASSWORD.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;
    private final String name;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder encoder,
                          @Value("${app.admin.email:}") String email,
                          @Value("${app.admin.password:}") String password,
                          @Value("${app.admin.name:Administrator}") String name) {
        this.users = users;
        this.encoder = encoder;
        this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        this.password = password == null ? "" : password;
        this.name = name;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty() || password.isEmpty()) return;
        AppUser admin = users.findByEmail(email).orElse(null);
        if (admin == null) {
            admin = new AppUser(name, email, encoder.encode(password));
            log.info("Created administrator account {}", email);
        } else {
            if (!admin.isAdmin()) log.info("Promoted {} to administrator", email);
            if (!encoder.matches(password, admin.getPasswordHash())) {
                admin.updatePasswordHash(encoder.encode(password));
                log.info("Updated administrator password for {} from configuration", email);
            }
        }
        admin.updateRole(AppUser.ROLE_ADMIN);
        admin.markEmailVerified();
        users.save(admin);
    }
}
