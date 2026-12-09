package com.swiftdrop.tracking.service;

import com.swiftdrop.parcel.domain.ParcelStatus;

/** Which courier details may be shown for which parcel status. One place, easy to test. */
final class CourierVisibility {

    private CourierVisibility() {
    }

    /** Full card: the parcel is still with, or about to be collected by, the courier. */
    static boolean isActive(ParcelStatus status) {
        return status == ParcelStatus.CREATED
                || status == ParcelStatus.PICKED_UP
                || status == ParcelStatus.IN_TRANSIT
                || status == ParcelStatus.OUT_FOR_DELIVERY;
    }

    /** Only a name ("Delivered by Kasun P."): the delivery is over. */
    static boolean isFinished(ParcelStatus status) {
        return status == ParcelStatus.DELIVERED || status == ParcelStatus.FAILED;
    }

    /** The owner may call the courier only while the parcel is active. */
    static boolean canCall(ParcelStatus status) {
        return isActive(status);
    }
}
