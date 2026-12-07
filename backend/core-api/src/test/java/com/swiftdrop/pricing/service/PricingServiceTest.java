package com.swiftdrop.pricing.service;

import com.swiftdrop.parcel.domain.ParcelSize;
import com.swiftdrop.pricing.config.BorderDistanceConfig;
import com.swiftdrop.pricing.domain.PricingRule;
import com.swiftdrop.pricing.domain.Zone;
import com.swiftdrop.pricing.dto.QuoteRequest;
import com.swiftdrop.pricing.dto.QuoteResponse;
import com.swiftdrop.pricing.repository.PricingRuleRepository;
import com.swiftdrop.pricing.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class PricingServiceTest {

    private ZoneRepository zoneRepository;
    private PricingRuleRepository pricingRuleRepository;
    private PricingService pricingService;
    private PricingStrategy standardStrategy;
    private PricingStrategy expressStrategy;
    private BorderDistanceConfig borderConfig;

    @BeforeEach
    void setUp() {
        zoneRepository = Mockito.mock(ZoneRepository.class);
        pricingRuleRepository = Mockito.mock(PricingRuleRepository.class);
        standardStrategy = Mockito.mock(PricingStrategy.class);
        expressStrategy = Mockito.mock(PricingStrategy.class);

        borderConfig = new BorderDistanceConfig();
        borderConfig.setThresholds(List.of(
                new BorderDistanceConfig.Threshold(50.0, 1),
                new BorderDistanceConfig.Threshold(150.0, 2),
                new BorderDistanceConfig.Threshold(300.0, 3),
                new BorderDistanceConfig.Threshold(500.0, 4),
                new BorderDistanceConfig.Threshold(Double.MAX_VALUE, 5)
        ));

        Map<String, PricingStrategy> strategies = Map.of(
                "STANDARD", standardStrategy,
                "EXPRESS", expressStrategy
        );

        pricingService = new PricingService(zoneRepository, pricingRuleRepository, strategies, borderConfig);
        
        // Inject the active strategy name via reflection
        try {
            var field = PricingService.class.getDeclaredField("activeStrategyName");
            field.setAccessible(true);
            field.set(pricingService, "STANDARD");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void calculateQuote_Success() {
        // Setup request
        QuoteRequest request = new QuoteRequest();
        request.setPickupDistrict("Colombo");
        request.setDropoffDistrict("Kandy");
        request.setWeightKg(new BigDecimal("2.0"));
        request.setSize(ParcelSize.M);

        // Setup mock zones (with coordinates so Haversine doesn't crash)
        Zone pickupZone = Zone.builder().id(1L).name("Colombo Zone").district("Colombo")
                .latitude(6.9271).longitude(79.8612).build();
        Zone dropoffZone = Zone.builder().id(2L).name("Kandy Zone").district("Kandy")
                .latitude(7.2906).longitude(80.6337).build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(pickupZone));
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(dropoffZone));

        // Setup mock pricing rule
        PricingRule rule = PricingRule.builder().id(1L).build();
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        // Mock the strategy to return the expected value (1150.00)
        when(standardStrategy.calculateFee(any(PricingRule.class), anyString(), anyDouble(), anyInt()))
                .thenReturn(new BigDecimal("1150.00"));

        // Execute
        QuoteResponse response = pricingService.calculateQuote(request);

        // Assert
        assertEquals(new BigDecimal("1150.00"), response.getFee());
        assertEquals("Colombo Zone", response.getPickupZone());
        assertEquals("Kandy Zone", response.getDropoffZone());
    }

    @Test
    void calculateQuote_expressStrategy_usedWhenConfigured() {
        // Set active strategy to EXPRESS
        try {
            var field = PricingService.class.getDeclaredField("activeStrategyName");
            field.setAccessible(true);
            field.set(pricingService, "EXPRESS");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // Setup request
        QuoteRequest request = new QuoteRequest();
        request.setPickupDistrict("Colombo");
        request.setDropoffDistrict("Kandy");
        request.setWeightKg(new BigDecimal("2.0"));
        request.setSize(ParcelSize.M);

        // Setup mock zones
        Zone pickupZone = Zone.builder().id(1L).name("Colombo Zone").district("Colombo")
                .latitude(6.9271).longitude(79.8612).build();
        Zone dropoffZone = Zone.builder().id(2L).name("Kandy Zone").district("Kandy")
                .latitude(7.2906).longitude(80.6337).build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(pickupZone));
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(dropoffZone));

        // Setup mock pricing rule
        PricingRule rule = PricingRule.builder().id(1L).build();
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.of(rule));

        // Mock the strategy to return the expected value (1725.00)
        when(expressStrategy.calculateFee(any(PricingRule.class), anyString(), anyDouble(), anyInt()))
                .thenReturn(new BigDecimal("1725.00"));

        // Execute
        QuoteResponse response = pricingService.calculateQuote(request);

        // Assert
        assertEquals(new BigDecimal("1725.00"), response.getFee());
    }

    @Test
    void calculateQuote_throwsWhenPickupZoneNotFound() {
        QuoteRequest request = new QuoteRequest();
        request.setPickupDistrict("Unknown");
        request.setDropoffDistrict("Kandy");
        request.setSize(ParcelSize.S);
        request.setWeightKg(new BigDecimal("2.0"));

        when(zoneRepository.findByDistrict("Unknown")).thenReturn(Optional.empty());

        assertThrows(com.swiftdrop.common.exception.NotFoundException.class,
                () -> pricingService.calculateQuote(request));
    }

    @Test
    void calculateQuote_throwsWhenDropoffZoneNotFound() {
        QuoteRequest request = new QuoteRequest();
        request.setPickupDistrict("Colombo");
        request.setDropoffDistrict("Unknown");
        request.setSize(ParcelSize.S);
        request.setWeightKg(new BigDecimal("2.0"));

        Zone pickupZone = Zone.builder().id(1L).name("Colombo Zone").district("Colombo")
                .latitude(6.9271).longitude(79.8612).build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(pickupZone));
        when(zoneRepository.findByDistrict("Unknown")).thenReturn(Optional.empty());

        assertThrows(com.swiftdrop.common.exception.NotFoundException.class,
                () -> pricingService.calculateQuote(request));
    }

    @Test
    void calculateQuote_throwsWhenRuleNotFound() {
        QuoteRequest request = new QuoteRequest();
        request.setPickupDistrict("Colombo");
        request.setDropoffDistrict("Kandy");
        request.setSize(ParcelSize.S);
        request.setWeightKg(new BigDecimal("2.0"));

        Zone pickupZone = Zone.builder().id(1L).name("Colombo Zone").district("Colombo")
                .latitude(6.9271).longitude(79.8612).build();
        Zone dropoffZone = Zone.builder().id(2L).name("Kandy Zone").district("Kandy")
                .latitude(7.2906).longitude(80.6337).build();
        when(zoneRepository.findByDistrict("Colombo")).thenReturn(Optional.of(pickupZone));
        when(zoneRepository.findByDistrict("Kandy")).thenReturn(Optional.of(dropoffZone));
        when(pricingRuleRepository.findByZoneId(1L)).thenReturn(Optional.empty());

        assertThrows(com.swiftdrop.common.exception.NotFoundException.class,
                () -> pricingService.calculateQuote(request));
    }
}
