package com.swiftdrop.tracking.dto;

import com.swiftdrop.parcel.domain.ParcelStatus;

import java.time.Instant;
import java.util.List;

/**
 * Public delivery estimate for one parcel. Times only: no personal data.
 * Estimates are recalculated on every request, so a late parcel updates itself.
 */
public record EtaResponse(
        String trackingNumber,
        ParcelStatus status,
        boolean sameDistrict,
        Instant windowFrom,        // start of "arriving between", null once finished
        Instant windowTo,          // end of "arriving between", null once finished
        Instant latestDeliveryBy,  // the promise: delivered no later than this, null once finished
        boolean delayed,           // running behind the original plan
        long delayMinutes,         // how far behind (0 when on time)
        List<Step> steps) {

    /** One step of the happy path. actualAt is set once reached; expectedAt only while still ahead. */
    public record Step(ParcelStatus status, Instant expectedAt, Instant actualAt) {}
}
