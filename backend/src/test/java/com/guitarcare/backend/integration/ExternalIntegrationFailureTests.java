package com.guitarcare.backend.integration;

import com.guitarcare.backend.auth.AppUser;
import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.ExternalServiceException;
import com.guitarcare.backend.core.Guitar;
import com.guitarcare.backend.core.MaintenanceSchedule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** External system failure handling: Cloudinary and Google Calendar outages must never crash the app. */
class ExternalIntegrationFailureTests {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    private static final String CALENDAR_EVENTS = "https://calendar.test/v3/calendars/primary/events";

    @TempDir Path tempDir;

    private MockMultipartFile png() {
        return new MockMultipartFile("file", "guitar.png", "image/png", PNG);
    }

    private record Mocked<T>(T service, MockRestServiceServer server) {}

    private Mocked<CloudinaryUploadService> cloudinary() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Mocked<>(new CloudinaryUploadService("demo", "key", "secret", "https://api.cloudinary.test",
                tempDir.toString(), builder.build()), server);
    }

    private Mocked<GoogleCalendarService> calendar(GoogleCalendarConnectionRepository connections) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Mocked<>(new GoogleCalendarService(connections, mock(AppUserRepository.class), builder.build(),
                "client", "secret", "http://localhost/cb", "https://auth.test", "https://token.test", "https://calendar.test/v3"), server);
    }

    private static MaintenanceSchedule schedule(AppUser user) {
        Guitar guitar = new Guitar(user, "Fender", "Stratocaster", "Electric", null, null);
        return new MaintenanceSchedule(user, guitar, "Setup", LocalDate.now().plusDays(3), "Intonation check");
    }

    @Test
    void cloudinaryServerErrorFallsBackToLocalStorageWithMessage() {
        var m = cloudinary();
        m.server().expect(requestTo("https://api.cloudinary.test/v1_1/demo/image/upload")).andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());
        UUID userId = UUID.randomUUID();

        CloudinaryUploadService.UploadResult result = m.service().upload(png(), userId);

        assertThat(result.storage()).isEqualTo("local");
        assertThat(result.message()).contains("Cloudinary is unavailable");
        String filename = result.secureUrl().substring(result.secureUrl().lastIndexOf('/') + 1);
        assertThat(Files.isRegularFile(tempDir.resolve(userId.toString()).resolve(filename))).isTrue();
        m.server().verify();
    }

    @Test
    void cloudinaryTimeoutFallsBackToLocalStorage() {
        var m = cloudinary();
        m.server().expect(requestTo("https://api.cloudinary.test/v1_1/demo/image/upload"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        assertThat(m.service().upload(png(), UUID.randomUUID()).storage()).isEqualTo("local");
    }

    @Test
    void cloudinarySuccessReturnsCdnUrl() {
        var m = cloudinary();
        m.server().expect(requestTo("https://api.cloudinary.test/v1_1/demo/image/upload"))
                .andRespond(withSuccess("{\"secure_url\":\"https://res.cloudinary.com/demo/image/upload/v1/guitar.png\"}", MediaType.APPLICATION_JSON));
        CloudinaryUploadService.UploadResult result = m.service().upload(png(), UUID.randomUUID());
        assertThat(result.storage()).isEqualTo("cloudinary");
        assertThat(result.secureUrl()).startsWith("https://res.cloudinary.com/");
    }

    @Test
    void uploadRejectsFilesWhoseBytesAreNotAnImage() {
        var m = cloudinary();
        MockMultipartFile fake = new MockMultipartFile("file", "x.png", "image/png", "<script>alert(1)</script>".getBytes());
        assertThatThrownBy(() -> m.service().upload(fake, UUID.randomUUID()))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        MockMultipartFile svg = new MockMultipartFile("file", "x.svg", "image/svg+xml", "<svg/>".getBytes());
        assertThatThrownBy(() -> m.service().upload(svg, UUID.randomUUID())).isInstanceOf(ApiException.class);
    }

    @Test
    void googleCalendarOutageReturns503WithFallbackLink() {
        GoogleCalendarConnectionRepository connections = mock(GoogleCalendarConnectionRepository.class);
        AppUser user = new AppUser("Test", "t@example.com", "hash");
        UUID userId = UUID.randomUUID();
        GoogleCalendarConnection connection = new GoogleCalendarConnection(user, "refresh-token");
        connection.updateAccessToken("access-token", Instant.now().plusSeconds(3600));
        when(connections.findById(userId)).thenReturn(Optional.of(connection));
        var m = calendar(connections);
        m.server().expect(requestTo(CALENDAR_EVENTS)).andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> m.service().createEvent(userId, schedule(user)))
                .isInstanceOfSatisfying(ExternalServiceException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(ex.getFallbackUrl()).startsWith("https://calendar.google.com/calendar/render?action=TEMPLATE");
                });
        m.server().verify();
    }

    @Test
    void googleTokenRefreshTimeoutReturns503WithFallback() {
        GoogleCalendarConnectionRepository connections = mock(GoogleCalendarConnectionRepository.class);
        AppUser user = new AppUser("Test", "t@example.com", "hash");
        UUID userId = UUID.randomUUID();
        when(connections.findById(userId)).thenReturn(Optional.of(new GoogleCalendarConnection(user, "refresh-token")));
        var m = calendar(connections);
        m.server().expect(requestTo("https://token.test")).andRespond(withException(new SocketTimeoutException("connect timed out")));

        assertThatThrownBy(() -> m.service().createEvent(userId, schedule(user)))
                .isInstanceOfSatisfying(ExternalServiceException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(ex.getFallbackUrl()).isNotBlank();
                });
    }

    @Test
    void revokedGoogleAccessDisconnectsAndAsksToReconnect() {
        GoogleCalendarConnectionRepository connections = mock(GoogleCalendarConnectionRepository.class);
        AppUser user = new AppUser("Test", "t@example.com", "hash");
        UUID userId = UUID.randomUUID();
        GoogleCalendarConnection connection = new GoogleCalendarConnection(user, "refresh-token");
        connection.updateAccessToken("access-token", Instant.now().plusSeconds(3600));
        when(connections.findById(userId)).thenReturn(Optional.of(connection));
        var m = calendar(connections);
        m.server().expect(requestTo(CALENDAR_EVENTS)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> m.service().createEvent(userId, schedule(user)))
                .isInstanceOfSatisfying(ExternalServiceException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(connections).delete(connection);
    }

    @Test
    void googleCalendarSuccessReturnsEvent() {
        GoogleCalendarConnectionRepository connections = mock(GoogleCalendarConnectionRepository.class);
        AppUser user = new AppUser("Test", "t@example.com", "hash");
        UUID userId = UUID.randomUUID();
        GoogleCalendarConnection connection = new GoogleCalendarConnection(user, "refresh-token");
        connection.updateAccessToken("access-token", Instant.now().plusSeconds(3600));
        when(connections.findById(userId)).thenReturn(Optional.of(connection));
        var m = calendar(connections);
        m.server().expect(requestTo(CALENDAR_EVENTS))
                .andRespond(withSuccess("{\"id\":\"evt123\",\"htmlLink\":\"https://calendar.google.com/event?eid=evt123\"}", MediaType.APPLICATION_JSON));

        GoogleCalendarService.CalendarEvent event = m.service().createEvent(userId, schedule(user));
        assertThat(event.id()).isEqualTo("evt123");
    }
}
