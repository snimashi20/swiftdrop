package com.swiftdrop.tracking.dto;

import com.swiftdrop.dispatch.domain.VehicleType;

/**
 * Courier details for the customer who owns the parcel (GET /api/v1/parcels/{trackingNumber}/courier).
 * The only response that carries the courier's phone number. phone is null and canCall is false
 * once the parcel is finished.
 */
public record OwnerCourierResponse(
        String displayName,
        String photoUrl,
        VehicleType vehicleType,
        String vehicleModel,
        String vehicleColor,
        String plateNumber,   // full plate, the owner needs it to recognise the vehicle
        String phone,         // null when canCall is false
        boolean canCall) {
}
