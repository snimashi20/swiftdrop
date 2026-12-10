package com.swiftdrop.common.event;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Raises account lifecycle events. One place so that every call site spells the event the same
 * way and nobody has to remember to generate an event id.
 *
 * <p>These are Spring application events, not AMQP sends: {@link AccountEventPublisher} forwards
 * them to the broker after the surrounding transaction commits, so a rolled-back approval never
 * sends an e-mail saying it succeeded.
 */
@Component
@RequiredArgsConstructor
public class AccountNotifications {

    public static final String MERCHANT = "MERCHANT";
    public static final String COURIER = "COURIER";

    private final ApplicationEventPublisher events;

    /** Their application is in and waiting for review. Also what alerts the admins. */
    public void registrationReceived(Long userId, String role, String displayName, String email) {
        raise(userId, role, AccountChangeType.REGISTRATION_RECEIVED, displayName, email, null);
    }

    public void approved(Long userId, String role, String displayName, String email) {
        raise(userId, role, AccountChangeType.APPROVED, displayName, email, null);
    }

    /** @param reason shown to the applicant, so it must be the reason the admin typed. */
    public void rejected(Long userId, String role, String displayName, String email, String reason) {
        raise(userId, role, AccountChangeType.REJECTED, displayName, email, reason);
    }

    public void deactivated(Long userId, String role, String displayName, String email) {
        raise(userId, role, AccountChangeType.DEACTIVATED, displayName, email, null);
    }

    public void reactivated(Long userId, String role, String displayName, String email) {
        raise(userId, role, AccountChangeType.REACTIVATED, displayName, email, null);
    }

    /**
     * Skips silently when there is no address to write to. An account with no e-mail on file is
     * not an error worth failing an admin's approval over, and the in-app notification still
     * stands.
     */
    private void raise(Long userId, String role, AccountChangeType changeType,
                       String displayName, String email, String reason) {
        if (userId == null || email == null || email.isBlank()) {
            return;
        }
        events.publishEvent(new AccountStatusChangedEvent(
                UUID.randomUUID(), userId, role, changeType.name(), displayName, email.trim(),
                reason, Instant.now()));
    }
}
