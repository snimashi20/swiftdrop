package com.swiftdrop.tracking.service;

import com.swiftdrop.parcel.domain.ParcelStatus;
import com.swiftdrop.tracking.dto.EtaResponse;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pure time maths for delivery estimates (no Spring, no database), so it is easy to test.
 *
 * Plan: the parcel is delivered {@code target} hours after booking (short for same-district,
 * long for inter-district). Pickup, transit and out-for-delivery are fixed fractions of that.
 * If a step happened late, later steps move by the same amount. Steps that are overdue are
 * pushed to "just after now", so the page never shows an estimate in the past.
 */
public final class EtaCalculator {

    /** Hours are used for both the plan and the promise buffer. */
    public record Config(int sameDistrictHours, int interDistrictHours,
                         int sameBufferHours, int interBufferHours) {
        public static Config defaults() {
            return new Config(4, 24, 2, 12);
        }
    }

    static final List<ParcelStatus> MAIN_STEPS = List.of(
            ParcelStatus.CREATED, ParcelStatus.PICKED_UP, ParcelStatus.IN_TRANSIT,
            ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.DELIVERED);

    // Share of the total delivery time at which each step is planned.
    private static final double[] FRACTION = {0.0, 0.15, 0.40, 0.75, 1.0};
    private static final Duration MIN_GAP = Duration.ofMinutes(15);
    private static final Duration LATE_TOLERANCE = Duration.ofMinutes(15);

    private EtaCalculator() {}

    /**
     * @param firstReached the first time each status was reached (from status history)
     */
    public static EtaResponse calculate(String trackingNumber, ParcelStatus status, Instant createdAt,
                                        boolean sameDistrict, Map<ParcelStatus, Instant> firstReached,
                                        Instant now, Config config) {
        Duration target = Duration.ofHours(sameDistrict ? config.sameDistrictHours() : config.interDistrictHours());
        Duration buffer = Duration.ofHours(sameDistrict ? config.sameBufferHours() : config.interBufferHours());
        Duration pad = sameDistrict ? Duration.ofMinutes(30) : Duration.ofHours(2);

        int n = MAIN_STEPS.size();
        Instant[] planned = new Instant[n];
        for (int i = 0; i < n; i++) {
            planned[i] = createdAt.plusMillis((long) (target.toMillis() * FRACTION[i]));
        }

        boolean finished = status == ParcelStatus.DELIVERED
                || status == ParcelStatus.FAILED || status == ParcelStatus.CANCELLED;

        // The parcel is a CREATED step from the moment it is booked, even if history is empty.
        Instant[] actual = new Instant[n];
        for (int i = 0; i < n; i++) {
            actual[i] = firstReached.get(MAIN_STEPS.get(i));
        }
        if (actual[0] == null) {
            actual[0] = createdAt;
        }
        int lastReached = 0;
        for (int i = 0; i < n; i++) {
            if (actual[i] != null) {
                lastReached = i;
            }
        }

        // Expected times for steps still ahead.
        Instant[] expected = new Instant[n];
        Duration shift = Duration.ZERO;
        if (actual[lastReached].isAfter(planned[lastReached])) {
            shift = Duration.between(planned[lastReached], actual[lastReached]);
        }
        Instant previous = actual[lastReached];
        int ahead = 0;
        for (int i = lastReached + 1; i < n; i++) {
            ahead++;
            Instant candidate = planned[i].plus(shift);
            Instant earliest = previous.plus(MIN_GAP);
            if (candidate.isBefore(earliest)) {
                candidate = earliest;
            }
            Instant overdueFloor = now.plus(MIN_GAP.multipliedBy(ahead));
            if (candidate.isBefore(overdueFloor)) {
                candidate = overdueFloor;
            }
            expected[i] = candidate;
            previous = candidate;
        }

        List<EtaResponse.Step> steps = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Instant exp = (actual[i] == null && !finished) ? expected[i] : null;
            steps.add(new EtaResponse.Step(MAIN_STEPS.get(i), exp, actual[i]));
        }

        if (finished) {
            return new EtaResponse(trackingNumber, status, sameDistrict,
                    null, null, null, false, 0, steps);
        }

        Instant deliveredAt = expected[n - 1];
        Duration lateBy = Duration.between(planned[n - 1], deliveredAt);
        boolean delayed = lateBy.compareTo(LATE_TOLERANCE) > 0;
        long delayMinutes = delayed ? lateBy.toMinutes() : 0;

        Instant from = deliveredAt.minus(pad);
        if (from.isBefore(now)) {
            from = now;
        }
        Instant to = deliveredAt.plus(pad);
        Instant latest = planned[n - 1].plus(buffer);
        if (latest.isBefore(to)) {
            latest = to; // never promise earlier than the end of the arrival window
        }

        return new EtaResponse(trackingNumber, status, sameDistrict,
                from, to, latest, delayed, delayMinutes, steps);
    }
}
