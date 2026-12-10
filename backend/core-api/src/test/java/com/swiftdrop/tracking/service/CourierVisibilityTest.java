package com.swiftdrop.tracking.service;

import com.swiftdrop.parcel.domain.ParcelStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourierVisibilityTest {

    @Test
    void everyStatusHasExactlyOneOfActiveFinishedOrHidden() {
        for (ParcelStatus status : ParcelStatus.values()) {
            boolean active = CourierVisibility.isActive(status);
            boolean finished = CourierVisibility.isFinished(status);
            assertFalse(active && finished, status + " cannot be both active and finished");
            if (status == ParcelStatus.CANCELLED) {
                assertFalse(active || finished);
            } else {
                assertTrue(active || finished, status + " must be active or finished");
            }
        }
    }

    @Test
    void callingIsAllowedOnlyWhileActive() {
        for (ParcelStatus status : ParcelStatus.values()) {
            assertEquals(CourierVisibility.isActive(status), CourierVisibility.canCall(status));
        }
        assertFalse(CourierVisibility.canCall(ParcelStatus.DELIVERED));
        assertFalse(CourierVisibility.canCall(ParcelStatus.FAILED));
        assertFalse(CourierVisibility.canCall(ParcelStatus.CANCELLED));
    }
}
