package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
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
                // Test with non-default S factor to prove the strategy uses the DB value
                .sizeFactorS(new BigDecimal("1.10"))
                .sizeFactorM(new BigDecimal("1.50"))
                .sizeFactorL(new BigDecimal("2.00"))
                .build();
    }

    @Test
    void sizeS_usesRuleValue() {
        // (200 + 2*20) * 1.10 = 264.00
        assertEquals(new BigDecimal("264.00"), standardStrategy.calculateFee(rule, ParcelSize.S, 2.0, 0));
    }

    @Test
    void sizeM_uses1_5Multiplier() {
        // (200 + 2*20) * 1.50 = 360.00
        assertEquals(new BigDecimal("360.00"), standardStrategy.calculateFee(rule, ParcelSize.M, 2.0, 0));
    }

    @Test
    void sizeL_uses2_0Multiplier() {
        // (200 + 2*20) * 2.00 = 480.00
        assertEquals(new BigDecimal("480.00"), standardStrategy.calculateFee(rule, ParcelSize.L, 2.0, 0));
    }

    @Test
    void interZone_2Borders_adds20Surcharge() {
        // (200 + 2*20) * 1.10 + (10 * 2) = 264 + 20 = 284.00
        assertEquals(new BigDecimal("284.00"), standardStrategy.calculateFee(rule, ParcelSize.S, 2.0, 2));
    }

    @Test
    void invalidWeight_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> {
            standardStrategy.calculateFee(rule, ParcelSize.S, -1.0, 0);
        });
    }

    @Test
    void expressPricing_roundsTo2Decimals() {
        // Standard = 264.00, Express = 264.00 * 1.5 = 396.00
        assertEquals(new BigDecimal("396.00"), expressStrategy.calculateFee(rule, ParcelSize.S, 2.0, 0));
    }
}
