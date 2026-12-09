package com.swiftdrop.dispatch.dto;

import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.parcel.domain.ParcelStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class UnassignedParcelResponseTest {

    @Test
    void recordExposesItsValuesAndImplementsValueSemantics() {
        Instant createdAt = Instant.parse("2026-12-01T10:15:30Z");
        UnassignedParcelResponse response = new UnassignedParcelResponse(
                5L, "SD0000000005", ParcelStatus.CREATED, "Colombo", "Colombo",
                "Kandy", "Kandy", ParcelSize.M, new BigDecimal("2.50"), createdAt);
        UnassignedParcelResponse sameResponse = new UnassignedParcelResponse(
                5L, "SD0000000005", ParcelStatus.CREATED, "Colombo", "Colombo",
                "Kandy", "Kandy", ParcelSize.M, new BigDecimal("2.50"), createdAt);

        assertAll(
                () -> assertEquals(5L, response.id()),
                () -> assertEquals("SD0000000005", response.trackingNumber()),
                () -> assertEquals(ParcelStatus.CREATED, response.status()),
                () -> assertEquals("Colombo", response.pickupCity()),
                () -> assertEquals("Colombo", response.pickupDistrict()),
                () -> assertEquals("Kandy", response.dropoffCity()),
                () -> assertEquals("Kandy", response.dropoffDistrict()),
                () -> assertEquals(ParcelSize.M, response.size()),
                () -> assertEquals(new BigDecimal("2.50"), response.weightKg()),
                () -> assertEquals(createdAt, response.createdAt()),
                () -> assertEquals(response, sameResponse),
                () -> assertEquals(response.hashCode(), sameResponse.hashCode()),
                () -> assertNotNull(response.toString()),
                () -> assertNotEquals(response, new UnassignedParcelResponse(
                        6L, "SD0000000005", ParcelStatus.CREATED, "Colombo", "Colombo",
                        "Kandy", "Kandy", ParcelSize.M, new BigDecimal("2.50"), createdAt)));
    }
}
