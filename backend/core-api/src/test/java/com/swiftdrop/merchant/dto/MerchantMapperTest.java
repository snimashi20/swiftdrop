package com.swiftdrop.merchant.dto;

import com.swiftdrop.merchant.domain.Merchant;
import com.swiftdrop.merchant.domain.MerchantStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MerchantMapperTest {
    private final MerchantMapper mapper = Mappers.getMapper(MerchantMapper.class);

    @Test
    void mapsMerchantFieldsAndHandlesNullSource() {
        Instant createdAt = Instant.parse("2026-11-20T10:15:30Z");
        Merchant merchant = Merchant.builder()
                .id(20L)
                .userId(10L)
                .businessName("Ceylon Craft Corner")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("BR-2026-01")
                .businessAddress("24 Galle Road")
                .businessDescription("Crafts and gifts")
                .verificationDeclarationAccepted(true)
                .contactName("Alex Morgan")
                .contactEmail("merchant@example.test")
                .contactPhone("0771234567")
                .status(MerchantStatus.APPROVED)
                .rejectionReason("previous note")
                .createdAt(createdAt)
                .reviewedAt(createdAt)
                .reviewedBy(7L)
                .build();

        MerchantResponseDto response = mapper.toDto(merchant);

        assertEquals(20L, response.getId());
        assertEquals(10L, response.getUserId());
        assertEquals("Ceylon Craft Corner", response.getBusinessName());
        assertEquals("SOLE_PROPRIETORSHIP", response.getBusinessType());
        assertEquals("BR-2026-01", response.getRegistrationNumber());
        assertEquals("24 Galle Road", response.getBusinessAddress());
        assertEquals("Crafts and gifts", response.getBusinessDescription());
        assertEquals(true, response.getVerificationDeclarationAccepted());
        assertEquals("Alex Morgan", response.getContactName());
        assertEquals("merchant@example.test", response.getContactEmail());
        assertEquals("0771234567", response.getContactPhone());
        assertEquals(MerchantStatus.APPROVED, response.getStatus());
        assertEquals("previous note", response.getRejectionReason());
        assertEquals(createdAt, response.getCreatedAt());
        assertEquals(createdAt, response.getReviewedAt());
        assertEquals(7L, response.getReviewedBy());
        assertNull(mapper.toDto(null));
    }
}
