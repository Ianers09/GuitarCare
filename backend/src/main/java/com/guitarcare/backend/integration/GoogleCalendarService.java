package com.guitarcare.backend.integration;

import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.ExternalServiceException;
import com.guitarcare.backend.core.MaintenanceSchedule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * External system 2: Google Calendar (OAuth 2.0 + Calendar API v3), called only from the backend.
 * Client secret and tokens never reach the browser. Every failure is logged and the user receives a
 * pre-filled Google Calendar link as a fallback instead of an error page.
 */
@Service
public class GoogleCalendarService {
    private static final Logger log = LoggerFactory.getLogger(GoogleCalendarService.class);
    static final String SCOPE = "https://www.googleapis.com/auth/calendar.events";

    private final GoogleCalendarConnectionRepository connections;
    private final AppUserRepository users;
    private final RestClient http;
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final String authUri;
    private final String tokenUri;
    private final String apiBase;

    @Autowired
    public GoogleCalendarService(GoogleCalendarConnectionRepository connections, AppUserRepository users,
                                 @Value("${google.client-id:}") String clientId,
                                 @Value("${google.client-secret:}") String clientSecret,
                                 @Value("${google.redirect-uri}") String redirectUri,
                                 @Value("${google.auth-uri}") String authUri,
                                 @Value("${google.token-uri}") String tokenUri,
                                 @Value("${google.calendar-api-base}") String apiBase,
                                 @Value("${integrations.http.connect-timeout:5s}") Duration connectTimeout,
                                 @Value("${integrations.http.read-timeout:15s}") Duration readTimeout) {
        this(connections, users, OutboundHttp.client(connectTimeout, readTimeout), clientId, clientSecret, redirectUri, authUri, tokenUri, apiBase);
    }

    GoogleCalendarService(GoogleCalendarConnectionRepository connections, AppUserRepository users, RestClient http,
                          String clientId, String clientSecret, String redirectUri, String authUri, String tokenUri, String apiBase) {
        this.connections = connections;
        this.users = users;
        this.http = http;
        this.clientId = clientId == null ? "" : clientId.trim();
        this.clientSecret = clientSecret == null ? "" : clientSecret.trim();
        this.redirectUri = redirectUri;
        this.authUri = authUri;
        this.tokenUri = tokenUri;
        this.apiBase = apiBase.replaceAll("/+$", "");
    }

    public boolean isConfigured() {
        return !clientId.isEmpty() && !clientSecret.isEmpty();
    }

    public boolean isConnected(UUID userId) {
        return connections.existsById(userId);
    }

    public String authorizationUrl(String state) {
        if (!isConfigured()) {
            throw new ExternalServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Google Calendar is not configured on this server. Use the pre-filled event link instead.", null);
        }
        return UriComponentsBuilder.fromUriString(authUri)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", SCOPE)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("include_granted_scopes", "true")
                .queryParam("state", state)
                .encode().build().toUriString();
    }

    /** Exchanges the OAuth code for tokens and stores them for the signed-in user. */
    public void connect(UUID userId, String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");
        Map<String, Object> token = tokenRequest(form, "authorization-code exchange");
        String refresh = (String) token.get("refresh_token");
        GoogleCalendarConnection connection = connections.findById(userId).orElse(null);
        if (connection == null) {
            if (refresh == null) {
                throw new ExternalServiceException(HttpStatus.BAD_GATEWAY, "Google did not grant offline access. Try connecting again.", null);
            }
            connection = new GoogleCalendarConnection(users.getReferenceById(userId), refresh);
        } else if (refresh != null) {
            connection.updateRefreshToken(refresh);
        }
        connection.updateAccessToken((String) token.get("access_token"), expiry(token));
        connections.save(connection);
    }

    public void disconnect(UUID userId) {
        connections.findById(userId).ifPresent(connections::delete);
    }

    /** Creates an all-day event for the schedule in the user's primary calendar. */
    public CalendarEvent createEvent(UUID userId, MaintenanceSchedule schedule) {
        String fallback = templateUrl(schedule);
        if (!isConfigured()) {
            throw new ExternalServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Google Calendar sync is not configured on this server. You can add the event with the pre-filled link instead.", fallback);
        }
        GoogleCalendarConnection connection = connections.findById(userId).orElseThrow(() ->
                new ExternalServiceException(HttpStatus.CONFLICT, "Connect your Google Calendar first, or use the pre-filled event link.", fallback));
        String accessToken = validAccessToken(connection, fallback);
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("summary", "GuitarCare: " + schedule.getActivityType() + " — " + schedule.getGuitar().getDisplayName());
        event.put("description", schedule.getNotes() == null ? "Scheduled guitar maintenance from GuitarCare." : schedule.getNotes());
        event.put("start", Map.of("date", schedule.getDueDate().toString()));
        event.put("end", Map.of("date", schedule.getDueDate().plusDays(1).toString()));
        event.put("reminders", Map.of("useDefault", true));
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> created = http.post()
                    .uri(apiBase + "/calendars/primary/events")
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(event)
                    .retrieve()
                    .body(Map.class);
            if (created == null || !(created.get("id") instanceof String id)) {
                log.error("Google Calendar returned no event id for schedule {}", schedule.getId());
                throw unavailable(fallback);
            }
            return new CalendarEvent(id, (String) created.get("htmlLink"));
        } catch (RestClientResponseException ex) {
            log.error("Google Calendar API error {} while creating an event: {}", ex.getStatusCode().value(), ex.getResponseBodyAsString());
            if (ex.getStatusCode().value() == 401 || ex.getStatusCode().value() == 403) {
                connections.delete(connection);
                throw new ExternalServiceException(HttpStatus.CONFLICT,
                        "Google Calendar access was revoked. Reconnect your calendar, or use the pre-filled event link.", fallback);
            }
            throw unavailable(fallback);
        } catch (RestClientException ex) {
            log.error("Google Calendar is unreachable ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
            throw unavailable(fallback);
        }
    }

    private String validAccessToken(GoogleCalendarConnection connection, String fallback) {
        Instant expires = connection.getAccessTokenExpiresAt();
        if (connection.getAccessToken() != null && expires != null && expires.isAfter(Instant.now().plusSeconds(60))) {
            return connection.getAccessToken();
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", connection.getRefreshToken());
        form.add("grant_type", "refresh_token");
        Map<String, Object> token;
        try {
            token = tokenRequest(form, "token refresh");
        } catch (ExternalServiceException ex) {
            throw new ExternalServiceException(ex.getStatus(), ex.getMessage(), fallback);
        }
        connection.updateAccessToken((String) token.get("access_token"), expiry(token));
        connections.save(connection);
        return connection.getAccessToken();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> tokenRequest(MultiValueMap<String, String> form, String purpose) {
        try {
            Map<String, Object> token = http.post().uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            if (token == null || !(token.get("access_token") instanceof String)) {
                log.error("Google OAuth {} returned no access token.", purpose);
                throw unavailable(null);
            }
            return token;
        } catch (RestClientResponseException ex) {
            log.error("Google OAuth {} failed with {}: {}", purpose, ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw new ExternalServiceException(HttpStatus.BAD_GATEWAY, "Google rejected the calendar authorization. Please reconnect.", null);
        } catch (RestClientException ex) {
            log.error("Google OAuth {} unreachable ({}): {}", purpose, ex.getClass().getSimpleName(), ex.getMessage());
            throw unavailable(null);
        }
    }

    private static ExternalServiceException unavailable(String fallback) {
        return new ExternalServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                "Google Calendar is not responding right now. Try again later, or use the pre-filled event link.", fallback);
    }

    private static Instant expiry(Map<String, Object> token) {
        Object seconds = token.get("expires_in");
        long ttl = seconds instanceof Number n ? n.longValue() : 3600;
        return Instant.now().plusSeconds(ttl);
    }

    /** Pre-filled Google Calendar link: works without OAuth and is the fallback whenever the API is unavailable. */
    public static String templateUrl(MaintenanceSchedule schedule) {
        String start = schedule.getDueDate().format(DateTimeFormatter.BASIC_ISO_DATE);
        String end = schedule.getDueDate().plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        String title = "GuitarCare: " + schedule.getActivityType() + " — " + schedule.getGuitar().getDisplayName();
        String details = schedule.getNotes() == null ? "Scheduled guitar maintenance from GuitarCare." : schedule.getNotes();
        return "https://calendar.google.com/calendar/render?action=TEMPLATE&text=" + enc(title)
                + "&dates=" + start + "/" + end + "&details=" + enc(details);
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public static String newState() {
        return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    }

    public record CalendarEvent(String id, String htmlLink) {}

    static void requireCode(String code) {
        if (code == null || code.isBlank()) throw ApiException.badRequest("Missing authorization code.");
    }
}
