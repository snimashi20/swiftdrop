package com.swiftdrop.dispatch.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.BadRequestException;
import com.swiftdrop.common.exception.ConflictException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.dispatch.dto.CourierProfileCreateRequest;
import com.swiftdrop.dispatch.dto.CourierProfileMapper;
import com.swiftdrop.dispatch.dto.CourierProfileResponse;
import com.swiftdrop.dispatch.dto.CourierProfileUpdateRequest;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourierProfileServiceTest {

    @Mock CourierProfileRepository repository;
    @Mock CourierProfileMapper mapper;
    @Mock UserRepository userRepository;
    @Mock ZoneLookup zoneLookup;
    @InjectMocks CourierProfileService service;

    private static CourierProfileResponse response() {
        return new CourierProfileResponse(1L, 10L, VehicleType.MOTORBIKE, 3L, true, Instant.now(), Instant.now());
    }

    private static CourierProfile profile() {
        return CourierProfile.builder()
                .id(1L).userId(10L).vehicleType(VehicleType.MOTORBIKE).zoneId(3L).active(true).build();
    }

    /** A service whose role check says "this user is a courier". */
    private CourierProfileService serviceWhereUserIsCourier() {
        CourierProfileService spy = spy(service);
        doReturn(true).when(spy).isCourier(any(User.class));
        return spy;
    }

    // ---------- create ----------

    @Test
    void create_savesActiveProfile_whenUserIsCourierAndZoneExists() {
        CourierProfile saved = profile();
        when(userRepository.findById(10L)).thenReturn(Optional.of(mock(User.class)));
        when(zoneLookup.exists(3L)).thenReturn(true);
        when(repository.existsByUserId(10L)).thenReturn(false);
        when(repository.save(any(CourierProfile.class))).thenReturn(saved);
        when(mapper.toResponse(saved)).thenReturn(response());

        CourierProfileResponse result = serviceWhereUserIsCourier().create(
                new CourierProfileCreateRequest(10L, VehicleType.MOTORBIKE, 3L, null));

        ArgumentCaptor<CourierProfile> captor = ArgumentCaptor.forClass(CourierProfile.class);
        verify(repository).save(captor.capture());
        assertTrue(captor.getValue().isActive(), "new profile defaults to active");
        assertEquals(10L, captor.getValue().getUserId());
        assertNotNull(result);
    }

    @Test
    void create_usesExplicitActiveValue_whenRequestProvidesOne() {
        User user = new User();
        user.setRole("COURIER");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(zoneLookup.exists(3L)).thenReturn(true);
        when(repository.existsByUserId(10L)).thenReturn(false);
        when(repository.save(any(CourierProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toResponse(any(CourierProfile.class))).thenReturn(response());

        service.create(new CourierProfileCreateRequest(10L, VehicleType.CAR, 3L, true));

        ArgumentCaptor<CourierProfile> captor = ArgumentCaptor.forClass(CourierProfile.class);
        verify(repository).save(captor.capture());
        assertTrue(captor.getValue().isActive());
    }

    @Test
    void create_keepsProfileInactive_whenRequestExplicitlyDisablesIt() {
        User user = new User();
        user.setRole("COURIER");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(zoneLookup.exists(3L)).thenReturn(true);
        when(repository.existsByUserId(10L)).thenReturn(false);
        when(repository.save(any(CourierProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toResponse(any(CourierProfile.class))).thenReturn(response());

        service.create(new CourierProfileCreateRequest(10L, VehicleType.CAR, 3L, false));

        ArgumentCaptor<CourierProfile> captor = ArgumentCaptor.forClass(CourierProfile.class);
        verify(repository).save(captor.capture());
        assertFalse(captor.getValue().isActive());
    }

    @Test
    void create_throwsNotFound_whenUserMissing() {
        when(userRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.create(
                new CourierProfileCreateRequest(10L, VehicleType.CAR, 3L, true)));
        verify(repository, never()).save(any());
    }

    @Test
    void create_throwsBadRequest_whenUserIsNotCourier() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(mock(User.class)));

        assertThrows(BadRequestException.class, () -> service.create(
                new CourierProfileCreateRequest(10L, VehicleType.CAR, 3L, true)));
        verify(repository, never()).save(any());
    }

    @Test
    void create_throwsNotFound_whenZoneMissing() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(mock(User.class)));
        when(zoneLookup.exists(3L)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> serviceWhereUserIsCourier().create(
                new CourierProfileCreateRequest(10L, VehicleType.CAR, 3L, true)));
        verify(repository, never()).save(any());
    }

    @Test
    void create_throwsConflict_whenProfileAlreadyExists() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(mock(User.class)));
        when(zoneLookup.exists(3L)).thenReturn(true);
        when(repository.existsByUserId(10L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> serviceWhereUserIsCourier().create(
                new CourierProfileCreateRequest(10L, VehicleType.CAR, 3L, true)));
        verify(repository, never()).save(any());
    }

    // ---------- get / update ----------

    @Test
    void get_throwsNotFound_whenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.get(99L));
    }

    @Test
    void get_returnsMappedProfile_whenPresent() {
        CourierProfile existing = profile();
        CourierProfileResponse expected = response();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(mapper.toResponse(existing)).thenReturn(expected);

        assertEquals(expected, service.get(1L));
    }

    @Test
    void update_changesOnlyProvidedFields() {
        CourierProfile existing = profile();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);
        when(mapper.toResponse(existing)).thenReturn(response());

        service.update(1L, new CourierProfileUpdateRequest(null, null, false));

        assertFalse(existing.isActive());
        assertEquals(3L, existing.getZoneId(), "zone must stay unchanged");
        assertEquals(VehicleType.MOTORBIKE, existing.getVehicleType(), "vehicle must stay unchanged");
        verifyNoInteractions(zoneLookup);
    }

    @Test
    void update_changesZoneAndVehicle() {
        CourierProfile existing = profile();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(zoneLookup.exists(5L)).thenReturn(true);
        when(repository.save(existing)).thenReturn(existing);
        when(mapper.toResponse(existing)).thenReturn(response());

        service.update(1L, new CourierProfileUpdateRequest(VehicleType.VAN, 5L, null));

        assertEquals(VehicleType.VAN, existing.getVehicleType());
        assertEquals(5L, existing.getZoneId());
        assertTrue(existing.isActive(), "active must stay unchanged");
    }

    @Test
    void update_throwsNotFound_whenNewZoneMissing() {
        CourierProfile existing = profile();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(zoneLookup.exists(9L)).thenReturn(false);

        assertThrows(NotFoundException.class,
                () -> service.update(1L, new CourierProfileUpdateRequest(null, 9L, null)));
        assertEquals(3L, existing.getZoneId(), "zone must not change");
        verify(repository, never()).save(any());
    }

    @Test
    void update_throwsNotFound_whenProfileMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.update(99L, new CourierProfileUpdateRequest(null, null, true)));
    }

    // ---------- list ----------

    @Test
    void list_filtersByZoneAndActive() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findByZoneIdAndActive(3L, true, pageable)).thenReturn(Page.empty());

        service.list(3L, true, pageable);

        verify(repository).findByZoneIdAndActive(3L, true, pageable);
    }

    @Test
    void list_filtersByZoneOnly() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findByZoneId(3L, pageable)).thenReturn(Page.empty());

        service.list(3L, null, pageable);

        verify(repository).findByZoneId(3L, pageable);
    }

    @Test
    void list_filtersByActiveOnly() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findByActive(false, pageable)).thenReturn(Page.empty());

        service.list(null, false, pageable);

        verify(repository).findByActive(false, pageable);
    }

    @Test
    void list_withoutFilters_returnsAll() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(pageable)).thenReturn(Page.empty());

        service.list(null, null, pageable);

        verify(repository).findAll(pageable);
    }
}