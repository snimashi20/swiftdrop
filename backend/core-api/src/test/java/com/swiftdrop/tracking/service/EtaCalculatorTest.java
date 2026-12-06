package com.swiftdrop.tracking.service;

import com.swiftdrop.parcel.domain.ParcelStatus;
import com.swiftdrop.tracking.dto.EtaResponse;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EtaCalculatorTest {

    private static final Instant CREATED = Instant.parse("2026-12-04T10:00:00Z");
    private static final EtaCalculator.Config CFG = EtaCalculator.Config.defaults();

    private static EtaResponse run(ParcelStatus status, boolean same,
                                   Map<ParcelStatus, Instant> reached, Instant now) {
        return EtaCalculator.calculate("SDTEST000001", status, CREATED, same, reached, now, CFG);
    }

    @Test
    void newSameDistrictParcelHasWindowAndLatestByAndIsOnTime() {
        EtaResponse r = run(ParcelStatus.CREATED, true, new EnumMap<>(ParcelStatus.class), CREATED);

        assertFalse(r.delayed());
        // planned delivery = created + 4h = 14:00, window +/- 30 min, latest = 14:00 + 2h
        assertEquals(Instant.parse("2026-12-04T13:30:00Z"), r.windowFrom());
        assertEquals(Instant.parse("2026-12-04T14:30:00Z"), r.windowTo());
        assertEquals(Instant.parse("2026-12-04T16:00:00Z"), r.latestDeliveryBy());
        assertEquals(CREATED, r.steps().get(0).actualAt());
        assertNull(r.steps().get(0).expectedAt());
        assertNotNull(r.steps().get(1).expectedAt());
    }

    @Test
    void interDistrictUsesTheLongerPlan() {
        EtaResponse r = run(ParcelStatus.CREATED, false, new EnumMap<>(ParcelStatus.class), CREATED);
        // created + 24h, window +/- 2h
        assertEquals(Instant.parse("2026-12-05T08:00:00Z"), r.windowFrom());
        assertEquals(Instant.parse("2026-12-05T12:00:00Z"), r.windowTo());
    }

    @Test
    void lateStepShiftsTheRestAndFlagsDelay() {
        Map<ParcelStatus, Instant> reached = new EnumMap<>(ParcelStatus.class);
        // planned pickup is 10:36; it actually happened at 12:36 (2h late)
        reached.put(ParcelStatus.PICKED_UP, Instant.parse("2026-12-04T12:36:00Z"));
        EtaResponse r = run(ParcelStatus.PICKED_UP, true, reached, Instant.parse("2026-12-04T12:40:00Z"));

        assertTrue(r.delayed());
        assertEquals(120, r.delayMinutes());
        // delivery moves from 14:00 to 16:00, window 15:30 - 16:30
        assertEquals(Instant.parse("2026-12-04T15:30:00Z"), r.windowFrom());
        assertEquals(Instant.parse("2026-12-04T16:30:00Z"), r.windowTo());
        // the promise can never be earlier than the end of the window
        assertEquals(Instant.parse("2026-12-04T16:30:00Z"), r.latestDeliveryBy());
    }

    @Test
    void overdueEstimateIsPushedPastNowNeverIntoThePast() {
        Instant now = CREATED.plus(Duration.ofHours(10)); // far past the same-district plan
        EtaResponse r = run(ParcelStatus.IN_TRANSIT, true, new EnumMap<>(ParcelStatus.class), now);

        assertTrue(r.delayed());
        assertFalse(r.windowTo().isBefore(now));
        assertFalse(r.windowFrom().isBefore(now));
        for (EtaResponse.Step s : r.steps()) {
            if (s.expectedAt() != null) {
                assertTrue(s.expectedAt().isAfter(now));
            }
        }
    }

    @Test
    void deliveredParcelHasNoEstimate() {
        Map<ParcelStatus, Instant> reached = new EnumMap<>(ParcelStatus.class);
        reached.put(ParcelStatus.DELIVERED, Instant.parse("2026-12-04T13:50:00Z"));
        EtaResponse r = run(ParcelStatus.DELIVERED, true, reached, Instant.parse("2026-12-04T15:00:00Z"));

        assertNull(r.windowFrom());
        assertNull(r.latestDeliveryBy());
        assertFalse(r.delayed());
        assertEquals(Instant.parse("2026-12-04T13:50:00Z"), r.steps().get(4).actualAt());
    }

    @Test
    void cancelledParcelHasNoEstimate() {
        EtaResponse r = run(ParcelStatus.CANCELLED, true, new EnumMap<>(ParcelStatus.class), CREATED);
        assertNull(r.windowTo());
        assertFalse(r.delayed());
    }
}
