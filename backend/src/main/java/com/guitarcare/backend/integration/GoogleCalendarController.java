package com.guitarcare.backend.integration;

import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.CurrentUser;
import com.guitarcare.backend.common.SessionKeys;
import com.guitarcare.backend.core.MaintenanceSchedule;
import com.guitarcare.backend.core.MaintenanceScheduleRepository;
import com.guitarcare.backend.core.ScheduleStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@PreAuthorize("hasRole('USER')")
public class GoogleCalendarController {
    private static final Logger log = LoggerFactory.getLogger(GoogleCalendarController.class);
    private final GoogleCalendarService calendar;
    private final MaintenanceScheduleRepository schedules;
    private final CurrentUser currentUser;
    private final String publicUrl;

    public GoogleCalendarController(GoogleCalendarService calendar, MaintenanceScheduleRepository schedules, CurrentUser currentUser,
                                    @Value("${app.public-url:http://localhost:5173}") String publicUrl) {
        this.calendar = calendar;
        this.schedules = schedules;
        this.currentUser = currentUser;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    public record CalendarStatus(boolean configured, boolean connected) {}
    public record AuthorizationUrl(String authorizationUrl) {}
    public record SyncResponse(String status, String eventUrl, String message) {}

    @GetMapping("/api/integrations/google-calendar/status")
    public CalendarStatus status() {
        return new CalendarStatus(calendar.isConfigured(), calendar.isConnected(currentUser.id()));
    }

    @PostMapping("/api/integrations/google-calendar/connect")
    public AuthorizationUrl connect(HttpServletRequest request) {
        String state = GoogleCalendarService.newState();
        String url = calendar.authorizationUrl(state);
        request.getSession(true).setAttribute(SessionKeys.GOOGLE_OAUTH_STATE, state);
        return new AuthorizationUrl(url);
    }

    /** Google redirects the browser here. Always answers with a redirect back to the React app. */
    @GetMapping("/api/integrations/google-calendar/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code, @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object expected = session == null ? null : session.getAttribute(SessionKeys.GOOGLE_OAUTH_STATE);
        if (session != null) session.removeAttribute(SessionKeys.GOOGLE_OAUTH_STATE);
        String outcome;
        if (error != null) {
            outcome = "denied";
        } else if (!(expected instanceof String s) || state == null
                || !MessageDigest.isEqual(s.getBytes(StandardCharsets.UTF_8), state.getBytes(StandardCharsets.UTF_8))) {
            log.warn("Rejected Google OAuth callback with an invalid state parameter.");
            outcome = "invalid";
        } else {
            try {
                GoogleCalendarService.requireCode(code);
                calendar.connect(currentUser.id(), code);
                outcome = "connected";
            } catch (ApiException ex) {
                outcome = "error";
            }
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, URI.create(publicUrl + "/schedules?calendar=" + outcome).toString()).build();
    }

    @DeleteMapping("/api/integrations/google-calendar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect() {
        calendar.disconnect(currentUser.id());
    }

    @PostMapping("/api/schedules/{id}/calendar")
    public SyncResponse sync(@PathVariable UUID id) {
        UUID userId = currentUser.id();
        MaintenanceSchedule schedule = schedules.findWithGuitar(id, userId).orElseThrow(() -> ApiException.notFound("Schedule not found."));
        if (schedule.getStatus() != ScheduleStatus.UPCOMING) {
            throw ApiException.conflict("Only upcoming schedules can be added to Google Calendar.");
        }
        if (schedule.getGoogleEventId() != null) {
            return new SyncResponse("ALREADY_SYNCED", schedule.getGoogleEventLink(), "This schedule is already in your Google Calendar.");
        }
        GoogleCalendarService.CalendarEvent event = calendar.createEvent(userId, schedule);
        schedule.linkCalendarEvent(event.id(), event.htmlLink());
        schedules.save(schedule);
        return new SyncResponse("SYNCED", event.htmlLink(), "Added to your Google Calendar.");
    }

    /** Fallback link endpoint so the UI can always offer a calendar option, even with no OAuth configured. */
    @GetMapping("/api/schedules/{id}/calendar-link")
    public SyncResponse link(@PathVariable UUID id) {
        MaintenanceSchedule schedule = schedules.findWithGuitar(id, currentUser.id()).orElseThrow(() -> ApiException.notFound("Schedule not found."));
        return new SyncResponse("TEMPLATE", GoogleCalendarService.templateUrl(schedule), "Opens a pre-filled Google Calendar event.");
    }

}
