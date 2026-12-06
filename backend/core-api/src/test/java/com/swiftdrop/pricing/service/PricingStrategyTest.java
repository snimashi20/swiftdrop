package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.pricing.domain.PricingRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PricingStrategyTest {

    private final StandardPricingStrategy standardStrategy = new StandardPricingStrategy();
    private final ExpressPricingStrategy expressStrategy = new ExpressPricingStrategy(standardStrategy);

    @Test
    void standardPricing_calculatesCorrectly() {
        PricingRule rule = PricingRule.builder()
                .baseFee(new BigDecimal("200.00"))
                .perKgFee(new BigDecimal("20.00"))
                .interZoneSurcharge(new BigDecimal("10.00"))
                .sizeFactorS(new BigDecimal("1.00"))
                .sizeFactorM(new BigDecimal("1.50"))
                .sizeFactorL(new BigDecimal("2.00"))
                .build();

        // 200 + (2kg * 20) + 0 (size factor S is 1) + (2 borders * 10) = 260
        BigDecimal fee = standardStrategy.calculateFee(rule, "S", 2.0, 2);
        assertEquals(0, new BigDecimal("260.00").compareTo(fee));
    }

    @Test
    void expressPricing_calculatesCorrectly() {
        PricingRule rule = PricingRule.builder()
                .baseFee(new BigDecimal("200.00"))
                .perKgFee(new BigDecimal("20.00"))
                .interZoneSurcharge(new BigDecimal("10.00"))
                .sizeFactorS(new BigDecimal("1.00"))
                .sizeFactorM(new BigDecimal("1.50"))
                .sizeFactorL(new BigDecimal("2.00"))
                .build();

        // Standard fee is 260, express is 260 * 1.5 = 390
        BigDecimal fee = expressStrategy.calculateFee(rule, "S", 2.0, 2);
        assertEquals(0, new BigDecimal("390.00").compareTo(fee));
    }
    
    // Add any other test methods you had, just change ParcelSize.M to "M", etc.
}
