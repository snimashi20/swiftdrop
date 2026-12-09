package com.swiftdrop.courier.dto;

import jakarta.validation.constraints.Size;

/** What the courier edits about their own vehicle; shown to customers on the tracking page. */
public record CourierVehicleDetailsRequest(
        @Size(max = 60) String vehicleModel,
        @Size(max = 30) String vehicleColor) {
}
