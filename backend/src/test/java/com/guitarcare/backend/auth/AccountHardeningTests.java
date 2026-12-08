package com.guitarcare.backend.auth;

import com.guitarcare.backend.TestSupport;
import com.guitarcare.backend.mail.MailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AccountHardeningTests {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @MockitoBean MailService mail;

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private void register(String name, String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isCreated());
    }

    /** The code that would have been emailed for this address. */
    private String emailedCode(String email) {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mail, atLeastOnce()).sendVerificationCode(eq(email), org.mockito.ArgumentMatchers.anyString(), code.capture());
        return code.getValue();
    }

    @Test
    void registerCreatesDisabledAccountHashesPasswordAndEmailsCode() throws Exception {
        String email = uniqueEmail("reg");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ada Player\",\"email\":\"" + email + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.verificationRequired").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());

        AppUser saved = users.findByEmail(email).orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2a$12$");
        assertThat(saved.isEmailVerified()).isFalse();
        assertThat(saved.getVerificationCodeHash()).isNotBlank().doesNotContain(emailedCode(email));
        assertThat(emailedCode(email)).matches("\\d{6}");
        verify(mail, never()).sendWelcome(anyString(), anyString());
    }

    @Test
    void unverifiedAccountCannotSignInUntilCodeIsConfirmed() throws Exception {
        String email = uniqueEmail("verify");
        register("Lee Strummer", email);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"code\":\"" + emailedCode(email) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn().getRequest().getSession(false);

        mvc.perform(get("/api/guitars").session(session)).andExpect(status().isOk());
        verify(mail).sendWelcome(email, "Lee Strummer");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Strings123\"}")).andExpect(status().isOk());
    }

    @Test
    void wrongCodesAreCountedAndLockedAfterFiveAttempts() throws Exception {
        String email = uniqueEmail("wrong");
        register("Wrong Code", email);
        String real = emailedCode(email);
        String wrong = real.equals("000000") ? "111111" : "000000";

        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"code\":\"" + wrong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("That code is incorrect. 4 attempts left."));
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"" + email + "\",\"code\":\"" + wrong + "\"}"));
        }
        // Even the right code is refused once the attempts are used up.
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"code\":\"" + real + "\"}"))
                .andExpect(status().isTooManyRequests());
        assertThat(users.findByEmail(email).orElseThrow().isEmailVerified()).isFalse();

        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"code\":\"12ab\"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.code").exists());
    }

    @Test
    void resendIsRateLimited() throws Exception {
        String email = uniqueEmail("resend");
        register("Re Send", email);
        mvc.perform(post("/api/auth/resend-code").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isTooManyRequests());
        // Unknown emails get the same neutral answer as valid ones (no account probing).
        mvc.perform(post("/api/auth/resend-code").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody-" + UUID.randomUUID() + "@example.com\"}")).andExpect(status().isOk());
    }

    @Test
    void duplicateEmailAndWeakPasswordAreRejected() throws Exception {
        AppUser existing = TestSupport.newUser(users);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ada\",\"email\":\"" + existing.getEmail().toUpperCase() + "\",\"password\":\"Strings123\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        AppUser user = TestSupport.newUser(users);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"Wrong12345\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void authenticatedRequestsKeepTheSameSessionAndCsrfCookie() throws Exception {
        String email = uniqueEmail("stable");
        register("Sam Stable", email);
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"code\":\"" + emailedCode(email) + "\"}")).andExpect(status().isOk());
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
        MockHttpSession session = TestSupport.sessionFor(TestSupport.newUser(users));
        String cdn = "https://res.cloudinary.com/demo/image/upload/v1/guitarcare/avatar.jpg";
        mvc.perform(put("/api/account/avatar").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avatarUrl\":\"" + cdn + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.avatarUrl").value(cdn));
        mvc.perform(put("/api/account/avatar").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avatarUrl\":\"https://evil.example/me.png\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.avatarUrl").exists());
        mvc.perform(put("/api/account/avatar").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avatarUrl\":\"\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.avatarUrl").doesNotExist());
    }

    @Test
    void sessionForDeletedUserReturns401() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("GUITARCARE_USER_ID", UUID.randomUUID().toString());
        mvc.perform(get("/api/dashboard").session(session)).andExpect(status().isUnauthorized());
    }

    private static String anyString() { return org.mockito.ArgumentMatchers.anyString(); }
}
