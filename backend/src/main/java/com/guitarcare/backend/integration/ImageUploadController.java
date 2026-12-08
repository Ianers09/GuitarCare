package com.guitarcare.backend.integration;

import com.guitarcare.backend.common.CurrentUser;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
@RequestMapping("/api/uploads")
@PreAuthorize("hasRole('USER')")
public class ImageUploadController {
    private final CloudinaryUploadService uploads;
    private final CurrentUser currentUser;

    public ImageUploadController(CloudinaryUploadService uploads, CurrentUser currentUser) {
        this.uploads = uploads;
        this.currentUser = currentUser;
    }

    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CloudinaryUploadService.UploadResult uploadImage(@RequestPart("file") MultipartFile file) {
        return uploads.upload(file, currentUser.id());
    }

    /** Locally stored images are only served to the user who uploaded them. */
    @GetMapping("/images/{filename}")
    public ResponseEntity<Resource> getLocalImage(@PathVariable String filename) {
        Resource resource = uploads.loadLocalImage(filename, currentUser.id());
        MediaType type = MediaTypeFactory.getMediaType(resource).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
