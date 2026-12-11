package com.swiftdrop.common.event;

/**
 * The account lifecycle points that are worth an e-mail.
 *
 * <p>Travels as a string on {@link AccountStatusChangedEvent} rather than as an enum, so that
 * notification-service does not have to depend on core-api and a value added here does not break
 * a consumer that has not been redeployed yet.
 */
public enum AccountChangeType {

    /** The application was submitted and is waiting for an admin to review it. */
    REGISTRATION_RECEIVED,

    /** An admin approved the application; the account is now usable. */
    APPROVED,

    /** An admin rejected the application, with a reason. */
    REJECTED,

    /** An existing account was switched off, so the holder can no longer sign in or work. */
    DEACTIVATED,

    /** A previously deactivated account was switched back on. */
    REACTIVATED
}
