package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.pricing.domain.PricingRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("STANDARD")
public class StandardPricingStrategy implements PricingStrategy {

    @Override
    public BigDecimal calculateFee(PricingRule rule, ParcelSize size, double weightKg, int zonesCrossed) {
        if (weightKg < 0) {
            throw new IllegalArgumentException("Weight cannot be negative");
        }
        
        BigDecimal sizeFactor;
        switch (size) {
            case M: sizeFactor = rule.getSizeFactorM(); break;
            case L: sizeFactor = rule.getSizeFactorL(); break;
            case S:
            default: sizeFactor = rule.getSizeFactorS(); break;
        }

        BigDecimal basePlusWeight = rule.getBaseFee()
                .add(rule.getPerKgFee().multiply(BigDecimal.valueOf(weightKg)));
        BigDecimal subtotal = basePlusWeight.multiply(sizeFactor);
        BigDecimal surcharge = rule.getInterZoneSurcharge()
                .multiply(BigDecimal.valueOf(zonesCrossed));
        
        return subtotal.add(surcharge).setScale(2, RoundingMode.HALF_UP);
    }
}
