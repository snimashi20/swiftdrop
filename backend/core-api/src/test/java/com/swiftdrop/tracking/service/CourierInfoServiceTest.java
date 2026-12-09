package com.swiftdrop.tracking.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import com.swiftdrop.parcel.domain.Parcel;
import com.swiftdrop.parcel.domain.ParcelStatus;
import com.swiftdrop.parcel.repository.ParcelRepository;
import com.swiftdrop.tracking.dto.CourierPublicInfo;
import com.swiftdrop.tracking.dto.OwnerCourierResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourierInfoServiceTest {

    private static final String TRACKING = "SD7K2M9QX4LP";
    private static final long OWNER = 7L;

    @Mock
    private CourierProfileRepository courierProfileRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ParcelRepository parcelRepository;

    private CourierInfoService service;

    @BeforeEach
    void setUp() {
        service = new CourierInfoService(courierProfileRepository, userRepository, parcelRepository);
        CourierProfile profile = CourierProfile.builder()
                .id(3L).userId(30L).vehicleType(VehicleType.MOTORBIKE).zoneId(1L)
                .vehiclePlateNumber("BCD-4821").vehicleModel("Honda CB125").vehicleColor("Red")
                .profilePhotoUrl("/api/v1/tracking/courier-photos/a.jpg")
                .build();
        User user = User.builder().id(30L).email("kasun@example.com").fullName("Kasun Perera")
                .phoneNumber("0711000003").build();
        lenient().when(courierProfileRepository.findById(3L)).thenReturn(Optional.of(profile));
        lenient().when(userRepository.findById(30L)).thenReturn(Optional.of(user));
    }

    private Parcel parcel(ParcelStatus status, Long courierId) {
        Parcel parcel = new Parcel();
        parcel.setId(1L);
        parcel.setTrackingNumber(TRACKING);
        parcel.setCustomerId(OWNER);
        parcel.setStatus(status);
        parcel.setAssignedCourierId(courierId);
        return parcel;
    }

    // ---- public view ----

    @Test
    void noCourierAssignedGivesNothing() {
        assertTrue(service.publicInfoFor(parcel(ParcelStatus.CREATED, null)).isEmpty());
    }

    @Test
    void courierAssignedWhileStillCreatedShowsTheFullCard() {
        CourierPublicInfo info = service.publicInfoFor(parcel(ParcelStatus.CREATED, 3L)).orElseThrow();

        assertEquals("Kasun P.", info.displayName());
        assertEquals("Honda CB125", info.vehicleModel());
        assertEquals("Red", info.vehicleColor());
        assertEquals(VehicleType.MOTORBIKE, info.vehicleType());
        assertEquals("/api/v1/tracking/courier-photos/a.jpg", info.photoUrl());
        assertEquals("BCD-48\u2022\u2022", info.plateMasked());
        assertTrue(info.active());
    }

    @ParameterizedTest
    @EnumSource(value = ParcelStatus.class, names = {"PICKED_UP", "IN_TRANSIT", "OUT_FOR_DELIVERY"})
    void activeStatusesShowTheFullCard(ParcelStatus status) {
        CourierPublicInfo info = service.publicInfoFor(parcel(status, 3L)).orElseThrow();
        assertTrue(info.active());
        assertEquals("Honda CB125", info.vehicleModel());
    }

    @ParameterizedTest
    @EnumSource(value = ParcelStatus.class, names = {"DELIVERED", "FAILED"})
    void finishedStatusesShowOnlyTheName(ParcelStatus status) {
        CourierPublicInfo info = service.publicInfoFor(parcel(status, 3L)).orElseThrow();

        assertEquals("Kasun P.", info.displayName());
        assertFalse(info.active());
        assertNull(info.photoUrl());
        assertNull(info.vehicleModel());
        assertNull(info.plateMasked());
    }

    @Test
    void cancelledParcelShowsNoCourier() {
        assertTrue(service.publicInfoFor(parcel(ParcelStatus.CANCELLED, 3L)).isEmpty());
    }

    @Test
    void missingPhotoAndModelStayNull() {
        CourierProfile bare = CourierProfile.builder().id(4L).userId(30L).vehicleType(VehicleType.BICYCLE)
                .zoneId(1L).vehicleModel("  ").build();
        when(courierProfileRepository.findById(4L)).thenReturn(Optional.of(bare));

        CourierPublicInfo info = service.publicInfoFor(parcel(ParcelStatus.IN_TRANSIT, 4L)).orElseThrow();

        assertNull(info.photoUrl());
        assertNull(info.vehicleModel());
        assertNull(info.plateMasked());
    }

    // ---- name and plate helpers ----

    @Test
    void displayNameIsFirstNameAndLastInitial() {
        assertEquals("Kasun P.", CourierInfoService.displayName(User.builder().fullName("Kasun Perera").build()));
        assertEquals("Kasun S.", CourierInfoService.displayName(User.builder().fullName(" kasun  de  silva ").build()));
        assertEquals("Kasun", CourierInfoService.displayName(User.builder().fullName("Kasun").build()));
        assertEquals("Your courier", CourierInfoService.displayName(User.builder().fullName(" ").build()));
        assertEquals("Your courier", CourierInfoService.displayName(null));
    }

    @Test
    void plateHidesTheLastTwoCharacters() {
        assertEquals("BCD-48\u2022\u2022", CourierInfoService.maskPlate("BCD-4821"));
        assertEquals("WP CAB-12\u2022\u2022", CourierInfoService.maskPlate("WP CAB-1234"));
        assertEquals("\u2022\u2022", CourierInfoService.maskPlate("A1"));
        assertNull(CourierInfoService.maskPlate("  "));
        assertNull(CourierInfoService.maskPlate(null));
    }

    // ---- owner view ----

    @Test
    void ownerGetsPhoneAndFullPlateWhileActive() {
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(ParcelStatus.PICKED_UP, 3L)));

        OwnerCourierResponse response = service.forOwner(OWNER, "sd7k2m9qx4lp").orElseThrow();

        assertEquals("0711000003", response.phone());
        assertTrue(response.canCall());
        assertEquals("BCD-4821", response.plateNumber());
        assertEquals("Kasun P.", response.displayName());
    }

    @Test
    void ownerCanCallWhileACourierIsOnTheWayToPickUp() {
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(ParcelStatus.CREATED, 3L)));

        assertTrue(service.forOwner(OWNER, TRACKING).orElseThrow().canCall());
    }

    @ParameterizedTest
    @EnumSource(value = ParcelStatus.class, names = {"DELIVERED", "FAILED"})
    void ownerGetsNoPhoneOnceTheDeliveryIsOver(ParcelStatus status) {
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(status, 3L)));

        OwnerCourierResponse response = service.forOwner(OWNER, TRACKING).orElseThrow();

        assertNull(response.phone());
        assertFalse(response.canCall());
        assertNull(response.plateNumber());
        assertEquals("Kasun P.", response.displayName());
    }

    @Test
    void ownerWithoutACourierGetsNothing() {
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(ParcelStatus.CREATED, null)));

        assertTrue(service.forOwner(OWNER, TRACKING).isEmpty());
    }

    @Test
    void cancelledParcelGivesTheOwnerNothing() {
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(ParcelStatus.CANCELLED, 3L)));

        assertTrue(service.forOwner(OWNER, TRACKING).isEmpty());
    }

    @Test
    void courierWithoutAPhoneNumberCannotBeCalled() {
        User noPhone = User.builder().id(30L).fullName("Kasun Perera").build();
        when(userRepository.findById(30L)).thenReturn(Optional.of(noPhone));
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(ParcelStatus.IN_TRANSIT, 3L)));

        OwnerCourierResponse response = service.forOwner(OWNER, TRACKING).orElseThrow();

        assertNull(response.phone());
        assertFalse(response.canCall());
    }

    @Test
    void anotherCustomersParcelIsNotFound() {
        when(parcelRepository.findByTrackingNumber(TRACKING)).thenReturn(Optional.of(parcel(ParcelStatus.IN_TRANSIT, 3L)));

        assertThrows(NotFoundException.class, () -> service.forOwner(99L, TRACKING));
        assertThrows(NotFoundException.class, () -> service.forOwner(null, TRACKING));
    }

    @Test
    void unknownAndMalformedNumbersAreNotFound() {
        when(parcelRepository.findByTrackingNumber("SD0000000000")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.forOwner(OWNER, "SD0000000000"));
        assertThrows(NotFoundException.class, () -> service.forOwner(OWNER, "ABC"));
        assertThrows(NotFoundException.class, () -> service.forOwner(OWNER, null));
    }

    @Test
    void malformedNumberNeverReachesTheDatabase() {
        assertThrows(NotFoundException.class, () -> service.forOwner(OWNER, "ABC"));
        verifyNoInteractions(parcelRepository);
    }
}
