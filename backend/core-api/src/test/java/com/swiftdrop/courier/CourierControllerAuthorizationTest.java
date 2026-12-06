package com.swiftdrop.courier;

import com.swiftdrop.courier.dto.CourierFullProfileResponse;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.dispatch.service.ZoneLookup;
import com.swiftdrop.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.ForbiddenException;
import com.swiftdrop.courier.api.CourierController;
import com.swiftdrop.courier.service.CourierService;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class CourierControllerAuthorizationTest {

    @Mock
    private CourierService courierService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CourierProfileRepository courierProfileRepository;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private CourierController courierController;

    @Test
    @DisplayName("User without a courier profile gets 403 Forbidden")
    void userWithoutCourierProfileThrowsForbiddenException() {
        when(authentication.getName()).thenReturn("nocourier@swiftdrop.lk");

        User user = new User();
        user.setId(77L);
        user.setEmail("nocourier@swiftdrop.lk");

        when(userRepository.findByEmail("nocourier@swiftdrop.lk")).thenReturn(Optional.of(user));
        when(courierProfileRepository.findByUserId(77L)).thenReturn(Optional.empty());

        ForbiddenException exception = assertThrows(
                ForbiddenException.class,
                () -> courierController.getTodayDeliveries(authentication)
        );

        assertEquals("Not allowed: Courier profile not found for user", exception.getMessage());
    }

        @Test
    @DisplayName("Null authentication or null name throws 403 Forbidden")
    void missingAuthenticationThrowsForbidden() {
        assertThrows(ForbiddenException.class, () -> courierController.getTodayDeliveries(null));

        when(authentication.getName()).thenReturn(null);
        assertThrows(ForbiddenException.class, () -> courierController.getTodayDeliveries(authentication));
    }

    @Test
    @DisplayName("Unknown user email throws 403 Forbidden")
    void unknownUserEmailThrowsForbidden() {
        when(authentication.getName()).thenReturn("ghost@swiftdrop.lk");
        when(authentication.getPrincipal()).thenReturn("ghost@swiftdrop.lk");
        when(userRepository.findByEmail("ghost@swiftdrop.lk")).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> courierController.getTodayDeliveries(authentication));
    }

    @Test
    @DisplayName("AuthenticatedUser principal uses user ID directly without email lookup")
    void authenticatedUserPrincipalResolvesDirectly() {
        AuthenticatedUser principal = new AuthenticatedUser(55L, "rider@swiftdrop.lk", "COURIER");
        CourierProfile profile = CourierProfile.builder().id(101L).userId(55L).zoneId(5L).build();

        when(authentication.getName()).thenReturn("rider@swiftdrop.lk");
        when(authentication.getPrincipal()).thenReturn(principal);
        when(courierProfileRepository.findByUserId(55L)).thenReturn(Optional.of(profile));
        when(courierService.getTodayDeliveries(101L)).thenReturn(List.of());

        ResponseEntity<?> res = courierController.getTodayDeliveries(authentication);
        assertEquals(200, res.getStatusCode().value());
    }

    @Test
    @DisplayName("getMyProfile resolves district name when ZoneLookup is present and falls back when absent/null")
    void getMyProfile_coversZoneLookupBranches() {
        ZoneLookup zoneLookup = mock(ZoneLookup.class);
        CourierController controllerWithZones = new CourierController(
                courierService, userRepository, courierProfileRepository, zoneLookup);

        AuthenticatedUser principal = new AuthenticatedUser(55L, "rider@swiftdrop.lk", "COURIER");
        User user = User.builder().id(55L).email("rider@swiftdrop.lk").fullName("Kasun").role("COURIER").provider(null).build();
        CourierProfile profile = CourierProfile.builder()
                .id(101L).userId(55L).zoneId(5L).vehicleType(VehicleType.MOTORBIKE).active(true).build();

        when(authentication.getName()).thenReturn("rider@swiftdrop.lk");
        when(authentication.getPrincipal()).thenReturn(principal);
        when(courierProfileRepository.findByUserId(55L)).thenReturn(Optional.of(profile));
        when(userRepository.findById(55L)).thenReturn(Optional.of(user));
        when(courierProfileRepository.findById(101L)).thenReturn(Optional.of(profile));

        // Branch 1: zoneLookup finds district
        when(zoneLookup.districtOf(5L)).thenReturn(Optional.of("Colombo"));
        CourierFullProfileResponse res1 = controllerWithZones.getMyProfile(authentication).getBody();
        assertEquals("Colombo District", res1.getZoneName());
        assertEquals("LOCAL", res1.getProvider());

        // Branch 2: zoneLookup returns empty -> fallback
        when(zoneLookup.districtOf(5L)).thenReturn(Optional.empty());
        CourierFullProfileResponse res2 = controllerWithZones.getMyProfile(authentication).getBody();
        assertEquals("Zone #5", res2.getZoneName());

        // Branch 3: profile.zoneId == null & vehicleType == null
        profile.setZoneId(null);
        profile.setVehicleType(null);
        user.setProvider("GOOGLE");
        CourierFullProfileResponse res3 = controllerWithZones.getMyProfile(authentication).getBody();
        assertEquals("Zone #null", res3.getZoneName());
        assertNull(res3.getVehicleType());
        assertEquals("GOOGLE", res3.getProvider());

        // Branch 4: 3-arg constructor (zoneLookup == null)
        profile.setZoneId(5L);
        CourierFullProfileResponse res4 = courierController.getMyProfile(authentication).getBody();
        assertEquals("Zone #5", res4.getZoneName());
    }
}