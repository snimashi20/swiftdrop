package com.swiftdrop.dto.auth;

public record PasswordResetResponse(
        boolean success,
        String message,
        String email,
        long expiresInSeconds,
        long resendCooldownSeconds
) {
    public PasswordResetResponse(boolean success, String message) {
        this(success, message, null, 0, 0);
    }
}

