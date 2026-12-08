package com.swiftdrop.tracking.dto;

import com.swiftdrop.parcel.domain.ParcelStatus;

import java.time.Instant;
import java.util.List;

/**
 * Public tracking view: status, timeline and the assigned courier's safe details.
 * Personal data stays hidden. courier is null when no courier is assigned (the page then says
 * "Courier isn't assigned yet") and for a cancelled parcel.
 */
public record TrackingResponse(
        String trackingNumber,
        ParcelStatus status,
        String receiverName,   // short form, e.g. "N. Perera"
        String pickupCity,     // city only
        String dropoffCity,    // city only
        List<Entry> timeline,
        CourierPublicInfo courier) {

    public record Entry(ParcelStatus status, Instant changedAt) {}
}
