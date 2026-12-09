package com.swiftdrop.auth.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceAdditionalTest {

    private static final String SECRET = "swiftdrop-dev-secret-key-change-me-in-production-min-32-chars!!";
    private static final String OTHER_SECRET = "another-completely-different-secret-key-at-least-32-bytes!!";

    @Test
    void generateTokenDefaultsNullStatusToActive() {
        JwtService jwtService = new JwtService(SECRET, 60_000L);

        String token = jwtService.generateToken(5L, "user@swiftdrop.lk", "User Name", "ROLE_CUSTOMER", null);
        Claims claims = jwtService.extractClaims(token);

        assertThat(claims.get("status", String.class)).isEqualTo("ACTIVE");
        assertThat(claims.get("fullName", String.class)).isEqualTo("User Name");
    }

    @Test
    void generateTokenUsesExplicitStatusWhenProvided() {
        JwtService jwtService = new JwtService(SECRET, 60_000L);

        String token = jwtService.generateToken(5L, "user@swiftdrop.lk", "User Name", "ROLE_MERCHANT", "PENDING_APPROVAL");
        Claims claims = jwtService.extractClaims(token);

        assertThat(claims.get("status", String.class)).isEqualTo("PENDING_APPROVAL");
    }

    @Test
    void validateTokenReturnsFalseForExpiredNullBlankOrWrongKeyTokens() {
        JwtService expiredJwtService = new JwtService(SECRET, -5_000L);
        JwtService validJwtService = new JwtService(SECRET, 60_000L);
        JwtService otherKeyJwtService = new JwtService(OTHER_SECRET, 60_000L);

        String expiredToken = expiredJwtService.generateToken(1L, "a@b.com", "A", "CUSTOMER");
        String wrongKeyToken = otherKeyJwtService.generateToken(1L, "a@b.com", "A", "CUSTOMER");

        assertThat(validJwtService.validateToken(expiredToken)).isFalse();
        assertThat(validJwtService.validateToken(wrongKeyToken)).isFalse();
        assertThat(validJwtService.validateToken(null)).isFalse();
        assertThat(validJwtService.validateToken("")).isFalse();
        assertThat(validJwtService.validateToken("   ")).isFalse();
    }
}

