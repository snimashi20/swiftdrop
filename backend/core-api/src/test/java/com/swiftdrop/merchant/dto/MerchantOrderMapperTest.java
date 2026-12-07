package com.swiftdrop.merchant.dto;

import com.swiftdrop.merchant.domain.MerchantOrder;
import com.swiftdrop.parcel.domain.Parcel;
import com.swiftdrop.parcel.domain.ParcelStatus;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MerchantOrderMapperTest {
    private final MerchantOrderMapper mapper = Mappers.getMapper(MerchantOrderMapper.class);

    @Test
    void mapsOrderAndParcelFieldsAndHandlesNullSources() {
        Instant createdAt = Instant.parse("2026-11-20T10:15:30Z");
        MerchantOrder order = MerchantOrder.builder()
                .externalOrderId("WEB-1001")
                .createdAt(createdAt)
                .build();
        Parcel parcel = new Parcel();
        parcel.setTrackingNumber("SDABCDEFGHIJ");
        parcel.setStatus(ParcelStatus.CREATED);
        parcel.setFee(new BigDecimal("125.50"));
        parcel.setCreatedAt(createdAt);

        MerchantOrderResponse response = mapper.toResponse(order, parcel);

        assertEquals("WEB-1001", response.getExternalOrderId());
        assertEquals("SDABCDEFGHIJ", response.getTrackingNumber());
        assertEquals(ParcelStatus.CREATED, response.getStatus());
        assertEquals(new BigDecimal("125.50"), response.getFee());
        assertEquals(createdAt, response.getCreatedAt());
        assertNull(mapper.toResponse(null, null));
        assertNull(mapper.toResponse(order, null).getTrackingNumber());
        assertNull(mapper.toResponse(null, parcel).getExternalOrderId());
    }
}
