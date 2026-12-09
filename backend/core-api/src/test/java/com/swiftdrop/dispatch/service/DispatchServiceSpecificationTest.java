package com.swiftdrop.dispatch.service;

import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.domain.VehicleType;
import com.swiftdrop.dispatch.dto.AssignedParcelResponse;
import com.swiftdrop.dispatch.dto.UnassignedParcelResponse;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import com.swiftdrop.dispatch.repository.DispatchParcelRepository;
import com.swiftdrop.parcel.domain.Address;
import com.swiftdrop.parcel.domain.Parcel;
import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.parcel.domain.ParcelStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

@ExtendWith(MockitoExtension.class)
class DispatchServiceSpecificationTest {

    @Mock DispatchParcelRepository parcelRepository;
    @Mock CourierProfileRepository courierRepository;
    @Mock UserRepository userRepository;
    @Mock ZoneLookup zoneLookup;
    @InjectMocks DispatchService service;

    @Test
    void listUnassigned_buildsPredicatesForOptionalFilters() {
        Pageable pageable = PageRequest.of(0, 20);
        when(parcelRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty());

        service.listUnassigned(null, null, null, null, pageable);
        evaluate(captureSpecification(pageable));

        service.listUnassigned(null, null, LocalDate.of(2026, 12, 1), null, pageable);
        evaluate(captureSpecification(pageable));

        service.listUnassigned(null, "   ", null, null, pageable);
        evaluate(captureSpecification(pageable));

        service.listUnassigned(null, " Colombo ", LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 2), pageable);
        evaluate(captureSpecification(pageable));
    }

    @Test
    void listUnassigned_mapsParcelAreasWhenPresentOrAbsent() {
        Pageable pageable = PageRequest.of(0, 20);
        Parcel withoutAddresses = parcel(1L);
        Parcel withAddresses = parcel(2L);
        Address pickup = new Address();
        pickup.setCity("Colombo");
        pickup.setDistrict("Colombo");
        Address dropoff = new Address();
        dropoff.setCity("Kandy");
        dropoff.setDistrict("Kandy");
        withAddresses.setPickup(pickup);
        withAddresses.setDropoff(dropoff);
        when(parcelRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(withoutAddresses, withAddresses)));

        Page<UnassignedParcelResponse> result =
                service.listUnassigned(null, null, null, null, pageable);

        assertNull(result.getContent().get(0).pickupCity());
        assertNull(result.getContent().get(0).dropoffCity());
        assertEquals("Colombo", result.getContent().get(1).pickupCity());
        assertEquals("Kandy", result.getContent().get(1).dropoffDistrict());
    }

    @Test
    void listAssigned_buildsPredicatesForOptionalCourierAndActiveOnlyFilters() {
        Pageable pageable = PageRequest.of(0, 20);
        when(parcelRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty());

        service.listAssigned(null, false, pageable);
        evaluate(captureSpecification(pageable));

        service.listAssigned(7L, true, pageable);
        evaluate(captureSpecification(pageable));
    }

    @Test
    void listAssigned_mapsParcelAreasWhenPresent() {
        Pageable pageable = PageRequest.of(0, 20);
        Parcel parcel = parcel(3L);
        parcel.setAssignedCourierId(7L);
        Address pickup = new Address();
        pickup.setCity("Colombo");
        pickup.setDistrict("Colombo");
        Address dropoff = new Address();
        dropoff.setCity("Kandy");
        dropoff.setDistrict("Kandy");
        parcel.setPickup(pickup);
        parcel.setDropoff(dropoff);
        when(parcelRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(parcel)));
        when(courierRepository.findAllById(any()))
                .thenReturn(List.of(CourierProfile.builder().id(7L).userId(10L)
                        .vehicleType(VehicleType.CAR).zoneId(1L).build()));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        Page<AssignedParcelResponse> result = service.listAssigned(7L, false, pageable);

        assertEquals("Colombo", result.getContent().get(0).pickupDistrict());
        assertEquals("Kandy", result.getContent().get(0).dropoffCity());
        assertNull(result.getContent().get(0).courierName());
    }

    @Test
    void assignedSummary_evaluatesEveryStagePredicate() {
        when(parcelRepository.count(any(Specification.class))).thenReturn(0L);

        service.assignedSummary();

        ArgumentCaptor<Specification<Parcel>> captor =
                ArgumentCaptor.forClass(Specification.class);
        verify(parcelRepository, times(4)).count(captor.capture());
        captor.getAllValues().forEach(DispatchServiceSpecificationTest::evaluate);
    }

    @Test
    void assignedSummary_defaultsToZeroForStageMissingFromParcelStatuses() {
        ParcelStatus[] statusesWithoutCreated = Arrays.stream(ParcelStatus.values())
                .filter(status -> status != ParcelStatus.CREATED)
                .toArray(ParcelStatus[]::new);
        when(parcelRepository.count(any(Specification.class))).thenReturn(1L);

        try (var mockedStatuses = mockStatic(ParcelStatus.class)) {
            mockedStatuses.when(ParcelStatus::values).thenReturn(statusesWithoutCreated);

            Map<String, Long> result = service.assignedSummary();

            assertEquals(0L, result.get("CREATED"));
            assertEquals(1L, result.get("PICKED_UP"));
            verify(parcelRepository, times(3)).count(any(Specification.class));
        }
    }

    private Specification<Parcel> captureSpecification(Pageable pageable) {
        ArgumentCaptor<Specification<Parcel>> captor =
                ArgumentCaptor.forClass(Specification.class);
        verify(parcelRepository).findAll(captor.capture(), eq(pageable));
        clearInvocations(parcelRepository);
        return captor.getValue();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Predicate evaluate(Specification<Parcel> specification) {
        Root root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        return specification.toPredicate(root, query, builder);
    }

    private static Parcel parcel(long id) {
        Parcel parcel = new Parcel();
        parcel.setId(id);
        parcel.setTrackingNumber("SD000000000" + id);
        parcel.setStatus(ParcelStatus.CREATED);
        parcel.setSize(ParcelSize.M);
        parcel.setWeightKg(new BigDecimal("1.00"));
        parcel.setCreatedAt(Instant.parse("2026-12-01T10:15:30Z"));
        return parcel;
    }
}
