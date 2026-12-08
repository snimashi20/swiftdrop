package com.swiftdrop.auth.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The storage contract for {@code users.role}: the column holds the bare role name and the
 * {@code ROLE_} prefix belongs only to Spring Security authorities.
 *
 * <p>These are regression tests. Google sign-in used to persist {@code "ROLE_CUSTOMER"} while local
 * registration persisted {@code "CUSTOMER"}, and because authorities are built by prepending
 * {@code ROLE_}, the prefixed row produced {@code "ROLE_ROLE_CUSTOMER"} - an authority that matches
 * no {@code hasRole} check, which locked customers who signed in with Gmail out of their own
 * parcels.
 */
class RoleStorageTest {

    @Test
    @DisplayName("A role is stored bare, whichever spelling it arrives in")
    void storesTheBareName() {
        assertEquals("CUSTOMER", Role.storageName("CUSTOMER"));
        assertEquals("CUSTOMER", Role.storageName("ROLE_CUSTOMER"));
        assertEquals("CUSTOMER", Role.storageName("role_customer"));
        assertEquals("MERCHANT", Role.storageName("merchant"));
        assertEquals("COURIER", Role.storageName(Role.COURIER));
        assertEquals("ADMIN", Role.storageName(Role.ADMIN));
        assertEquals("DISPATCHER", Role.storageName(Role.DISPATCHER));
    }

    @Test
    @DisplayName("An unknown or missing role falls back to the given default, also stored bare")
    void fallsBackToTheDefault() {
        assertEquals("CUSTOMER", Role.storageName(null));
        assertEquals("CUSTOMER", Role.storageName(""));
        assertEquals("CUSTOMER", Role.storageName("not-a-role"));
        assertEquals("DISPATCHER", Role.storageName("nonsense", Role.DISPATCHER));
    }

    @Test
    @DisplayName("Prepending ROLE_ to a stored name yields the authority exactly once")
    void authorityIsNotDoubled() {
        assertEquals("ROLE_CUSTOMER", "ROLE_" + Role.storageName("ROLE_CUSTOMER"));
        assertEquals("ROLE_ADMIN", "ROLE_" + Role.strip("ROLE_ADMIN"));
        assertEquals("ROLE_ADMIN", "ROLE_" + Role.strip("ADMIN"));
    }

    @Test
    @DisplayName("strip leaves an unknown name alone rather than defaulting it")
    void stripDoesNotValidate() {
        assertEquals("SOMETHING_ELSE", Role.strip("role_something_else"));
        assertNull(Role.strip(null));
    }
}
