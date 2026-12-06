package com.swiftdrop.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.BadRequestException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.dto.auth.PasswordResetResponse;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JavaMailSender mailSender;

    private AtomicReference<Instant> currentInstant;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        currentInstant = new AtomicReference<>(Instant.parse("2026-12-06T07:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return currentInstant.get();
            }
        };

        service = new PasswordResetService(
                userRepository,
                passwordEncoder,
                mailSender,
                "smtp.gmail.com",
                "sender@gmail.com",
                "app-password-16ch",
                true,
                "sender@gmail.com",
                "SwiftDrop",
                mutableClock
        );

        lenient().when(mailSender.createMimeMessage())
                .thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void sendResetCode_throwsNotFoundWhenUserDoesNotExist() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendResetCode("missing@example.com"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("No account found with this email address");

        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendResetCode_verifyCode_andResetPasswordUpdatesHashAndInvalidatesOtp() throws Exception {
        User user = User.builder()
                .id(42L)
                .email("alex@example.com")
                .fullName("Alex Morgan")
                .passwordHash("old-bcrypt-hash")
                .build();

        when(userRepository.findByEmailIgnoreCase("alex@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("NewPassword123")).thenReturn("new-bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PasswordResetResponse sent = service.sendResetCode("  Alex@Example.com ");
        assertThat(sent.success()).isTrue();
        assertThat(sent.email()).isEqualTo("alex@example.com");

        ArgumentCaptor<MimeMessage> mimeCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(mimeCaptor.capture());
        String emailHtml = String.valueOf(mimeCaptor.getValue().getContent());
        String code = extractSixDigitCode(emailHtml);

        // Wrong code fails cleanly
        assertThatThrownBy(() -> service.verifyResetCode("alex@example.com", "000000"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid verification code");

        // Correct code verifies cleanly
        PasswordResetResponse verified = service.verifyResetCode("alex@example.com", code);
        assertThat(verified.success()).isTrue();

        // Reset password updates user's password hash in DB
        PasswordResetResponse reset = service.resetPassword("alex@example.com", code, "NewPassword123");
        assertThat(reset.success()).isTrue();
        assertThat(user.getPasswordHash()).isEqualTo("new-bcrypt-hash");
        verify(userRepository).save(user);

        // Reusing the same OTP is rejected
        assertThatThrownBy(() -> service.resetPassword("alex@example.com", code, "AnotherPass123"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("No active verification code found");
    }

    @Test
    void verifyResetCode_rejectsExpiredCodeAfterTenMinutes() throws Exception {
        User user = User.builder()
                .id(43L)
                .email("timed@example.com")
                .fullName("Timed User")
                .build();

        when(userRepository.findByEmailIgnoreCase("timed@example.com")).thenReturn(Optional.of(user));
        service.sendResetCode("timed@example.com");

        ArgumentCaptor<MimeMessage> mimeCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(mimeCaptor.capture());
        String code = extractSixDigitCode(String.valueOf(mimeCaptor.getValue().getContent()));

        currentInstant.set(currentInstant.get().plusSeconds(601));

        assertThatThrownBy(() -> service.verifyResetCode("timed@example.com", code))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void sendResetCode_throwsClearErrorWhenGmailCredentialsAreMissing() {
        PasswordResetService unconfiguredService = new PasswordResetService(
                userRepository,
                passwordEncoder,
                mailSender,
                "smtp.gmail.com",
                "",
                "",
                true,
                "",
                "SwiftDrop",
                Clock.systemUTC()
        );
        User user = User.builder().id(44L).email("alex@example.com").fullName("Alex").build();
        when(userRepository.findByEmailIgnoreCase("alex@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> unconfiguredService.sendResetCode("alex@example.com"))
                .isInstanceOf(PasswordResetService.EmailDeliveryException.class)
                .hasMessageContaining("MAIL_USERNAME");
    }

    private static String extractSixDigitCode(String content) {
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(content);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}

