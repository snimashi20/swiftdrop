package com.swiftdrop.courier.service;

import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.courier.dto.CourierPublicProfileResponse;
import com.swiftdrop.courier.dto.CourierVehicleDetailsRequest;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourierPublicProfileServiceTest {

    @Mock
    private CourierProfileRepository repository;
    @Mock
    private FileStorageService fileStorageService;

    private CourierPublicProfileService service;
    private CourierProfile profile;

    @BeforeEach
    void setUp() {
        service = new CourierPublicProfileService(repository, fileStorageService);
        profile = CourierProfile.builder().id(3L).userId(30L).vehicleType(VehicleType.MOTORBIKE).zoneId(1L).build();
    }

    @Test
    void uploadStoresThePhotoAndKeepsItsPublicUrl() {
        MockMultipartFile file = new MockMultipartFile("file", "me.jpg", "image/jpeg", new byte[]{1, 2, 3});
        when(repository.findByUserId(30L)).thenReturn(Optional.of(profile));
        when(fileStorageService.storeCourierPhoto(file)).thenReturn("/api/v1/tracking/courier-photos/a.jpg");
        when(repository.save(any(CourierProfile.class))).thenAnswer(i -> i.getArgument(0));

        CourierPublicProfileResponse response = service.uploadPhoto(30L, file);

        assertEquals("/api/v1/tracking/courier-photos/a.jpg", response.profilePhotoUrl());
    }

    @Test
    void removeClearsThePhoto() {
        profile.setProfilePhotoUrl("/api/v1/tracking/courier-photos/a.jpg");
        when(repository.findByUserId(30L)).thenReturn(Optional.of(profile));
        when(repository.save(any(CourierProfile.class))).thenAnswer(i -> i.getArgument(0));

        assertNull(service.removePhoto(30L).profilePhotoUrl());
    }

    @Test
    void vehicleDetailsAreTrimmedAndBlankBecomesNull() {
        when(repository.findByUserId(30L)).thenReturn(Optional.of(profile));
        when(repository.save(any(CourierProfile.class))).thenAnswer(i -> i.getArgument(0));

        CourierPublicProfileResponse response =
                service.updateVehicle(30L, new CourierVehicleDetailsRequest("  Honda CB125 ", "   "));

        assertEquals("Honda CB125", response.vehicleModel());
        assertNull(response.vehicleColor());
    }

    @Test
    void userWithoutACourierProfileIsNotFound() {
        when(repository.findByUserId(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.removePhoto(99L));
    }
}
