package com.swiftdrop.auth.domain;

import java.util.Set;

public enum Role {
    ROLE_CUSTOMER,
    ROLE_MERCHANT,
    ROLE_COURIER,
    ROLE_DISPATCHER,
    ROLE_ADMIN;

    public static final String CUSTOMER = "ROLE_CUSTOMER";
    public static final String MERCHANT = "ROLE_MERCHANT";
    public static final String COURIER = "ROLE_COURIER";
    public static final String DISPATCHER = "ROLE_DISPATCHER";
    public static final String ADMIN = "ROLE_ADMIN";

    private static final Set<Role> SELF_REGISTERABLE = Set.of(
            ROLE_CUSTOMER,
            ROLE_MERCHANT,
            ROLE_COURIER
    );

    private static final Set<Role> APPROVAL_REQUIRED = Set.of(
            ROLE_MERCHANT,
            ROLE_COURIER
    );

    /**
     * Resolves a role string (e.g. "CUSTOMER", "ROLE_CUSTOMER", "merchant") to a Role enum.
     * Returns null if unparseable.
     */
    public static Role fromString(String roleStr) {
        if (roleStr == null || roleStr.isBlank()) {
            return null;
        }
        String clean = roleStr.trim().toUpperCase();
        if (!clean.startsWith("ROLE_")) {
            clean = "ROLE_" + clean;
        }
        try {
            return Role.valueOf(clean);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * The form a role is stored in: the enum name without the {@code ROLE_} prefix, e.g.
     * {@code "CUSTOMER"}.
     *
     * <p>The {@code users.role} column holds the bare name - that is the column default and what
     * {@code V202611131000__strip_role_prefix} converted every existing row to. The prefix belongs
     * only to Spring Security authorities, which are built by prepending {@code ROLE_} on read, so a
     * stored {@code "ROLE_CUSTOMER"} becomes the authority {@code "ROLE_ROLE_CUSTOMER"} and every
     * {@code hasRole('CUSTOMER')} check on that account fails. Persist through this method so the
     * two conventions cannot drift again.
     *
     * @return the bare role name, or the stripped default if {@code roleStr} names no known role
     */
    public static String storageName(String roleStr, String defaultRole) {
        Role role = fromString(roleStr);
        return role == null ? strip(defaultRole) : strip(role.name());
    }

    /** The bare role name, falling back to {@code CUSTOMER}. */
    public static String storageName(String roleStr) {
        return storageName(roleStr, CUSTOMER);
    }

    /** Drops a leading {@code ROLE_} and upper-cases, without checking the name is known. */
    public static String strip(String roleStr) {
        if (roleStr == null) {
            return null;
        }
        String clean = roleStr.trim().toUpperCase();
        return clean.startsWith("ROLE_") ? clean.substring("ROLE_".length()) : clean;
    }

    /**
     * Checks if the given role is allowed for self-registration (CUSTOMER, MERCHANT, COURIER).
     */
    public static boolean isSelfRegisterable(String roleStr) {
        Role role = fromString(roleStr);
        return role != null && SELF_REGISTERABLE.contains(role);
    }

    /**
     * Checks if the given role requires administrator approval (MERCHANT, COURIER).
     */
    public static boolean requiresApproval(String roleStr) {
        Role role = fromString(roleStr);
        return role != null && APPROVAL_REQUIRED.contains(role);
    }

    /**
     * Checks if the given role requires administrator approval.
     */
    public static boolean requiresApproval(Role role) {
        return role != null && APPROVAL_REQUIRED.contains(role);
    }

    /**
     * Normalizes a requested role string to its enum name if self-registerable,
     * otherwise returns the provided default role.
     */
    public static String normalizeOrDefault(String roleStr, String defaultRole) {
        Role role = fromString(roleStr);
        if (role != null && SELF_REGISTERABLE.contains(role)) {
            return role.name();
        }
        return defaultRole;
    }
}

