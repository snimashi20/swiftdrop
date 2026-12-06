package com.swiftdrop.tracking.service;

import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.parcel.domain.Address;
import com.swiftdrop.parcel.domain.Parcel;
import com.swiftdrop.parcel.domain.ParcelStatus;
import com.swiftdrop.parcel.repository.ParcelRepository;
import com.swiftdrop.tracking.domain.StatusHistory;
import com.swiftdrop.tracking.dto.EtaResponse;
import com.swiftdrop.tracking.repository.StatusHistoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Loads a parcel and works out its delivery estimate. The hours can be changed in
 * application.yml (swiftdrop.eta.*); the defaults need no configuration.
 */
@Service
public class EtaService {

    private static final Pattern TRACKING_NUMBER = Pattern.compile("^SD[A-Z0-9]{10}$");
    private static final String NOT_FOUND = "Tracking number not found";

    private final ParcelRepository parcelRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final EtaCalculator.Config config;

    public EtaService(ParcelRepository parcelRepository,
                      StatusHistoryRepository statusHistoryRepository,
                      @Value("${swiftdrop.eta.same-district-hours:4}") int sameDistrictHours,
                      @Value("${swiftdrop.eta.inter-district-hours:24}") int interDistrictHours,
                      @Value("${swiftdrop.eta.same-district-buffer-hours:2}") int sameBufferHours,
                      @Value("${swiftdrop.eta.inter-district-buffer-hours:12}") int interBufferHours) {
        this.parcelRepository = parcelRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.config = new EtaCalculator.Config(
                sameDistrictHours, interDistrictHours, sameBufferHours, interBufferHours);
    }

    @Transactional(readOnly = true)
    public EtaResponse getByTrackingNumber(String trackingNumber) {
        String normalized = trackingNumber == null ? "" : trackingNumber.trim().toUpperCase(Locale.ROOT);
        if (!TRACKING_NUMBER.matcher(normalized).matches()) {
            throw new NotFoundException(NOT_FOUND);
        }
        Parcel parcel = parcelRepository.findByTrackingNumber(normalized)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));

        // History is oldest first, so putIfAbsent keeps the FIRST time each status was reached.
        Map<ParcelStatus, Instant> firstReached = new EnumMap<>(ParcelStatus.class);
        for (StatusHistory h : statusHistoryRepository.findByParcelIdOrderByChangedAtAsc(parcel.getId())) {
            firstReached.putIfAbsent(h.getNewStatus(), h.getChangedAt());
        }

        return EtaCalculator.calculate(
                parcel.getTrackingNumber(),
                parcel.getStatus(),
                parcel.getCreatedAt(),
                sameDistrict(parcel.getPickup(), parcel.getDropoff()),
                firstReached,
                Instant.now(),
                config);
    }

    private static boolean sameDistrict(Address pickup, Address dropoff) {
        return pickup != null && dropoff != null
                && pickup.getDistrict() != null
                && pickup.getDistrict().equalsIgnoreCase(dropoff.getDistrict());
    }
}
