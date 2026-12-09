package com.swiftdrop.courier.service;

import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.courier.dto.CourierPublicProfileResponse;
import com.swiftdrop.courier.dto.CourierVehicleDetailsRequest;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** The courier's own photo and vehicle model/colour, as shown to customers while tracking. */
@Service
@RequiredArgsConstructor
public class CourierPublicProfileService {

    private final CourierProfileRepository courierProfileRepository;
    private final FileStorageService fileStorageService;

    @Transactional
    public CourierPublicProfileResponse uploadPhoto(Long userId, MultipartFile file) {
        CourierProfile profile = profileOf(userId);
        profile.setProfilePhotoUrl(fileStorageService.storeCourierPhoto(file));
        return toResponse(courierProfileRepository.save(profile));
    }

    @Transactional
    public CourierPublicProfileResponse removePhoto(Long userId) {
        CourierProfile profile = profileOf(userId);
        profile.setProfilePhotoUrl(null);
        return toResponse(courierProfileRepository.save(profile));
    }

    @Transactional
    public CourierPublicProfileResponse updateVehicle(Long userId, CourierVehicleDetailsRequest request) {
        CourierProfile profile = profileOf(userId);
        profile.setVehicleModel(clean(request.vehicleModel()));
        profile.setVehicleColor(clean(request.vehicleColor()));
        return toResponse(courierProfileRepository.save(profile));
    }

    private CourierProfile profileOf(Long userId) {
        return courierProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Courier profile not found"));
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static CourierPublicProfileResponse toResponse(CourierProfile p) {
        return new CourierPublicProfileResponse(p.getProfilePhotoUrl(), p.getVehicleModel(), p.getVehicleColor());
    }
}
