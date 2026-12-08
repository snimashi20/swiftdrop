package com.swiftdrop.courier.api;

import com.swiftdrop.courier.dto.CourierPublicProfileResponse;
import com.swiftdrop.courier.dto.CourierVehicleDetailsRequest;
import com.swiftdrop.courier.service.CourierPublicProfileService;
import com.swiftdrop.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** A courier edits what customers see about them on the tracking page. */
@RestController
@RequestMapping("/api/v1/courier/profile")
@PreAuthorize("hasRole('COURIER')")
@RequiredArgsConstructor
public class CourierPublicProfileController {

    private final CourierPublicProfileService service;

    @PostMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CourierPublicProfileResponse uploadPhoto(@RequestPart("file") MultipartFile file,
                                                    @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.uploadPhoto(currentUser.id(), file);
    }

    @DeleteMapping("/photo")
    public CourierPublicProfileResponse removePhoto(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.removePhoto(currentUser.id());
    }

    @PutMapping("/vehicle")
    public CourierPublicProfileResponse updateVehicle(@Valid @RequestBody CourierVehicleDetailsRequest request,
                                                      @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.updateVehicle(currentUser.id(), request);
    }
}
