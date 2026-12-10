package com.swiftdrop.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.BadRequestException;
import com.swiftdrop.common.exception.NotFoundException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceAdditionalTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JavaMailSender mailSender;

    private AtomicReference<Instant> currentInstant;
    private Clock testClock;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        currentInstant = new AtomicReference<>(Instant.parse("2026-12-06T08:00:00Z"));
        testClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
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
                "app-pass",
                true,
                "",
                "",
                testClock
        );

        lenient().when(mailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void enforcesResendCooldownAndAllowsResendAfterCooldownExpires() {
        User user = User.builder().id(1L).email("user@example.com").fullName("<b>Alex & Co</b>").build();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        service.sendResetCode("user@example.com");

        assertThatThrownBy(() -> service.sendResetCode("user@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Please wait");

        currentInstant.set(currentInstant.get().plusSeconds(31));
        service.sendResetCode("user@example.com");

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, org.mockito.Mockito.times(2)).send(captor.capture());
        assertThat(captor.getValue()).isNotNull();
    }

    @Test
    void locksOutAfterFiveIncorrectVerificationAttempts() {
        User user = User.builder().id(2L).email("lock@example.com").fullName(null).build();
        when(userRepository.findByEmailIgnoreCase("lock@example.com")).thenReturn(Optional.of(user));

        service.sendResetCode("lock@example.com");

        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.verifyResetCode("lock@example.com", "000000"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("remaining");
        }

        assertThatThrownBy(() -> service.verifyResetCode("lock@example.com", "000000"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Too many incorrect attempts");

        assertThatThrownBy(() -> service.verifyResetCode("lock@example.com", "000000"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("No active verification code found");
    }

    @Test
    void resetPasswordHandlesMissingUserExpiredCodeAndMailSendExceptions() throws Exception {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resetPassword("missing@example.com", "123456", "NewPass123"))
                .isInstanceOf(NotFoundException.class);

        User user = User.builder().id(3L).email("mail@example.com").fullName("Mail User").build();
        when(userRepository.findByEmailIgnoreCase("mail@example.com")).thenReturn(Optional.of(user));

        service.sendResetCode("mail@example.com");
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(String.valueOf(captor.getValue().getContent()));
        assertThat(matcher.find()).isTrue();
        String code = matcher.group(1);

        currentInstant.set(currentInstant.get().plusSeconds(601));
        assertThatThrownBy(() -> service.resetPassword("mail@example.com", code, "NewPass123"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");

        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(MimeMessage.class));
        assertThatThrownBy(() -> service.sendResetCode("mail@example.com"))
                .isInstanceOf(PasswordResetService.EmailDeliveryException.class)
                .hasMessageContaining("Unable to send verification email");
    }

    @Test
    void allowsMailpitWithoutSmtpCredentialsAndLogsWarningCheck() {
        PasswordResetService mailpitService = new PasswordResetService(
                userRepository,
                passwordEncoder,
                mailSender,
                "mailpit",
                "",
                "",
                false,
                "",
                "SwiftDrop",
                testClock
        );
        mailpitService.logMailConfigurationStatus();

        User user = User.builder().id(4L).email("pit@example.com").fullName("").build();
        when(userRepository.findByEmailIgnoreCase("pit@example.com")).thenReturn(Optional.of(user));

        var response = mailpitService.sendResetCode("pit@example.com");
        assertThat(response.success()).isTrue();
    }
}
