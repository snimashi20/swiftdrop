package com.swiftdrop.pricing.service;

import com.swiftdrop.pricing.domain.PricingRule;
import java.math.BigDecimal;

public interface PricingStrategy {
    BigDecimal calculateFee(PricingRule rule, String size, double weightKg, int zonesCrossed);
}
