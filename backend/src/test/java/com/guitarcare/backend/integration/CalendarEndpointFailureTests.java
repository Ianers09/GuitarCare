package com.guitarcare.backend.integration;

import com.guitarcare.backend.TestSupport;
import com.guitarcare.backend.auth.AppUserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Through the real API: an unavailable external system yields a clear JSON message and a fallback, never a 500. */
@SpringBootTest
@AutoConfigureMockMvc
class CalendarEndpointFailureTests {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;

    @Test
    void calendarSyncWhenGoogleIsUnavailableReturns503WithFallbackUrl() throws Exception {
        MockHttpSession session = TestSupport.sessionFor(TestSupport.newUser(users));
        String guitar = JsonPath.read(mvc.perform(post("/api/guitars").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"brand\":\"Yamaha\",\"model\":\"Revstar\",\"type\":\"Electric\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        String schedule = JsonPath.read(mvc.perform(post("/api/guitars/{id}/schedules", guitar).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"activityType\":\"Cleaning\",\"dueDate\":\"" + LocalDate.now().plusDays(2) + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(post("/api/schedules/{id}/calendar", schedule).session(session).with(csrf()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.fallbackUrl", startsWith("https://calendar.google.com/calendar/render")));
    }

    @Test
    void photoUploadWithoutCloudinaryStillSucceedsLocally() throws Exception {
        MockHttpSession session = TestSupport.sessionFor(TestSupport.newUser(users));
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
        mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "g.jpg", "image/jpeg", jpeg)).session(session).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storage").value("local"))
                .andExpect(jsonPath("$.secureUrl", startsWith("/api/uploads/images/")));
    }

    @Test
    void uploadRequiresAuthentication() throws Exception {
        mvc.perform(multipart("/api/uploads/image").file(new MockMultipartFile("file", "g.jpg", "image/jpeg", new byte[]{1})).with(csrf()))
                .andExpect(status().isUnauthorized());
    }
}
