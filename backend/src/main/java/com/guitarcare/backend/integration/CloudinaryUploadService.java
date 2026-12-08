package com.guitarcare.backend.integration;

import com.guitarcare.backend.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/**
 * External system 1: Cloudinary. Images are uploaded from the backend with a signed request (the API secret never
 * reaches the browser). If Cloudinary is not configured, slow, or down, the image is stored locally and the user is told.
 */
@Service
public class CloudinaryUploadService {
    private static final Logger log = LoggerFactory.getLogger(CloudinaryUploadService.class);
    static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final Map<String, String> ALLOWED_TYPES = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final String apiBase;
    private final RestClient restClient;
    private final Path localUploadDirectory;

    @Autowired
    public CloudinaryUploadService(@Value("${cloudinary.cloud-name:}") String cloudName,
                                   @Value("${cloudinary.api-key:}") String apiKey,
                                   @Value("${cloudinary.api-secret:}") String apiSecret,
                                   @Value("${cloudinary.api-base:https://api.cloudinary.com}") String apiBase,
                                   @Value("${guitarcare.upload-dir:uploads}") String uploadDirectory,
                                   @Value("${integrations.http.connect-timeout:5s}") Duration connectTimeout,
                                   @Value("${integrations.http.read-timeout:15s}") Duration readTimeout) {
        this(cloudName, apiKey, apiSecret, apiBase, uploadDirectory, OutboundHttp.client(connectTimeout, readTimeout));
    }

    CloudinaryUploadService(String cloudName, String apiKey, String apiSecret, String apiBase, String uploadDirectory, RestClient restClient) {
        this.cloudName = trim(cloudName);
        this.apiKey = trim(apiKey);
        this.apiSecret = trim(apiSecret);
        this.apiBase = trim(apiBase).replaceAll("/+$", "");
        this.restClient = restClient;
        this.localUploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    public boolean isConfigured() {
        return !cloudName.isBlank() && !apiKey.isBlank() && !apiSecret.isBlank();
    }

    public UploadResult upload(MultipartFile file, UUID userId) {
        byte[] bytes = readAndValidate(file);
        String extension = ALLOWED_TYPES.get(file.getContentType());
        if (!isConfigured()) {
            log.info("Cloudinary is not configured; storing image in local storage.");
            return saveLocally(bytes, extension, userId, "Photo saved to local storage (Cloudinary is not configured).");
        }
        long timestamp = Instant.now().getEpochSecond();
        String folder = "guitarcare/" + userId;
        String signature = sha1("folder=" + folder + "&timestamp=" + timestamp + apiSecret);
        ByteArrayResource image = new ByteArrayResource(bytes) {
            @Override public String getFilename() { return "guitarcare-" + timestamp + "." + extension; }
        };
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", image);
        form.add("api_key", apiKey);
        form.add("timestamp", String.valueOf(timestamp));
        form.add("folder", folder);
        form.add("signature", signature);
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = restClient.post()
                    .uri(apiBase + "/v1_1/{cloud}/image/upload", cloudName)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            Object secureUrl = result == null ? null : result.get("secure_url");
            if (secureUrl instanceof String url && url.startsWith("https://res.cloudinary.com/")) {
                return new UploadResult(url, "cloudinary", "Photo uploaded to Cloudinary.");
            }
            log.error("Cloudinary response did not contain a usable secure_url; using local fallback.");
        } catch (RestClientException ex) {
            log.error("Cloudinary upload failed ({}): {}. Using local fallback.", ex.getClass().getSimpleName(), ex.getMessage());
        }
        return saveLocally(bytes, extension, userId, "Cloudinary is unavailable right now, so the photo was saved to local storage.");
    }

    private UploadResult saveLocally(byte[] bytes, String extension, UUID userId, String message) {
        String filename = UUID.randomUUID() + "." + extension;
        try {
            Path userDirectory = localUploadDirectory.resolve(userId.toString()).normalize();
            Files.createDirectories(userDirectory);
            Files.write(userDirectory.resolve(filename), bytes);
            return new UploadResult("/api/uploads/images/" + filename, "local", message);
        } catch (IOException ex) {
            log.error("Could not store uploaded image in local storage.", ex);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The photo could not be stored right now. Please try again.");
        }
    }

    public Resource loadLocalImage(String filename, UUID userId) {
        if (filename == null || !filename.matches("[a-fA-F0-9-]{36}\\.(jpg|png|webp)")) {
            throw ApiException.notFound("Image not found.");
        }
        Path userDirectory = localUploadDirectory.resolve(userId.toString()).normalize();
        Path image = userDirectory.resolve(filename).normalize();
        if (!image.startsWith(userDirectory) || !Files.isRegularFile(image)) {
            throw ApiException.notFound("Image not found.");
        }
        return new FileSystemResource(image);
    }

    private static byte[] readAndValidate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Choose an image to upload.");
        if (file.getSize() > MAX_FILE_SIZE) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Images must be 5 MB or smaller.");
        String type = file.getContentType();
        if (type == null || !ALLOWED_TYPES.containsKey(type)) throw ApiException.badRequest("Use a JPG, PNG, or WEBP image.");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("The selected image could not be read.");
        }
        if (!matchesSignature(type, bytes)) throw ApiException.badRequest("The file content is not a valid " + ALLOWED_TYPES.get(type).toUpperCase() + " image.");
        return bytes;
    }

    /** Checks the file's magic bytes so a renamed non-image cannot be uploaded. */
    static boolean matchesSignature(String type, byte[] b) {
        return switch (type) {
            case "image/jpeg" -> b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
            case "image/png" -> b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
            case "image/webp" -> b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
            default -> false;
        };
    }

    private static String sha1(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-1 is unavailable.", ex);
        }
    }

    private static String trim(String value) { return value == null ? "" : value.trim(); }

    public record UploadResult(String secureUrl, String storage, String message) {}
}
