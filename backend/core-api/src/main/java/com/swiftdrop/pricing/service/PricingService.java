package com.swiftdrop.pricing.service;

import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.pricing.config.BorderDistanceConfig;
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
    private final BorderDistanceConfig borderConfig;

    @Value("${PRICING_STRATEGY:STANDARD}")
    private String activeStrategyName;

    public QuoteResponse calculateQuote(QuoteRequest request) {
        if (request.getSize() == null) {
            throw new IllegalArgumentException("Size is required");
        }
        double weight = request.getWeightKg() != null ? request.getWeightKg().doubleValue() : 0.0;
        if (weight <= 0) {
            throw new IllegalArgumentException("Weight must be greater than zero.");
        }

        String pickupDistrict = formatDistrictName(request.getPickupDistrict());
        String dropoffDistrict = formatDistrictName(request.getDropoffDistrict());

        Zone pickupZone = zoneRepository.findByDistrict(pickupDistrict)
                .orElseThrow(() -> new NotFoundException("Pickup zone not found for district: " + pickupDistrict));
        Zone dropoffZone = zoneRepository.findByDistrict(dropoffDistrict)
                .orElseThrow(() -> new NotFoundException("Dropoff zone not found for district: " + dropoffDistrict));

        PricingRule rule = pricingRuleRepository.findByZoneId(pickupZone.getId())
                .orElseThrow(() -> new NotFoundException("Pricing rule not found for zone: " + pickupZone.getName()));

        int zonesCrossed = calculateBordersCrossed(pickupZone, dropoffZone);

        PricingStrategy strategy = strategies.getOrDefault(
                activeStrategyName.toUpperCase(), strategies.get("STANDARD"));
        var fee = strategy.calculateFee(rule, request.getSize(), weight, zonesCrossed);

        return QuoteResponse.builder()
                .fee(fee)
                .pickupZone(pickupZone.getName())
                .dropoffZone(dropoffZone.getName())
                .pickupZoneId(pickupZone.getId())
                .dropoffZoneId(dropoffZone.getId())
                .isInterZone(zonesCrossed > 0)
                .build();
    }

    private int calculateBordersCrossed(Zone pickup, Zone dropoff) {
        if (pickup.getId().equals(dropoff.getId())) return 0;
        if (pickup.getLatitude() == null || pickup.getLongitude() == null
                || dropoff.getLatitude() == null || dropoff.getLongitude() == null) {
            return 1;
        }
        double km = haversineKm(pickup.getLatitude(), pickup.getLongitude(),
                                dropoff.getLatitude(), dropoff.getLongitude());
        for (BorderDistanceConfig.Threshold t : borderConfig.getThresholds()) {
            if (km <= t.getMaxKm()) {
                return Math.max(1, t.getBorders());
            }
        }
        return 1;
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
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
