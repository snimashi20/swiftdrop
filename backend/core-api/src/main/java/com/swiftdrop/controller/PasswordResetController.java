package com.swiftdrop.controller;

import com.swiftdrop.common.dto.ErrorResponse;
import com.swiftdrop.dto.auth.ForgotPasswordRequest;
import com.swiftdrop.dto.auth.PasswordResetResponse;
import com.swiftdrop.dto.auth.ResetPasswordRequest;
import com.swiftdrop.dto.auth.VerifyResetCodeRequest;
import com.swiftdrop.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    @PostMapping("/forgot-password")
    public ResponseEntity<PasswordResetResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(passwordResetService.sendResetCode(request.email()));
    }

    @PostMapping("/verify-reset-code")
    public ResponseEntity<PasswordResetResponse> verifyResetCode(@Valid @RequestBody VerifyResetCodeRequest request) {
        return ResponseEntity.ok(passwordResetService.verifyResetCode(request.email(), request.code()));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<PasswordResetResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(
                passwordResetService.resetPassword(request.email(), request.code(), request.newPassword())
        );
    }

    @ExceptionHandler(PasswordResetService.EmailDeliveryException.class)
    public ResponseEntity<ErrorResponse> handleEmailDeliveryError(
            PasswordResetService.EmailDeliveryException ex,
            HttpServletRequest request) {
        ErrorResponse body = new ErrorResponse(
                Instant.now(),
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                "EMAIL_DELIVERY_ERROR",
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}

