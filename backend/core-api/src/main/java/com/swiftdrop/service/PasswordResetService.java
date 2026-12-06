package com.swiftdrop.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.BadRequestException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.dto.auth.PasswordResetResponse;
import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class PasswordResetService {

    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(30);
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String mailHost;
    private final String mailUsername;
    private final String mailPassword;
    private final boolean smtpAuthEnabled;
    private final String mailFrom;
    private final String mailFromName;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, OtpChallenge> challenges = new ConcurrentHashMap<>();

    @Autowired
    public PasswordResetService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            @Value("${spring.mail.host:smtp.gmail.com}") String mailHost,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${spring.mail.properties.mail.smtp.auth:true}") boolean smtpAuthEnabled,
            @Value("${app.mail.from:}") String mailFrom,
            @Value("${app.mail.from-name:SwiftDrop}") String mailFromName) {
        this(
                userRepository,
                passwordEncoder,
                mailSender,
                mailHost,
                mailUsername,
                mailPassword,
                smtpAuthEnabled,
                mailFrom,
                mailFromName,
                Clock.systemUTC()
        );
    }

    PasswordResetService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            String mailHost,
            String mailUsername,
            String mailPassword,
            boolean smtpAuthEnabled,
            String mailFrom,
            String mailFromName,
            Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.mailHost = mailHost == null ? "" : mailHost.trim();
        this.mailUsername = mailUsername == null ? "" : mailUsername.trim();
        this.mailPassword = mailPassword == null ? "" : mailPassword.trim();
        this.smtpAuthEnabled = smtpAuthEnabled;
        this.mailFrom = mailFrom == null ? "" : mailFrom.trim();
        this.mailFromName = mailFromName == null ? "SwiftDrop" : mailFromName.trim();
        this.clock = clock;
    }

    @PostConstruct
    void logMailConfigurationStatus() {
        if (requiresSmtpCredentials() && !hasSmtpCredentials()) {
            log.warn(
                    "Gmail SMTP credentials are not configured (MAIL_USERNAME / MAIL_PASSWORD are empty). "
                            + "Set MAIL_USERNAME=<your-gmail>@gmail.com and MAIL_PASSWORD=<16-char Google App Password> "
                            + "in your .env or backend/core-api/src/main/resources/application.yml to send real password reset emails.");
        }
    }

    public PasswordResetResponse sendResetCode(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("No account found with this email address"));

        Instant now = clock.instant();
        OtpChallenge existing = challenges.get(email);
        if (existing != null && now.isBefore(existing.expiresAt) && !existing.used && now.isBefore(existing.resendAvailableAt)) {
            long remainingSeconds = Math.max(1, Duration.between(now, existing.resendAvailableAt).getSeconds());
            throw new BadRequestException("Please wait " + remainingSeconds + "s before requesting another code.");
        }

        String code = String.valueOf(100000 + secureRandom.nextInt(900000));
        sendVerificationEmail(user.getEmail(), user.getFullName(), code);

        OtpChallenge nextChallenge = new OtpChallenge(
                code,
                now.plus(CODE_TTL),
                now.plus(RESEND_COOLDOWN),
                MAX_ATTEMPTS
        );
        challenges.put(email, nextChallenge);

        return new PasswordResetResponse(
                true,
                "Verification code sent to " + user.getEmail(),
                user.getEmail(),
                CODE_TTL.toSeconds(),
                RESEND_COOLDOWN.toSeconds()
        );
    }

    public PasswordResetResponse verifyResetCode(String rawEmail, String rawCode) {
        String email = normalizeEmail(rawEmail);
        String code = rawCode == null ? "" : rawCode.trim();

        OtpChallenge challenge = challenges.get(email);
        validateChallenge(email, code, challenge, false);

        return new PasswordResetResponse(
                true,
                "Verification code verified.",
                email,
                CODE_TTL.toSeconds(),
                RESEND_COOLDOWN.toSeconds()
        );
    }

    @Transactional
    public PasswordResetResponse resetPassword(String rawEmail, String rawCode, String newPassword) {
        String email = normalizeEmail(rawEmail);
        String code = rawCode == null ? "" : rawCode.trim();

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("No account found with this email address"));

        OtpChallenge challenge = challenges.get(email);
        validateChallenge(email, code, challenge, true);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        challenges.remove(email, challenge);

        log.info("Password reset completed for user {}", email);
        return new PasswordResetResponse(true, "Your password has been reset successfully.");
    }

    private void validateChallenge(String email, String code, OtpChallenge challenge, boolean markUsedOnSuccess) {
        if (challenge == null) {
            throw new BadRequestException("No active verification code found. Please request a new code.");
        }

        Instant now = clock.instant();
        synchronized (challenge) {
            if (challenge.used) {
                challenges.remove(email, challenge);
                throw new BadRequestException("This verification code has already been used. Please request a new code.");
            }
            if (now.isAfter(challenge.expiresAt)) {
                challenges.remove(email, challenge);
                throw new BadRequestException("This verification code has expired. Please request a new code.");
            }
            boolean matches = MessageDigest.isEqual(
                    challenge.code.getBytes(StandardCharsets.UTF_8),
                    code.getBytes(StandardCharsets.UTF_8)
            );
            if (!matches) {
                challenge.attemptsRemaining -= 1;
                if (challenge.attemptsRemaining <= 0) {
                    challenges.remove(email, challenge);
                    throw new BadRequestException("Too many incorrect attempts. Please request a new verification code.");
                }
                throw new BadRequestException(
                        "Invalid verification code. "
                                + challenge.attemptsRemaining
                                + (challenge.attemptsRemaining == 1 ? " attempt" : " attempts")
                                + " remaining."
                );
            }
            if (markUsedOnSuccess) {
                challenge.used = true;
            }
        }
    }

    private void sendVerificationEmail(String toEmail, String fullName, String code) {
        if (requiresSmtpCredentials() && !hasSmtpCredentials()) {
            log.error(
                    "Cannot send password reset email to {}: MAIL_USERNAME or MAIL_PASSWORD is not set. "
                            + "Configure your Gmail address in MAIL_USERNAME and 16-character Google App Password in MAIL_PASSWORD.",
                    toEmail);
            throw new EmailDeliveryException(
                    "Email service is not configured. Set MAIL_USERNAME and MAIL_PASSWORD (Gmail App Password) on the backend.");
        }

        String fromAddress = !mailFrom.isBlank()
                ? mailFrom
                : (!mailUsername.isBlank() ? mailUsername : "no-reply@swiftdrop.lk");

        String greetingName = (fullName == null || fullName.isBlank()) ? "there" : escapeHtml(fullName.trim());
        String htmlBody = """
                <div style="font-family: Arial, sans-serif; color: #12252b; max-width: 520px; margin: 0 auto; padding: 24px;">
                  <h2 style="margin: 0 0 12px; color: #12252b;">Reset your SwiftDrop password</h2>
                  <p style="margin: 0 0 16px; line-height: 1.5;">Hi %s,</p>
                  <p style="margin: 0 0 16px; line-height: 1.5;">
                    Use the 6-digit verification code below to continue resetting your SwiftDrop account password:
                  </p>
                  <div style="margin: 20px 0; padding: 16px; border-radius: 12px; background-color: #f3f7f4; border: 1px solid #c9e8d5; text-align: center;">
                    <span style="font-size: 28px; font-weight: bold; letter-spacing: 8px; color: #12252b;">%s</span>
                  </div>
                  <p style="margin: 0 0 8px; font-size: 13px; color: #4b5e63;">
                    This code expires in <strong>10 minutes</strong>.
                  </p>
                  <p style="margin: 0; font-size: 13px; color: #4b5e63;">
                    If you didn't request a password reset, you can safely ignore this email.
                  </p>
                </div>
                """.formatted(greetingName, code);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            if (mailFromName.isBlank()) {
                helper.setFrom(fromAddress);
            } else {
                helper.setFrom(fromAddress, mailFromName);
            }
            helper.setTo(toEmail);
            helper.setSubject("SwiftDrop: Your password reset verification code");
            helper.setText(htmlBody, true);
            mailSender.send(message);
        } catch (MessagingException | UnsupportedEncodingException | MailException ex) {
            log.error("Failed to send password reset email to {}: {}", toEmail, ex.getMessage(), ex);
            throw new EmailDeliveryException(
                    "Unable to send verification email right now. Please verify mail server settings and try again.",
                    ex
            );
        }
    }

    private boolean requiresSmtpCredentials() {
        return smtpAuthEnabled || mailHost.toLowerCase(Locale.ROOT).contains("gmail");
    }

    private boolean hasSmtpCredentials() {
        return !mailUsername.isBlank() && !mailPassword.isBlank();
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static final class OtpChallenge {
        private final String code;
        private final Instant expiresAt;
        private final Instant resendAvailableAt;
        private int attemptsRemaining;
        private boolean used;

        private OtpChallenge(String code, Instant expiresAt, Instant resendAvailableAt, int attemptsRemaining) {
            this.code = code;
            this.expiresAt = expiresAt;
            this.resendAvailableAt = resendAvailableAt;
            this.attemptsRemaining = attemptsRemaining;
            this.used = false;
        }
    }

    public static class EmailDeliveryException extends RuntimeException {
        public EmailDeliveryException(String message) {
            super(message);
        }

        public EmailDeliveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

