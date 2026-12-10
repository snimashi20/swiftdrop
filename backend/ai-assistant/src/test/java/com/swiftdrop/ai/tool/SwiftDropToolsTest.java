package com.swiftdrop.ai.tool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class SwiftDropToolsTest {

    private SwiftDropTools tools;

    @BeforeEach
    void setUp() {
        // Class loading verifies Map.ofEntries has no duplicate keys.
        // If a duplicate existed, this line would throw IllegalArgumentException.
        tools = new SwiftDropTools(mock(RestClient.class), "http://localhost:8080");
    }

    @Test
    void resolveDistrict_negombo_returnsGampaha() {
        // The viva demo frequently asks about Negombo; it must never need Nominatim.
        assertEquals("Gampaha", tools.resolveDistrict("negombo"));
    }

    @Test
    void resolveDistrict_kelaniya_returnsGampaha() {
        assertEquals("Gampaha", tools.resolveDistrict("kelaniya"));
    }

    @Test
    void resolveDistrict_nugegoda_returnsColombo() {
        assertEquals("Colombo", tools.resolveDistrict("nugegoda"));
    }

    @Test
    void resolveDistrict_peradeniya_returnsKandy() {
        assertEquals("Kandy", tools.resolveDistrict("peradeniya"));
    }

    @Test
    void resolveDistrict_nuwaraEliya_noSpace_returnsNuwaraEliya() {
        // Handles the typo "nuwaraeliya" without hitting Nominatim
        assertEquals("Nuwara Eliya", tools.resolveDistrict("nuwaraeliya"));
    }

    @Test
    void resolveDistrict_caseInsensitive() {
        assertEquals("Gampaha", tools.resolveDistrict("NEGOMBO"));
        assertEquals("Colombo", tools.resolveDistrict("Moratuwa"));
    }

    @Test
    void resolveDistrict_exactDistrictName_returnsSameDistrict() {
        // Both are covered by LOCAL_OVERRIDES (Badulla via district-name loop, Ampara via override),
        // proving the fallback chain reaches the right district without Nominatim.
        assertEquals("Badulla", tools.resolveDistrict("Badulla"));
        assertEquals("Ampara", tools.resolveDistrict("ampara"));
    }
}
