package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.pricing.domain.PricingRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("EXPRESS")
public class ExpressPricingStrategy implements PricingStrategy {

    private final StandardPricingStrategy standardStrategy;

    public ExpressPricingStrategy(StandardPricingStrategy standardStrategy) {
        this.standardStrategy = standardStrategy;
    }

    @Override
    public BigDecimal calculateFee(PricingRule rule, ParcelSize size, double weightKg, int zonesCrossed) {
        BigDecimal standardFee = standardStrategy.calculateFee(rule, size, weightKg, zonesCrossed);
        return standardFee.multiply(new BigDecimal("1.50")).setScale(2, RoundingMode.HALF_UP);
    }
}
