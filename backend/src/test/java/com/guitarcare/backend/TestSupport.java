package com.guitarcare.backend;

import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.SessionKeys;
import org.springframework.mock.web.MockHttpSession;

import java.util.UUID;

public final class TestSupport {
    private TestSupport() {}

    /** A verified, regular user. */
    public static AppUser newUser(AppUserRepository users) {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        AppUser user = new AppUser("Test User " + unique, "user-" + unique + "@example.com",
                "$2a$12$notARealHashButLongEnoughToStore0000000000000000000000");
        user.markEmailVerified();
        return users.save(user);
    }

    /** A verified administrator. */
    public static AppUser newAdmin(AppUserRepository users) {
        AppUser admin = newUser(users);
        admin.updateRole(AppUser.ROLE_ADMIN);
        return users.save(admin);
    }

    public static MockHttpSession sessionFor(AppUser user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.USER_ID, user.getId().toString());
        return session;
    }
}
