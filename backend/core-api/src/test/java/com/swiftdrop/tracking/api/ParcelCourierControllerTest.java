package com.swiftdrop.tracking.api;

import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.security.AuthenticatedUser;
import com.swiftdrop.tracking.dto.OwnerCourierResponse;
import com.swiftdrop.tracking.service.CourierInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ParcelCourierControllerTest {

    private final AuthenticatedUser customer = new AuthenticatedUser(7L, "customer@example.com", "CUSTOMER");

    private CourierInfoService service;
    private ParcelCourierController controller;

    @BeforeEach
    void setUp() {
        service = mock(CourierInfoService.class);
        controller = new ParcelCourierController(service);
    }

    @Test
    void returnsTheCourierWithPhoneForTheOwner() {
        OwnerCourierResponse body = new OwnerCourierResponse("Kasun P.", null, VehicleType.MOTORBIKE,
                "Honda CB125", "Red", "BCD-4821", "0711000003", true);
        when(service.forOwner(7L, "SD7K2M9QX4LP")).thenReturn(Optional.of(body));

        ResponseEntity<OwnerCourierResponse> result = controller.get("SD7K2M9QX4LP", customer);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("0711000003", result.getBody().phone());
        assertEquals("no-store", result.getHeaders().getCacheControl());
    }

    @Test
    void returnsNoContentWhenThereIsNothingToShow() {
        when(service.forOwner(7L, "SD7K2M9QX4LP")).thenReturn(Optional.empty());

        ResponseEntity<OwnerCourierResponse> result = controller.get("SD7K2M9QX4LP", customer);

        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        assertNull(result.getBody());
    }

    @Test
    void anotherCustomersParcelPropagatesNotFound() {
        when(service.forOwner(7L, "SD7K2M9QX4LP")).thenThrow(new NotFoundException("Tracking number not found"));

        assertThrows(NotFoundException.class, () -> controller.get("SD7K2M9QX4LP", customer));
    }

    @Test
    void endpointIsRestrictedToCustomers() throws NoSuchMethodException {
        PreAuthorize rule = ParcelCourierController.class
                .getMethod("get", String.class, AuthenticatedUser.class)
                .getAnnotation(PreAuthorize.class);
        assertEquals("hasRole('CUSTOMER')", rule.value());
    }
}
