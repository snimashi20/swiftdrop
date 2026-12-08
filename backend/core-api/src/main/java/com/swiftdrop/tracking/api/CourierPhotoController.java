package com.swiftdrop.tracking.api;

import com.swiftdrop.courier.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/tracking/courier-photos")
@RequiredArgsConstructor
public class CourierPhotoController {

    private final FileStorageService fileStorageService;

    /**
     * Public (no login, see SecurityConfig): the tracking page shows the courier's profile photo.
     * Only files in the courier-photos folder can be read; the name is a random UUID.
     */
    @GetMapping("/{filename}")
    public ResponseEntity<Resource> photo(@PathVariable String filename) {
        Resource resource = fileStorageService.loadDocument(FileStorageService.COURIER_PHOTO_CATEGORY, filename);
        MediaType type = filename.toLowerCase(Locale.ROOT).endsWith(".png")
                ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                .body(resource);
    }
}
