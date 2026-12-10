package com.swiftdrop.dispatch.api;

import com.swiftdrop.dispatch.dto.CourierProfileCreateRequest;
import com.swiftdrop.dispatch.dto.CourierProfileResponse;
import com.swiftdrop.dispatch.dto.CourierProfileUpdateRequest;
import com.swiftdrop.dispatch.dto.AssignParcelRequest;
import com.swiftdrop.dispatch.dto.ParcelAssignmentResponse;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.dispatch.service.CourierProfileService;
import com.swiftdrop.dispatch.service.DispatchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchControllerTest {

    @Mock CourierProfileService courierProfileService;
    @InjectMocks CourierProfileController courierProfileController;
    @Mock DispatchService dispatchService;
    @InjectMocks DispatchController dispatchController;

    @Test
    void create_delegatesToServiceAndReturnsItsResponse() {
        CourierProfileCreateRequest request =
                new CourierProfileCreateRequest(10L, VehicleType.MOTORBIKE, 3L, true);
        CourierProfileResponse response =
                new CourierProfileResponse(1L, 10L, VehicleType.MOTORBIKE, 3L, true, null, null);
        when(courierProfileService.create(request)).thenReturn(response);

        assertSame(response, courierProfileController.create(request));

        verify(courierProfileService).create(request);
    }

    @Test
    void update_delegatesToServiceAndReturnsItsResponse() {
        CourierProfileUpdateRequest request =
                new CourierProfileUpdateRequest(VehicleType.VAN, 4L, false);
        CourierProfileResponse response =
                new CourierProfileResponse(1L, 10L, VehicleType.VAN, 4L, false, null, null);
        when(courierProfileService.update(1L, request)).thenReturn(response);

        assertSame(response, courierProfileController.update(1L, request));

        verify(courierProfileService).update(1L, request);
    }

    @Test
    void assign_resolvesAuthenticatedDispatcherId() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("dispatcher@example.com");
        when(dispatchService.resolveUserId("dispatcher@example.com")).thenReturn(42L);
        ParcelAssignmentResponse response =
                new ParcelAssignmentResponse(5L, "SD0000000005", null, 7L, 42L, null);
        when(dispatchService.assign(5L, 7L, 42L)).thenReturn(response);

        assertSame(response, dispatchController.assign(
                5L, new AssignParcelRequest(7L), authentication));

        verify(dispatchService).resolveUserId("dispatcher@example.com");
        verify(dispatchService).assign(5L, 7L, 42L);
    }
}
