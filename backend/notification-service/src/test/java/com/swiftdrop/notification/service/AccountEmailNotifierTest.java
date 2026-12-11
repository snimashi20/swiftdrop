package com.swiftdrop.notification.service;

import com.swiftdrop.notification.event.AccountStatusChangedEvent;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.IContext;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The account e-mail channel: what the template is given, and the message that is built. */
@ExtendWith(MockitoExtension.class)
class AccountEmailNotifierTest {

    private static final String FROM = "no-reply@swiftdrop.local";
    private static final String FROM_NAME = "SwiftDrop";
    private static final String TO = "owner@example.com";

    @Mock JavaMailSender mailSender;
    @Mock ITemplateEngine templateEngine;

    AccountEmailNotifier notifier;

    @BeforeEach
    void setUp() {
        notifier = new AccountEmailNotifier(mailSender, templateEngine, FROM, FROM_NAME);
    }

    @Test
    @DisplayName("the applicant's mail is HTML, from SwiftDrop, with the outcome as the subject")
    void sendsHtmlToTheApplicant() throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);
        when(templateEngine.process(eq("account-notification-email"), any(IContext.class)))
                .thenReturn("<p>Your application has been approved.</p>");

        notifier.sendToApplicant(TO, event("MERCHANT", "APPROVED", null));

        verify(mailSender).send(message);
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress()).isEqualTo(FROM);
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).isEqualTo(FROM_NAME);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo(TO);
        assertThat(message.getSubject())
                .isEqualTo("SwiftDrop: your merchant account has been approved");
        assertThat(message.getDataHandler().getContentType()).contains("text/html");
        assertThat((String) message.getContent()).contains("approved");
    }

    @Test
    @DisplayName("the applicant's template gets the outcome, the next step and no admin flag")
    void applicantTemplateGetsTheOutcomeAndNextStep() {
        stubSend();

        notifier.sendToApplicant(TO, event("MERCHANT", "REGISTRATION_RECEIVED", null));

        IContext context = capturedContext();
        assertThat(context.getVariable("forAdmin")).isEqualTo(false);
        assertThat(context.getVariable("headline")).isEqualTo("Your registration was successful.");
        assertThat((String) context.getVariable("nextStep")).contains("review your details");
        assertThat(context.getVariable("displayName")).isEqualTo("Acme Holdings");
    }

    @Test
    @DisplayName("a rejection passes the reason through to the body verbatim")
    void rejectionReasonReachesTheTemplate() {
        stubSend();

        notifier.sendToApplicant(TO, event("COURIER", "REJECTED", "Driving licence has expired"));

        assertThat(capturedContext().getVariable("reason")).isEqualTo("Driving licence has expired");
    }

    @Test
    @DisplayName("a change that is not a rejection passes no reason, so the body omits the block")
    void nonRejectionHasNoReason() {
        stubSend();

        notifier.sendToApplicant(TO, event("COURIER", "APPROVED", null));

        assertThat(capturedContext().getVariable("reason")).isNull();
    }

    @Test
    @DisplayName("the admin alert names the applicant and carries their address for triage")
    void adminAlertCarriesTheApplicantsDetails() throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);
        when(templateEngine.process(eq("account-notification-email"), any(IContext.class)))
                .thenReturn("<p>waiting</p>");

        notifier.sendToAdmin("admin@example.com", event("COURIER", "REGISTRATION_RECEIVED", null));

        assertThat(message.getSubject())
                .isEqualTo("SwiftDrop: Acme Holdings is waiting for courier approval");
        IContext context = capturedContext();
        assertThat(context.getVariable("forAdmin")).isEqualTo(true);
        assertThat(context.getVariable("applicantEmail")).isEqualTo("owner@example.com");
    }

    @Test
    @DisplayName("a blank display name falls back to the bare address rather than an empty name")
    void blankDisplayNameFallsBackToTheAddress() throws Exception {
        AccountEmailNotifier unnamed = new AccountEmailNotifier(mailSender, templateEngine, FROM, "  ");
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);
        when(templateEngine.process(eq("account-notification-email"), any(IContext.class)))
                .thenReturn("<p>x</p>");

        unnamed.sendToApplicant(TO, event("MERCHANT", "APPROVED", null));

        assertThat(message.getFrom()[0].toString()).isEqualTo(FROM);
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).isNull();
    }

    // ----- helpers -----

    private void stubSend() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        when(templateEngine.process(eq("account-notification-email"), any(IContext.class)))
                .thenReturn("<p>x</p>");
    }

    private IContext capturedContext() {
        ArgumentCaptor<IContext> context = ArgumentCaptor.captor();
        verify(templateEngine).process(eq("account-notification-email"), context.capture());
        return context.getValue();
    }

    private static AccountStatusChangedEvent event(String role, String changeType, String reason) {
        return new AccountStatusChangedEvent(UUID.randomUUID(), 42L, role, changeType,
                "Acme Holdings", "owner@example.com", reason, Instant.now());
    }
}
