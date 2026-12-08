package com.swiftdrop.tracking.dto;

import com.swiftdrop.dispatch.domain.VehicleType;

/**
 * Courier details on the public tracking page. No phone number, no surname, no full plate.
 * For a finished parcel (DELIVERED / FAILED) only displayName is filled.
 */
public record CourierPublicInfo(
        String displayName,     // e.g. "Kasun P."
        String photoUrl,        // null -> the page shows a default avatar
        VehicleType vehicleType,
        String vehicleModel,    // e.g. "Honda CB125", may be null
        String vehicleColor,    // e.g. "Red", may be null
        String plateMasked,     // e.g. "BCD-48••"
        boolean active) {       // true while the parcel is with the courier, false when finished
}
