package com.guitarcare.backend;

import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.SessionKeys;
import org.springframework.mock.web.MockHttpSession;

import java.util.UUID;

public final class TestSupport {
    private TestSupport() {}

    public static AppUser newUser(AppUserRepository users) {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        return users.save(new AppUser("Test User " + unique, "user-" + unique + "@example.com",
                "$2a$12$notARealHashButLongEnoughToStore0000000000000000000000"));
    }

    public static MockHttpSession sessionFor(AppUser user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.USER_ID, user.getId().toString());
        return session;
    }
}
