package com.guitarcare.backend.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AccountHardeningTests {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @org.springframework.test.context.bean.override.mockito.MockitoBean com.guitarcare.backend.mail.MailService mail;

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    @Test
    void registerHashesPasswordWithBcryptAndNeverReturnsIt() throws Exception {
        String email = uniqueEmail("reg");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ada Player\",\"email\":\"" + email + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
        assertThat(users.findByEmail(email)).get().extracting(AppUser::getPasswordHash).asString().startsWith("$2a$12$");
        org.mockito.Mockito.verify(mail).sendWelcome(email, "Ada Player");

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ada Player\",\"email\":\"" + email.toUpperCase() + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void weakPasswordAndBadEmailReturn400() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginWithWrongPasswordReturns401AndValidLoginOpensSession() throws Exception {
        String email = uniqueEmail("login");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Lee Strummer\",\"email\":\"" + email + "\",\"password\":\"Strings123\"}")).andExpect(status().isCreated());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Wrong12345\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));

        MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        mvc.perform(get("/api/guitars").session(session)).andExpect(status().isOk());
    }

    @Test
    void authenticatedRequestsKeepTheSameSessionAndCsrfCookie() throws Exception {
        String email = uniqueEmail("stable");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Sam Stable\",\"email\":\"" + email + "\",\"password\":\"Strings123\"}")).andExpect(status().isCreated());
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        String sessionId = session.getId();
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/guitars").session(session))
                    .andExpect(status().isOk())
                    .andExpect(cookie().doesNotExist("XSRF-TOKEN"));
        }
        assertThat(session.getId()).as("session id must not rotate on every request").isEqualTo(sessionId);
    }

    @Test
    void profilePictureAcceptsOnlyUploadedImagesAndCanBeRemoved() throws Exception {
        AppUser user = com.guitarcare.backend.TestSupport.newUser(users);
        MockHttpSession session = com.guitarcare.backend.TestSupport.sessionFor(user);
        String cdn = "https://res.cloudinary.com/demo/image/upload/v1/guitarcare/avatar.jpg";

        mvc.perform(put("/api/account/avatar").session(session).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"avatarUrl\":\"" + cdn + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(cdn));

        mvc.perform(put("/api/account/avatar").session(session).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"avatarUrl\":\"https://evil.example/me.png\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.avatarUrl").exists());

        mvc.perform(put("/api/account/avatar").session(session).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"avatarUrl\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").doesNotExist());
    }

    @Test
    void sessionForDeletedUserReturns401() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("GUITARCARE_USER_ID", UUID.randomUUID().toString());
        mvc.perform(get("/api/dashboard").session(session)).andExpect(status().isUnauthorized());
    }
}
