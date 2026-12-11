package com.swiftdrop.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * A merchant or courier account reached a point in its lifecycle that the person behind it has to
 * be told about by e-mail: they applied, or an admin decided, or their account was switched off.
 *
 * <p>Must stay field-for-field identical to the copy in notification-service, which deserializes
 * it off the queue. Adding a component here without adding it there breaks every message in
 * flight.
 *
 * <p>The applicant's own address travels on the event rather than being looked up by the consumer.
 * Two reasons, both of them bugs avoided: a rejected courier is left {@code enabled = false}, so
 * any lookup that filters on enabled accounts would find nobody to tell, and the decision e-mail
 * should go to the address that was on file when the decision was made rather than whatever the
 * row says by the time the consumer gets to it.
 *
 * @param eventId     unique per event, so redelivery can be made idempotent
 * @param userId      the account this is about; the applicant, never the admin who acted
 * @param accountRole MERCHANT or COURIER
 * @param changeType  one of {@link AccountChangeType}'s names
 * @param displayName the business name, or the rider's full name
 * @param email       the applicant's address at the moment the event was raised
 * @param reason      why the application was rejected; null for every other change
 * @param occurredAt  when it happened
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
