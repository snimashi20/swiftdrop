package com.swiftdrop.pricing.service;

import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.pricing.domain.PricingRule;
import com.swiftdrop.pricing.domain.Zone;
import com.swiftdrop.pricing.dto.QuoteRequest;
import com.swiftdrop.pricing.dto.QuoteResponse;
import com.swiftdrop.pricing.repository.PricingRuleRepository;
import com.swiftdrop.pricing.repository.ZoneRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PricingService {

    private final ZoneRepository zoneRepository;
    private final PricingRuleRepository pricingRuleRepository;
    private final Map<String, PricingStrategy> strategies;

    @Value("${PRICING_STRATEGY:STANDARD}")
    private String activeStrategyName;

    public QuoteResponse calculateQuote(QuoteRequest request) {
        
        String pickupDistrict = formatDistrictName(request.getPickupDistrict());
        String dropoffDistrict = formatDistrictName(request.getDropoffDistrict());

        Zone pickupZone = zoneRepository.findByDistrict(pickupDistrict)
                .orElseThrow(() -> new NotFoundException("Pickup zone not found for district: " + pickupDistrict));

        Zone dropoffZone = zoneRepository.findByDistrict(dropoffDistrict)
                .orElseThrow(() -> new NotFoundException("Dropoff zone not found for district: " + dropoffDistrict));

        PricingRule rule = pricingRuleRepository.findByZoneId(pickupZone.getId())
                .orElseThrow(() -> new NotFoundException("Pricing rule not found for zone: " + pickupZone.getName()));

        // FIX: Compare the actual district names, not the zone IDs.
        int zonesCrossed;
        if (pickupDistrict.equalsIgnoreCase(dropoffDistrict)) {
            zonesCrossed = 0; // Same district -> No border crossed
        } else {
            zonesCrossed = calculateBordersCrossed(pickupDistrict, dropoffDistrict);
        }

        PricingStrategy strategy = strategies.getOrDefault(activeStrategyName.toUpperCase(), strategies.get("STANDARD"));

        String sizeString = request.getSize() != null ? request.getSize().name() : "S";
        double weight = request.getWeightKg() != null ? request.getWeightKg().doubleValue() : 0.0;

        var fee = strategy.calculateFee(rule, sizeString, weight, zonesCrossed);

        return QuoteResponse.builder()
                .fee(fee)
                .pickupZone(pickupZone.getName())
                .dropoffZone(dropoffZone.getName())
                .pickupZoneId(pickupZone.getId())
                .dropoffZoneId(dropoffZone.getId())
                .isInterZone(zonesCrossed > 0)
                .build();
    }

    private int calculateBordersCrossed(String pickup, String dropoff) {
        // If they are in the exact same district, return 0 immediately
        if (pickup.equalsIgnoreCase(dropoff)) return 0;

        if ((pickup.equalsIgnoreCase("Kandy") && dropoff.equalsIgnoreCase("Ratnapura")) ||
            (pickup.equalsIgnoreCase("Ratnapura") && dropoff.equalsIgnoreCase("Kandy"))) {
            return 2;
        }
        
        if ((pickup.equalsIgnoreCase("Colombo") && dropoff.equalsIgnoreCase("Kandy")) ||
            (pickup.equalsIgnoreCase("Kandy") && dropoff.equalsIgnoreCase("Colombo"))) {
            return 2;
        }

        return 1;
    }

    private String formatDistrictName(String district) {
        if (district == null || district.isBlank()) return district;
        
        String[] words = district.trim().toLowerCase().split(" ");
        StringBuilder formatted = new StringBuilder();
        for (String word : words) {
            if (word.length() > 0) {
                formatted.append(Character.toUpperCase(word.charAt(0)))
                         .append(word.substring(1))
                         .append(" ");
            }
        }
        return formatted.toString().trim();
    }
}
