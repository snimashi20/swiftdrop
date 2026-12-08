package com.swiftdrop.dispatch.dto;

import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.domain.VehicleType;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class CourierProfileMapperTest {

    private final CourierProfileMapper mapper = Mappers.getMapper(CourierProfileMapper.class);

    @Test
    void toResponse_mapsProfileFields() {
        Instant createdAt = Instant.parse("2026-12-01T10:15:30Z");
        Instant updatedAt = Instant.parse("2026-12-02T10:15:30Z");
        CourierProfile profile = CourierProfile.builder()
                .id(1L)
                .userId(10L)
                .vehicleType(VehicleType.MOTORBIKE)
                .zoneId(3L)
                .active(false)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();

        assertEquals(new CourierProfileResponse(
                1L, 10L, VehicleType.MOTORBIKE, 3L, false, createdAt, updatedAt),
                mapper.toResponse(profile));
    }

    @Test
    void toResponse_returnsNullForNullEntity() {
        assertNull(mapper.toResponse(null));
    }
}
