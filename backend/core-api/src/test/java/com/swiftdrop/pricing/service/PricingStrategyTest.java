package com.swiftdrop.pricing.service;

import com.swiftdrop.pricing.domain.PricingRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PricingStrategyTest {

    private StandardPricingStrategy standardStrategy;
    private ExpressPricingStrategy expressStrategy;
    private PricingRule rule;

    @BeforeEach
    void setUp() {
        standardStrategy = new StandardPricingStrategy();
        expressStrategy = new ExpressPricingStrategy(standardStrategy);
        
        rule = PricingRule.builder()
                .baseFee(new BigDecimal("200.00"))
                .perKgFee(new BigDecimal("20.00"))
                .interZoneSurcharge(new BigDecimal("10.00"))
                .sizeFactorS(new BigDecimal("1.00"))
                .sizeFactorM(new BigDecimal("1.50"))
                .sizeFactorL(new BigDecimal("2.00"))
                .build();
    }

    @Test
    void sizeS_uses1_0Multiplier() {
        // (200 + 2*20) * 1.0 = 240
        assertEquals(new BigDecimal("240.00"), standardStrategy.calculateFee(rule, "S", 2.0, 0));
    }

    @Test
    void sizeL_uses2_0Multiplier() {
        // (200 + 2*20) * 2.0 = 480
        assertEquals(new BigDecimal("480.00"), standardStrategy.calculateFee(rule, "L", 2.0, 0));
    }

    @Test
    void interZone_2Borders_adds20Surcharge() {
        // 240 + (10 * 2) = 260
        assertEquals(new BigDecimal("260.00"), standardStrategy.calculateFee(rule, "S", 2.0, 2));
    }

    @Test
    void invalidWeight_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> {
            standardStrategy.calculateFee(rule, "S", -1.0, 0);
        });
    }

    @Test
    void expressPricing_roundsTo2Decimals() {
        // Standard = 240, Express = 240 * 1.5 = 360
        assertEquals(new BigDecimal("360.00"), expressStrategy.calculateFee(rule, "S", 2.0, 0));
    }
}
