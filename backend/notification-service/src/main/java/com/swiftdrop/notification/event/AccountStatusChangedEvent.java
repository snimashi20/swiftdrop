package com.swiftdrop.notification.event;

import java.time.Instant;
import java.util.UUID;

/**
 * A merchant or courier account reached a point in its lifecycle worth an e-mail.
 *
 * <p>Must stay field-for-field identical to {@code com.swiftdrop.common.event}'s copy in core-api,
 * which publishes it. Jackson maps it by component name, so a component added on one side only
 * fails every message in flight.
 *
 * <p>The applicant's address travels on the event rather than being looked up here: a rejected
 * courier is left disabled, so a lookup filtered on enabled accounts would find nobody to tell.
 */
public record AccountStatusChangedEvent(
        UUID eventId,
        Long userId,
        String accountRole,
        String changeType,
        String displayName,
        String email,
        String reason,
        Instant occurredAt
) {
}
