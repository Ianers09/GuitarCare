package com.guitarcare.backend.core;

import com.guitarcare.backend.TestSupport;
import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** End-to-end tests of the core feature through the real Spring Security filter chain and an H2 database. */
@SpringBootTest
@AutoConfigureMockMvc
class CoreFeatureHardeningTests {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired GuitarRepository guitars;
    @Autowired MaintenanceRecordRepository records;
    @Autowired MaintenanceScheduleRepository schedules;

    AppUser owner;
    MockHttpSession session;

    @BeforeEach
    void signIn() {
        owner = TestSupport.newUser(users);
        session = TestSupport.sessionFor(owner);
    }

    private String createGuitar(MockHttpSession as, String brand, String model) throws Exception {
        MvcResult result = mvc.perform(post("/api/guitars").session(as).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\"" + brand + "\",\"model\":\"" + model + "\",\"type\":\"Electric\",\"purchaseDate\":\"2024-01-10\"}"))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private String createSchedule(String guitarId, LocalDate due) throws Exception {
        MvcResult result = mvc.perform(post("/api/guitars/{id}/schedules", guitarId).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"Setup\",\"dueDate\":\"" + due + "\",\"notes\":\"Full setup\"}"))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    @Test
    @DisplayName("Valid request: creating a guitar returns 201 with a DTO (no owner id or internal fields)")
    void validGuitarCreateReturns201AndDto() throws Exception {
        mvc.perform(post("/api/guitars").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\"  Fender \",\"model\":\"Stratocaster\",\"type\":\"Electric\",\"purchaseDate\":\"2023-05-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.brand").value("Fender"))
                .andExpect(jsonPath("$.recordCount").value(0))
                .andExpect(jsonPath("$.owner").doesNotExist())
                .andExpect(jsonPath("$.userId").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("Invalid request: blank brand and future purchase date return 400 with field errors")
    void invalidGuitarReturns400WithFieldErrors() throws Exception {
        long before = guitars.count();
        mvc.perform(post("/api/guitars").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\" \",\"model\":\"FG800\",\"type\":\"Acoustic\",\"purchaseDate\":\"" + LocalDate.now().plusDays(3) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.brand").value("Brand is required."))
                .andExpect(jsonPath("$.fieldErrors.purchaseDate").value("Purchase date cannot be in the future."));
        assertThat(guitars.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("Unauthenticated request: core endpoint returns 401 JSON")
    void unauthenticatedRequestReturns401() throws Exception {
        mvc.perform(get("/api/guitars"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("Another user's record: reading, editing and deleting another user's guitar returns 404")
    void anotherUsersGuitarIsNotAccessible() throws Exception {
        String guitarId = createGuitar(session, "Gibson", "Les Paul");
        MockHttpSession intruder = TestSupport.sessionFor(TestSupport.newUser(users));

        mvc.perform(get("/api/guitars/{id}", guitarId).session(intruder)).andExpect(status().isNotFound());
        mvc.perform(get("/api/guitars/{id}/maintenance", guitarId).session(intruder)).andExpect(status().isNotFound());
        mvc.perform(put("/api/guitars/{id}", guitarId).session(intruder).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"brand\":\"Hacked\",\"model\":\"X\",\"type\":\"Electric\"}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/guitars/{id}", guitarId).session(intruder).with(csrf())).andExpect(status().isNotFound());

        assertThat(guitars.findById(UUID.fromString(guitarId))).get().extracting(Guitar::getBrand).isEqualTo("Gibson");
    }

    @Test
    @DisplayName("Another user's schedule cannot be completed or deleted by changing the id")
    void anotherUsersScheduleIsNotAccessible() throws Exception {
        String scheduleId = createSchedule(createGuitar(session, "Ibanez", "RG550"), LocalDate.now().plusDays(5));
        MockHttpSession intruder = TestSupport.sessionFor(TestSupport.newUser(users));
        mvc.perform(patch("/api/schedules/{id}/status", scheduleId).session(intruder).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"COMPLETED\"}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/schedules/{id}", scheduleId).session(intruder).with(csrf())).andExpect(status().isNotFound());
        assertThat(schedules.findById(UUID.fromString(scheduleId))).get()
                .extracting(MaintenanceSchedule::getStatus).isEqualTo(ScheduleStatus.UPCOMING);
    }

    @Test
    @DisplayName("State-changing request without a CSRF token is rejected with 403")
    void missingCsrfTokenReturns403() throws Exception {
        mvc.perform(post("/api/guitars").session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\"Yamaha\",\"model\":\"Pacifica\",\"type\":\"Electric\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Business rule: double-booking the same maintenance on the same day returns 409")
    void doubleBookingReturns409() throws Exception {
        String guitarId = createGuitar(session, "PRS", "Custom 24");
        LocalDate due = LocalDate.now().plusDays(7);
        createSchedule(guitarId, due);
        mvc.perform(post("/api/guitars/{id}/schedules", guitarId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"Setup\",\"dueDate\":\"" + due + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already scheduled")));
    }

    @Test
    @DisplayName("Business rule: a schedule due in the past returns 400 and is not saved")
    void pastDueScheduleReturns400() throws Exception {
        String guitarId = createGuitar(session, "Martin", "D-28");
        long before = schedules.count();
        mvc.perform(post("/api/guitars/{id}/schedules", guitarId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"Cleaning\",\"dueDate\":\"" + LocalDate.now().minusDays(1) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dueDate").value("Due date must be today or later."));
        assertThat(schedules.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("Business rule: maintenance cannot be dated before the guitar's purchase date")
    void recordBeforePurchaseDateReturns400() throws Exception {
        String guitarId = createGuitar(session, "Taylor", "214ce");
        mvc.perform(post("/api/guitars/{id}/maintenance", guitarId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"Cleaning\",\"activityDate\":\"2020-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("purchase date")));
    }

    @Test
    @DisplayName("@Transactional: completing a schedule also writes the maintenance record; finished schedules are locked")
    void completingScheduleCreatesRecord() throws Exception {
        String guitarId = createGuitar(session, "Epiphone", "SG");
        String scheduleId = createSchedule(guitarId, LocalDate.now());
        mvc.perform(patch("/api/schedules/{id}/status", scheduleId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedule.status").value("COMPLETED"))
                .andExpect(jsonPath("$.createdRecord.activityType").value("Setup"));
        mvc.perform(patch("/api/schedules/{id}/status", scheduleId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}")).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Cascade: deleting a guitar removes its maintenance records and schedules")
    void deletingGuitarCascades() throws Exception {
        String guitarId = createGuitar(session, "Squier", "Telecaster");
        mvc.perform(post("/api/guitars/{id}/maintenance", guitarId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"activityType\":\"Cleaning\",\"activityDate\":\"" + LocalDate.now() + "\"}")).andExpect(status().isCreated());
        createSchedule(guitarId, LocalDate.now().plusDays(3));

        mvc.perform(delete("/api/guitars/{id}", guitarId).session(session).with(csrf())).andExpect(status().isNoContent());

        UUID id = UUID.fromString(guitarId);
        assertThat(guitars.findById(id)).isEmpty();
        mvc.perform(get("/api/guitars/{id}/maintenance", guitarId).session(session)).andExpect(status().isNotFound());
        mvc.perform(get("/api/schedules").session(session)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/maintenance").session(session)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Pagination: list endpoints page results and reject oversized pages")
    void listIsPaginated() throws Exception {
        createGuitar(session, "Fender", "Jazzmaster");
        createGuitar(session, "Fender", "Jaguar");
        createGuitar(session, "Fender", "Mustang");
        mvc.perform(get("/api/guitars").param("page", "0").param("size", "2").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/guitars").param("size", "500").session(session)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Malformed JSON, bad UUIDs and external photo URLs return 400 without internals")
    void malformedInputReturns400() throws Exception {
        mvc.perform(post("/api/guitars").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{bad-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or contains invalid values."));
        mvc.perform(get("/api/guitars/not-a-uuid").session(session)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/guitars").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\"A\",\"model\":\"B\",\"type\":\"Electric\",\"photoUrl\":\"https://evil.example/x.png\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.photoUrl").exists());
    }

    @Test
    @DisplayName("Duplicate guitar submission returns 409")
    void duplicateGuitarReturns409() throws Exception {
        createGuitar(session, "Gretsch", "G2622");
        mvc.perform(post("/api/guitars").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\"gretsch\",\"model\":\"g2622\",\"type\":\"Electric\",\"purchaseDate\":\"2024-01-10\"}"))
                .andExpect(status().isConflict());
    }
}
