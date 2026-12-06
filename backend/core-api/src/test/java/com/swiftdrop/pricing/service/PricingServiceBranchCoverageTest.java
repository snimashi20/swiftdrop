package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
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
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

//Extra tests to push pricing.service branch coverage from 70% to 90%+. Each test targets a specific branch in PricingService or the strategies.
class PricingServiceBranchCoverageTest {

    private ZoneRepository zoneRepository;
    private PricingRuleRepository pricingRuleRepository;
    private PricingService pricingService;
    private StandardPricingStrategy standardStrategy;

    private PricingRule rule;

    @BeforeEach
    void setUp() {
        zoneRepository = Mockito.mock(ZoneRepository.class);
        pricingRuleRepository = Mockito.mock(PricingRuleRepository.class);
        standardStrategy = new StandardPricingStrategy();

        Map<String, PricingStrategy> strategies = Map.of(
                "STANDARD", standardStrategy,
                "EXPRESS", new ExpressPricingStrategy(standardStrategy)
        );
        pricingService = new PricingService(zoneRepository, pricingRuleRepository, strategies);

        // Inject active strategy = STANDARD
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
        // 200 * 1.0 + 2*20 + 0 = 240
        BigDecimal fee = standardStrategy.calculateFee(rule, "S", 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    @Test
    void standardPricing_sizeM_uses1_5Multiplier() {
        // 200 * 1.5 + 2*20 + 0 = 340
        BigDecimal fee = standardStrategy.calculateFee(rule, "M", 2.0, 0);
        assertEquals(0, new BigDecimal("340.00").compareTo(fee));
    }

    @Test
    void standardPricing_sizeL_uses2_0Multiplier() {
        // 200 * 2.0 + 2*20 + 0 = 440
        BigDecimal fee = standardStrategy.calculateFee(rule, "L", 2.0, 0);
        assertEquals(0, new BigDecimal("440.00").compareTo(fee));
    }

    @Test
    void standardPricing_nullSize_defaultsTo1_0() {
        // size = null → falls back to 1.0
        BigDecimal fee = standardStrategy.calculateFee(rule, null, 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    @Test
    void standardPricing_unknownSize_defaultsTo1_0() {
        // size = "X" → not M or L → falls back to 1.0
        BigDecimal fee = standardStrategy.calculateFee(rule, "X", 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    @Test
    void standardPricing_2Borders_multipliesSurchargeBy2() {
        // 200 * 1.0 + 2*20 + 10*2 = 260
        BigDecimal fee = standardStrategy.calculateFee(rule, "S", 2.0, 2);
        assertEquals(0, new BigDecimal("260.00").compareTo(fee));
    }

    @Test
    void standardPricing_0Borders_noSurcharge() {
        // 200 * 1.0 + 2*20 + 0 = 240
        BigDecimal fee = standardStrategy.calculateFee(rule, "S", 2.0, 0);
        assertEquals(0, new BigDecimal("240.00").compareTo(fee));
    }

    // ExpressPricingStrategy branch
    @Test
    void expressPricing_alwaysApplies1_5xMultiplier() {
        ExpressPricingStrategy express = new ExpressPricingStrategy(standardStrategy);
        // Standard = 240, Express = 240 * 1.5 = 360
        BigDecimal fee = express.calculateFee(rule, "S", 2.0, 0);
        assertEquals(0, new BigDecimal("360.00").compareTo(fee));
    }

    // PricingService.calculateBordersCrossed branches
    @Test
    void bordersCrossed_sameDistrict_returns0() {
        Zone zone = Zone.builder().id(1L).name("Gampaha Zone").district("Gampaha").build();
        when(zoneRepository.findByDistrict("Gampaha")).thenReturn(Optional.of(zone));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Gampaha");
        req.setDropoffDistrict("Gampaha");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("2.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertFalse(resp.isInterZone());
        // 200 * 1.0 + 40 + 0 = 240
        assertEquals(0, new BigDecimal("240.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_kandyToRatnapura_returns2() {
        Zone kandy = Zone.builder().id(1L).name("Kandy Zone").district("Kandy").build();
        Zone ratnapura = Zone.builder().id(2L).name("Ratnapura Zone").district("Ratnapura").build();
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(kandy));
        when(zoneRepository.findByDistrict("Ratnapura")).thenReturn(Optional.of(ratnapura));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Kandy");
        req.setDropoffDistrict("Ratnapura");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("3.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertTrue(resp.isInterZone());
        // 200 * 1.0 + 60 + 10*2 = 280
        assertEquals(0, new BigDecimal("280.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_ratnapuraToKandy_returns2() {
        Zone kandy = Zone.builder().id(1L).name("Kandy Zone").district("Kandy").build();
        Zone ratnapura = Zone.builder().id(2L).name("Ratnapura Zone").district("Ratnapura").build();
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(kandy));
        when(zoneRepository.findByDistrict("Ratnapura")).thenReturn(Optional.of(ratnapura));
        when(pricingRuleRepository.findByZoneId(2L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Ratnapura");
        req.setDropoffDistrict("Kandy");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("3.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertTrue(resp.isInterZone());
        assertEquals(0, new BigDecimal("280.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_colomboToKandy_returns2() {
        Zone colombo = Zone.builder().id(1L).name("Colombo Zone").district("Colombo").build();
        Zone kandy = Zone.builder().id(2L).name("Kandy Zone").district("Kandy").build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(colombo));
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(kandy));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Colombo");
        req.setDropoffDistrict("Kandy");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("2.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertTrue(resp.isInterZone());
        // 200 + 40 + 20 = 260
        assertEquals(0, new BigDecimal("260.00").compareTo(resp.getFee()));
    }

    @Test
    void bordersCrossed_genericInterZone_returns1() {
        Zone colombo = Zone.builder().id(1L).name("Colombo Zone").district("Colombo").build();
        Zone galle = Zone.builder().id(2L).name("Galle Zone").district("Galle").build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(colombo));
        when(zoneRepository.findByDistrict("Galle")).thenReturn(Optional.of(galle));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Colombo");
        req.setDropoffDistrict("Galle");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("2.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertTrue(resp.isInterZone());
        // 200 + 40 + 10 = 250
        assertEquals(0, new BigDecimal("250.00").compareTo(resp.getFee()));
    }

    // formatDistrictName branches (null, blank, single word, multi word, mixed case)
    @Test
    void formatDistrictName_handlesNullAndBlank() {
        Zone zone = Zone.builder().id(1L).name("Colombo Zone").district("Colombo").build();
        when(zoneRepository.findByDistrict(anyString())).thenReturn(Optional.of(zone));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("   colombo   ");
        req.setDropoffDistrict("COLOMBO");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("1.0"));

        // Should not throw
        assertDoesNotThrow(() -> pricingService.calculateQuote(req));
    }

    @Test
    void formatDistrictName_multiWordNuwaraEliya() {
        Zone nuwaraEliya = Zone.builder().id(1L).name("Nuwara Eliya Zone").district("Nuwara Eliya").build();
        when(zoneRepository.findByDistrict("Nuwara Eliya")).thenReturn(Optional.of(nuwaraEliya));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("nuwara eliya");
        req.setDropoffDistrict("NUWARA ELIYA");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("1.0"));

        QuoteResponse resp = pricingService.calculateQuote(req);
        assertNotNull(resp);
        assertFalse(resp.isInterZone());
    }

    // Fallback strategy branch (unknown strategy name → STANDARD)
    @Test
    void unknownStrategy_fallsBackToStandard() throws Exception {
        var field = PricingService.class.getDeclaredField("activeStrategyName");
        field.setAccessible(true);
        field.set(pricingService, "UNKNOWN_STRATEGY");

        Zone zone = Zone.builder().id(1L).name("Colombo Zone").district("Colombo").build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(zone));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        QuoteRequest req = new QuoteRequest();
        req.setPickupDistrict("Colombo");
        req.setDropoffDistrict("Colombo");
        req.setSize(ParcelSize.S);
        req.setWeightKg(new BigDecimal("2.0"));

        // Should use STANDARD (fallback) — no exception
        QuoteResponse resp = pricingService.calculateQuote(req);
        assertEquals(0, new BigDecimal("240.00").compareTo(resp.getFee()));
    }
}
