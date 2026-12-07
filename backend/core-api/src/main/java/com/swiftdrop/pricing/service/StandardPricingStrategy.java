package com.swiftdrop.pricing.service;

import com.swiftdrop.pricing.domain.PricingRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("STANDARD")
public class StandardPricingStrategy implements PricingStrategy {

    @Override
    public BigDecimal calculateFee(PricingRule rule, String size, double weightKg, int zonesCrossed) {
        if (weightKg < 0) {
            throw new IllegalArgumentException("Weight cannot be negative");
        }
        
        // Determine size multiplier
        BigDecimal sizeFactor = BigDecimal.ONE;
        if ("M".equalsIgnoreCase(size)) {
            sizeFactor = rule.getSizeFactorM();
        } else if ("L".equalsIgnoreCase(size)) {
            sizeFactor = rule.getSizeFactorL();
        }

        // Original formula: (base + weight * perKg) * sizeFactor
        BigDecimal basePlusWeight = rule.getBaseFee().add(rule.getPerKgFee().multiply(BigDecimal.valueOf(weightKg)));
        BigDecimal subtotal = basePlusWeight.multiply(sizeFactor);
        
        // Add border surcharge
        BigDecimal surcharge = rule.getInterZoneSurcharge().multiply(BigDecimal.valueOf(zonesCrossed));
        
        return subtotal.add(surcharge).setScale(2, RoundingMode.HALF_UP);
    }
}
