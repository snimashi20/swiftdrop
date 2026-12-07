package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.pricing.config.BorderDistanceConfig;
import com.swiftdrop.pricing.domain.PricingRule;
import com.swiftdrop.pricing.domain.Zone;
import com.swiftdrop.pricing.dto.QuoteRequest;
import com.swiftdrop.pricing.dto.QuoteResponse;
import com.swiftdrop.pricing.repository.PricingRuleRepository;
import com.swiftdrop.pricing.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Extra tests to push pricing.service branch coverage past 90%.
 * Targets every branch in PricingService, StandardPricingStrategy, and ExpressPricingStrategy.
 */
class PricingServiceBranchCoverageTest {

    private ZoneRepository zoneRepository;
    private PricingRuleRepository pricingRuleRepository;
    private PricingService pricingService;
    private StandardPricingStrategy standardStrategy;
    private BorderDistanceConfig borderConfig;

    private PricingRule rule;

    // Real coordinates from the Flyway migration
    private static final double COLOMBO_LAT = 6.9271, COLOMBO_LON = 79.8612;
    private static final double GAMPAHA_LAT = 7.0840, GAMPAHA_LON = 80.0098; // ~25 km from Colombo
    private static final double KANDY_LAT   = 7.2906, KANDY_LON   = 80.6337; // ~90 km from Colombo
    private static final double RATNAPURA_LAT = 6.6828, RATNAPURA_LON = 80.3992; // ~75 km from Kandy
    private static final double JAFFNA_LAT  = 9.6615, JAFFNA_LON  = 80.0255; // ~305 km from Colombo

    @BeforeEach
    void setUp() {
        zoneRepository = Mockito.mock(ZoneRepository.class);
        pricingRuleRepository = Mockito.mock(PricingRuleRepository.class);
        standardStrategy = new StandardPricingStrategy();

        // Default thresholds: 50/150/300/500
        borderConfig = new BorderDistanceConfig();
        borderConfig.setThresholds(List.of(
                new BorderDistanceConfig.Threshold(50.0, 1),
                new BorderDistanceConfig.Threshold(150.0, 2),
                new BorderDistanceConfig.Threshold(300.0, 3),
                new BorderDistanceConfig.Threshold(500.0, 4),
                new BorderDistanceConfig.Threshold(Double.MAX_VALUE, 5)
        ));

        Map<String, PricingStrategy> strategies = Map.of(
                "STANDARD", standardStrategy,
                "EXPRESS", new ExpressPricingStrategy(standardStrategy)
        );
        pricingService = new PricingService(zoneRepository, pricingRuleRepository, strategies, borderConfig);

        try {
            var field = PricingService.class.getDeclaredField("activeStrategyName");
            field.setAccessible(true);
            field.set(pricingService, "STANDARD");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        rule = PricingRule.builder()
                .id(1L)
                .baseFee(new BigDecimal("200.00"))
                .perKgFee(new BigDecimal("20.00"))
                .interZoneSurcharge(new BigDecimal("10.00"))
                .sizeFactorS(new BigDecimal("1.00"))
                .sizeFactorM(new BigDecimal("1.50"))
                .sizeFactorL(new BigDecimal("2.00"))
                .build();
    }

    // StandardPricingStrategy branches (size S, M, L, null)
    @Test
    void standardPricing_sizeS_uses1_0Multiplier() {
        // (200 + 2*20) * 1.0 + 0 = 240
        BigDecimal fee = standardStrategy.calculateFee(rule, "S", 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    @Test
    void standardPricing_sizeM_uses1_5Multiplier() {
        // (200 + 2*20) * 1.5 + 0 = 360
        BigDecimal fee = standardStrategy.calculateFee(rule, "M", 2.0, 0);
        assertEquals(0, new BigDecimal("360.00").compareTo(fee));
    }

    @Test
    void standardPricing_sizeL_uses2_0Multiplier() {
        // (200 + 2*20) * 2.0 + 0 = 480
        BigDecimal fee = standardStrategy.calculateFee(rule, "L", 2.0, 0);
        assertEquals(0, new BigDecimal("480.00").compareTo(fee));
    }

    @Test
    void standardPricing_nullSize_defaultsTo1_0() {
        BigDecimal fee = standardStrategy.calculateFee(rule, null, 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    @Test
    void standardPricing_unknownSize_defaultsTo1_0() {
        BigDecimal fee = standardStrategy.calculateFee(rule, "X", 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    @Test
    void standardPricing_2Borders_multipliesSurchargeBy2() {
        // 240 + 10*2 = 260
        BigDecimal fee = standardStrategy.calculateFee(rule, "S", 2.0, 2);
        assertEquals(0, new BigDecimal("260.00").compareTo(fee));
    }

    @Test
    void standardPricing_negativeWeight_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> standardStrategy.calculateFee(rule, "S", -1.0, 0));
    }

    // ExpressPricingStrategy branch
    @Test
    void expressPricing_applies1_5xAndRounds() {
        ExpressPricingStrategy express = new ExpressPricingStrategy(standardStrategy);
        // Standard = 240, Express = 360
        BigDecimal fee = express.calculateFee(rule, "S", 2.0, 0);
        assertEquals(0, new BigDecimal("360.00").compareTo(fee));
    }

    // Haversine border counting (uses real coordinates)
    @Test
    void bordersCrossed_sameDistrict_returns0() {
        Zone gampaha = zone(1L, "Gampaha", GAMPAHA_LAT, GAMPAHA_LON);
        when(zoneRepository.findByDistrict("Gampaha")).thenReturn(Optional.of(gampaha));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Gampaha", "Gampaha", ParcelSize.S, "2.0");
        assertFalse(resp.isInterZone());
        assertEquals(0, new BigDecimal("240.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_colomboToGampaha_shortDistance_1Border() {
        // ~25 km → 1 border. Fee = 240 + 10 = 250
        Zone colombo = zone(1L, "Colombo", COLOMBO_LAT, COLOMBO_LON);
        Zone gampaha = zone(2L, "Gampaha", GAMPAHA_LAT, GAMPAHA_LON);
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(colombo));
        when(zoneRepository.findByDistrict("Gampaha")).thenReturn(Optional.of(gampaha));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Colombo", "Gampaha", ParcelSize.S, "2.0");
        assertTrue(resp.isInterZone());
        assertEquals(0, new BigDecimal("250.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_colomboToKandy_midDistance_2Borders() {
        // ~90 km → 2 borders. Fee = 240 + 20 = 260
        Zone colombo = zone(1L, "Colombo", COLOMBO_LAT, COLOMBO_LON);
        Zone kandy = zone(2L, "Kandy", KANDY_LAT, KANDY_LON);
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(colombo));
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(kandy));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Colombo", "Kandy", ParcelSize.S, "2.0");
        assertTrue(resp.isInterZone());
        assertEquals(0, new BigDecimal("260.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_kandyToRatnapura_midDistance_2Borders() {
        // ~75 km → 2 borders. Fee = (200 + 3*20) + 20 = 280
        Zone kandy = zone(1L, "Kandy", KANDY_LAT, KANDY_LON);
        Zone ratnapura = zone(2L, "Ratnapura", RATNAPURA_LAT, RATNAPURA_LON);
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(kandy));
        when(zoneRepository.findByDistrict("Ratnapura")).thenReturn(Optional.of(ratnapura));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Kandy", "Ratnapura", ParcelSize.S, "3.0");
        assertTrue(resp.isInterZone());
        assertEquals(0, new BigDecimal("280.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_colomboToJaffna_longDistance_4Borders() {
        // ~305 km → 4 borders (300-500 bucket). Fee = 240 + 40 = 280
        Zone colombo = zone(1L, "Colombo", COLOMBO_LAT, COLOMBO_LON);
        Zone jaffna = zone(2L, "Jaffna", JAFFNA_LAT, JAFFNA_LON);
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(colombo));
        when(zoneRepository.findByDistrict("Jaffna")).thenReturn(Optional.of(jaffna));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Colombo", "Jaffna", ParcelSize.S, "2.0");
        assertTrue(resp.isInterZone());
        assertEquals(0, new BigDecimal("280.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_missingCoordinates_fallsBackTo1() {
        // Defensive: if migration hasn't run, coordinates are null → return 1
        Zone colombo = zone(1L, "Colombo", null, null);
        Zone kandy = zone(2L, "Kandy", null, null);
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(colombo));
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(kandy));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Colombo", "Kandy", ParcelSize.S, "2.0");
        assertTrue(resp.isInterZone());
        // Fee = 240 + 10 = 250 (1 border fallback)
        assertEquals(0, new BigDecimal("250.00").compareTo(resp.getFee()));
    }

    // Validation branches
    @Test
    void validation_unknownSize_throws() {
        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Colombo");
        req.setDropoffDistrict("Kandy");
        req.setSize(null); // not S/M/L
        req.setWeightKg(new BigDecimal("2.0"));
        // No need to mock — validation throws before DB access
        assertThrows(IllegalArgumentException.class, () -> pricingService.calculateQuote(req));
    }

    @Test
    void validation_zeroWeight_throws() {
        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Colombo");
        req.setDropoffDistrict("Kandy");
        req.setSize(ParcelSize.S);
        req.setWeightKg(BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, () -> pricingService.calculateQuote(req));
    }

    @Test
    void validation_negativeWeight_throws() {
        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Colombo");
        req.setDropoffDistrict("Kandy");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("-1"));
        assertThrows(IllegalArgumentException.class, () -> pricingService.calculateQuote(req));
    }

    // formatDistrictName branches
    @Test
    void formatDistrictName_multiWordNuwaraEliya() {
        Zone nuwaraEliya = zone(1L, "Nuwara Eliya", 6.9497, 80.7891);
        when(zoneRepository.findByDistrict("Nuwara Eliya")).thenReturn(Optional.of(nuwaraEliya));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("nuwara eliya"); // lowercase, will be formatted
        req.setDropoffDistrict("NUWARA ELIYA"); // uppercase, will be formatted
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("1.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertNotNull(resp);
        assertFalse(resp.isInterZone());
    }

    @Test
    void formatDistrictName_handlesNullAndBlankGracefully() {
        // Missing districts should throw NotFoundException from findByDistrict, not NPE
        when(zoneRepository.findByDistrict(anyString())).thenReturn(Optional.empty());

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("   colombo   ");
        req.setDropoffDistrict("COLOMBO");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("1.0"));

        assertThrows(com.swiftdrop.common.exception.NotFoundException.class,
                () -> pricingService.calculateQuote(req));
    }

    // Fallback strategy
    @Test
    void unknownStrategy_fallsBackToStandard() throws Exception {
        var field = PricingService.class.getDeclaredField("activeStrategyName");
        field.setAccessible(true);
        field.set(pricingService, "UNKNOWN");

        Zone gampaha = zone(1L, "Gampaha", GAMPAHA_LAT, GAMPAHA_LON);
        when(zoneRepository.findByDistrict("Gampaha")).thenReturn(Optional.of(gampaha));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteResponse resp = quote("Gampaha", "Gampaha", ParcelSize.S, "2.0");
        assertEquals(0, new BigDecimal("240.00").compareTo(resp.getFee()));
    }

    // Helpers
    private Zone zone(Long id, String district, Double lat, Double lon) {
        return Zone.builder()
                .id(id)
                .name(district + " Zone")
                .district(district)
                .latitude(lat)
                .longitude(lon)
                .build();
    }

    private QuoteResponse quote(String pickup, String dropoff, ParcelSize size, String weight) {
        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict(pickup);
        req.setDropoffDistrict(dropoff);
        req.setSize(size);
        req.setWeightKg(new BigDecimal(weight));
        return pricingService.calculateQuote(req);
    }
}
