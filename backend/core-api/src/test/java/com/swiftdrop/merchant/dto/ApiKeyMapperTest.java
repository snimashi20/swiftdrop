package com.swiftdrop.merchant.dto;

import com.swiftdrop.merchant.domain.ApiKey;
import com.swiftdrop.merchant.domain.Merchant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ApiKeyMapperTest {
    private final ApiKeyMapper mapper = Mappers.getMapper(ApiKeyMapper.class);

    @Test
    void mapsApiKeysWithAndWithoutMerchantAndHandlesNullInputs() {
        ApiKey unlinkedKey = ApiKey.builder()
                .id(20L)
                .label("Unlinked")
                .keyPrefix("sdk_unlinked")
                .active(true)
                .build();
        ApiKeyResponse response = mapper.toResponse(unlinkedKey);

        assertEquals(20L, response.id());
        assertNull(response.merchantId());
        assertNull(mapper.toResponse(null));
        assertNull(mapper.toResponseList(null));
        assertEquals(List.of(), mapper.toResponseList(List.of()));
        assertEquals(List.of(response), mapper.toResponseList(List.of(unlinkedKey)));

        ApiKey linkedKey = ApiKey.builder()
                .merchant(Merchant.builder().id(7L).build())
                .build();
        assertEquals(7L, mapper.toResponse(linkedKey).merchantId());
    }

    @Test
    void generatedResponseHandlesNullApiKeyAndRawKey() {
        assertNull(mapper.toGeneratedResponse(null, null));
        assertEquals("plain-key", mapper.toGeneratedResponse(null, "plain-key").apiKey());

        ApiKey apiKey = ApiKey.builder()
                .id(20L)
                .merchant(Merchant.builder().id(7L).build())
                .label("Production")
                .keyPrefix("sdk_prefix")
                .active(true)
                .build();
        ApiKeyGeneratedResponse response = mapper.toGeneratedResponse(apiKey, null);

        assertEquals(20L, response.id());
        assertEquals(7L, response.merchantId());
        assertEquals("Production", response.label());
        assertNull(response.apiKey());
    }
}
