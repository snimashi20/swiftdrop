package com.swiftdrop.notification.service;

/**
 * Someone a status change has to reach, with the contact details the channels need.
 *
 * <p>{@code email} and {@code phoneNumber} may be null or blank; only the channels
 * {@link NotificationPolicy} grants the role are ever attempted, and a channel whose contact detail
 * is missing is skipped rather than failed.
 */
public record NotificationRecipient(Long userId, String role, String email, String phoneNumber) {

    public static final String CUSTOMER = "CUSTOMER";
    public static final String MERCHANT = "MERCHANT";
    public static final String COURIER = "COURIER";
    public static final String DISPATCHER = "DISPATCHER";
    public static final String ADMIN = "ADMIN";

    /**
     * A role name in the one spelling the rest of this service compares against: bare and upper
     * case. Tolerates the {@code ROLE_} prefix that core-api has twice had to strip back out of the
     * users table, so a prefixed value cannot quietly fail every equals() check downstream.
     *
     * @return the normalised role, or CUSTOMER when there is nothing to go on, matching the default
     *         the feed already applies to a row with no role recorded
     */
    public static String role(String raw) {
        if (raw == null || raw.isBlank()) {
            return CUSTOMER;
        }
        String upper = raw.trim().toUpperCase(java.util.Locale.ROOT);
        return upper.startsWith("ROLE_") ? upper.substring("ROLE_".length()) : upper;
    }
}
