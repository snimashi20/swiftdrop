package com.swiftdrop.pricing.service;

import com.swiftdrop.pricing.domain.PricingRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("STANDARD")
public class StandardPricingStrategy implements PricingStrategy {

    @Override
    public BigDecimal calculateFee(PricingRule rule, String size, double weightKg, int zonesCrossed) {
        // 1. Calculate the size multiplier (S=1.0, M=1.5, L=2.0)
        BigDecimal sizeMultiplier = BigDecimal.ONE;
        if ("M".equalsIgnoreCase(size)) {
            sizeMultiplier = rule.getSizeFactorM();
        } else if ("L".equalsIgnoreCase(size)) {
            sizeMultiplier = rule.getSizeFactorL();
        }

        // 2. Multiply the BASE FEE by the size multiplier
        BigDecimal baseFee = rule.getBaseFee().multiply(sizeMultiplier);
        
        // 3. Calculate the weight fee
        BigDecimal weightFee = rule.getPerKgFee().multiply(BigDecimal.valueOf(weightKg));
        
        // 4. Calculate the inter-zone surcharge (multiplied by the number of borders crossed)
        BigDecimal surcharge = rule.getInterZoneSurcharge().multiply(BigDecimal.valueOf(zonesCrossed));
        
        // 5. Add them all together and format to 2 decimal places
        return baseFee.add(weightFee).add(surcharge).setScale(2, RoundingMode.HALF_UP);
    }
}
