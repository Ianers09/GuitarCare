package com.guitarcare.backend.admin;

import com.guitarcare.backend.TestSupport;
import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.mail.MailService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Admin user CRUD: role enforced on the backend, self-lockout prevented. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminUserTests {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @MockitoBean MailService mail;

    @Test
    void regularUsersAreForbiddenFromAdminEndpoints() throws Exception {
        MockHttpSession user = TestSupport.sessionFor(TestSupport.newUser(users));
        mvc.perform(get("/api/admin/users").session(user)).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(delete("/api/admin/users/{id}", UUID.randomUUID()).session(user).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanCreateReadUpdateAndDeleteUsers() throws Exception {
        MockHttpSession admin = TestSupport.sessionFor(TestSupport.newAdmin(users));
        String email = "managed-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";

        String id = JsonPath.read(mvc.perform(post("/api/admin/users").session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Managed User\",\"email\":\"" + email + "\",\"password\":\"Strings123\",\"role\":\"USER\",\"emailVerified\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/admin/users").param("q", "managed-").session(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].email").exists());

        mvc.perform(put("/api/admin/users/{id}", id).session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Renamed User\",\"email\":\"" + email + "\",\"password\":\"\",\"role\":\"ADMIN\",\"emailVerified\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Renamed User"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mvc.perform(delete("/api/admin/users/{id}", id).session(admin).with(csrf())).andExpect(status().isNoContent());
        assertThat(users.findById(UUID.fromString(id))).isEmpty();
    }

    @Test
    void adminCannotDeleteOrDemoteThemselves() throws Exception {
        AppUser self = TestSupport.newAdmin(users);
        MockHttpSession admin = TestSupport.sessionFor(self);
        mvc.perform(delete("/api/admin/users/{id}", self.getId()).session(admin).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/users/{id}", self.getId()).session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Me\",\"email\":\"" + self.getEmail() + "\",\"password\":\"\",\"role\":\"USER\",\"emailVerified\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You can't remove your own admin access."));
    }

    @Test
    void invalidAdminInputReturns400() throws Exception {
        MockHttpSession admin = TestSupport.sessionFor(TestSupport.newAdmin(users));
        mvc.perform(post("/api/admin/users").session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"email\":\"bad\",\"password\":\"short\",\"role\":\"OWNER\",\"emailVerified\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.role").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }
}
