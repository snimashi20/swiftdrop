package com.swiftdrop.courier.api;

import com.swiftdrop.courier.dto.CourierRegistrationResponse;
import com.swiftdrop.courier.dto.RegisterCourierRequest;
import com.swiftdrop.courier.service.CourierOnboardingService;
import com.swiftdrop.courier.service.FileStorageService;
import com.swiftdrop.dispatch.service.ZoneLookup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourierOnboardingControllerTest {

    @Mock
    private CourierOnboardingService onboardingService;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private CourierOnboardingController controller;

    @Test
    void listZones_returns200WithZones() {
        List<ZoneLookup.ZoneOption> zones = List.of(new ZoneLookup.ZoneOption(1L, "Colombo Zone", "Colombo"));
        when(onboardingService.listAvailableZones()).thenReturn(zones);

        ResponseEntity<List<ZoneLookup.ZoneOption>> res = controller.listZones();

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(1, res.getBody().size());
    }

    @Test
    void register_returns201Created() {
        RegisterCourierRequest req = new RegisterCourierRequest();
        MockMultipartFile front = new MockMultipartFile("nicFront", "f.jpg", "image/jpeg", "img".getBytes());
        MockMultipartFile back = new MockMultipartFile("nicBack", "b.png", "image/png", "img".getBytes());
        CourierRegistrationResponse created = CourierRegistrationResponse.builder()
                .userId(10L)
                .status("PENDING_APPROVAL")
                .build();

        when(onboardingService.register(req, front, back)).thenReturn(created);

        ResponseEntity<CourierRegistrationResponse> res = controller.register(req, front, back);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals(10L, res.getBody().userId());
    }

    @Test
    void getDocument_returnsPngAndJpegMediaTypes() {
        Resource pngRes = new ByteArrayResource("png".getBytes());
        Resource jpgRes = new ByteArrayResource("jpg".getBytes());
        when(fileStorageService.loadDocument("nic", "front.png")).thenReturn(pngRes);
        when(fileStorageService.loadDocument("nic", "back.jpg")).thenReturn(jpgRes);

        ResponseEntity<Resource> pngResponse = controller.getDocument("nic", "front.png");
        assertEquals(HttpStatus.OK, pngResponse.getStatusCode());
        assertEquals(MediaType.IMAGE_PNG, pngResponse.getHeaders().getContentType());

        ResponseEntity<Resource> jpgResponse = controller.getDocument("nic", "back.jpg");
        assertEquals(HttpStatus.OK, jpgResponse.getStatusCode());
        assertEquals(MediaType.IMAGE_JPEG, jpgResponse.getHeaders().getContentType());
    }

    @Test
    void getDeliveryProof_returnsPngAndJpegMediaTypes() {
        Resource pngRes = new ByteArrayResource("png".getBytes());
        Resource jpgRes = new ByteArrayResource("jpg".getBytes());
        when(fileStorageService.loadProof("proof.png")).thenReturn(pngRes);
        when(fileStorageService.loadProof("proof.jpg")).thenReturn(jpgRes);

        ResponseEntity<Resource> pngResponse = controller.getDeliveryProof("proof.png");
        assertEquals(HttpStatus.OK, pngResponse.getStatusCode());
        assertEquals(MediaType.IMAGE_PNG, pngResponse.getHeaders().getContentType());

        ResponseEntity<Resource> jpgResponse = controller.getDeliveryProof("proof.jpg");
        assertEquals(HttpStatus.OK, jpgResponse.getStatusCode());
        assertEquals(MediaType.IMAGE_JPEG, jpgResponse.getHeaders().getContentType());
    }
}