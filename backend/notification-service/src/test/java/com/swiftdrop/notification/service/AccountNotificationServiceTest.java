package com.swiftdrop.notification.service;

import com.swiftdrop.notification.domain.AccountNotificationLog;
import com.swiftdrop.notification.domain.NotificationStatus;
import com.swiftdrop.notification.domain.NotificationType;
import com.swiftdrop.notification.event.AccountStatusChangedEvent;
import com.swiftdrop.notification.repository.AccountNotificationLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailSendException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Who an account event reaches, and what is recorded about each send. */
@ExtendWith(MockitoExtension.class)
class AccountNotificationServiceTest {

    private static final String APPLICANT_EMAIL = "owner@example.com";

    @Mock AccountEmailNotifier emails;
    @Mock AdminDirectory admins;
    @Mock AccountNotificationLogRepository logs;

    @InjectMocks AccountNotificationService service;

    @BeforeEach
    void passSavesThrough() {
        // Lenient: the tests that skip before saving never reach this stub.
        lenient().when(logs.saveAndFlush(any(AccountNotificationLog.class)))
                .thenAnswer(call -> call.getArgument(0));
    }

    @Test
    @DisplayName("an approval e-mails the applicant and nobody else")
    void approvalReachesOnlyTheApplicant() {
        service.handle(event("APPROVED", null));

        verify(emails).sendToApplicant(eq(APPLICANT_EMAIL), any());
        verify(emails, never()).sendToAdmin(any(), any());
        verify(admins, never()).activeAdmins();
    }

    @Test
    @DisplayName("a new registration e-mails the applicant and alerts every active admin")
    void registrationAlsoAlertsAdmins() {
        when(admins.activeAdmins()).thenReturn(List.of(
                new NotificationRecipient(8L, NotificationRecipient.ADMIN, "admin1@example.com", null),
                new NotificationRecipient(9L, NotificationRecipient.ADMIN, "admin2@example.com", null)));

        service.handle(event("REGISTRATION_RECEIVED", null));

        verify(emails).sendToApplicant(eq(APPLICANT_EMAIL), any());
        verify(emails).sendToAdmin(eq("admin1@example.com"), any());
        verify(emails).sendToAdmin(eq("admin2@example.com"), any());
    }

    @Test
    @DisplayName("an admin who is also the applicant is written to once, not twice")
    void applicantWhoIsAlsoAnAdminIsNotDoubleMailed() {
        when(admins.activeAdmins()).thenReturn(List.of(
                new NotificationRecipient(42L, NotificationRecipient.ADMIN, APPLICANT_EMAIL, null)));

        service.handle(event("REGISTRATION_RECEIVED", null));

        verify(emails).sendToApplicant(eq(APPLICANT_EMAIL), any());
        verify(emails, never()).sendToAdmin(any(), any());
    }

    @Test
    @DisplayName("no admin on file is logged as a warning, not an exception")
    void noAdminsIsNotAFailure() {
        when(admins.activeAdmins()).thenReturn(List.of());

        service.handle(event("REGISTRATION_RECEIVED", null));

        verify(emails).sendToApplicant(eq(APPLICANT_EMAIL), any());
        verify(emails, never()).sendToAdmin(any(), any());
    }

    @Test
    @DisplayName("the row records the subject, the recipient and the change, and is marked SENT")
    void successfulSendIsRecorded() {
        AccountStatusChangedEvent event = event("REJECTED", "Documents were not legible");

        service.handle(event);

        AccountNotificationLog row = savedRow();
        assertThat(row.getEventId()).isEqualTo(event.eventId());
        assertThat(row.getSubjectUserId()).isEqualTo(42L);
        assertThat(row.getRecipientUserId()).isEqualTo(42L);
        assertThat(row.getRecipientRole()).isEqualTo("COURIER");
        assertThat(row.getAccountRole()).isEqualTo("COURIER");
        assertThat(row.getChangeType()).isEqualTo("REJECTED");
        assertThat(row.getType()).isEqualTo(NotificationType.EMAIL);
        assertThat(row.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(row.getSentAt()).isNotNull();
        assertThat(row.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("the stored recipient is masked, so the log never holds a full address")
    void addressIsMaskedInTheLog() {
        service.handle(event("APPROVED", null));

        assertThat(savedRow().getRecipient())
                .doesNotContain(APPLICANT_EMAIL)
                .matches("[a-z]\\*\\*\\*@example\\.com");
    }

    @Test
    @DisplayName("the rejection reason is never written to the log, only to the e-mail")
    void rejectionReasonIsNotStoredOnTheRow() {
        service.handle(event("REJECTED", "Driving licence expired"));

        // failure_reason means "why the send failed"; confusing the two would put the admin's
        // private review note into the delivery audit trail.
        assertThat(savedRow().getFailureReason()).isNull();
    }

    @Test
    @DisplayName("a send that throws is recorded FAILED with the exception type, not the message")
    void failedSendIsRecorded() {
        doThrow(new MailSendException("smtp refused owner@example.com"))
                .when(emails).sendToApplicant(any(), any());

        service.handle(event("APPROVED", null));

        AccountNotificationLog row = savedRow();
        assertThat(row.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(row.getFailureReason()).isEqualTo("MailSendException");
        assertThat(row.getSentAt()).isNull();
    }

    @Test
    @DisplayName("an event already delivered to this recipient is skipped without sending again")
    void duplicateEventIsSkipped() {
        when(logs.existsByEventIdAndRecipientUserIdAndType(any(), anyLong(), eq(NotificationType.EMAIL)))
                .thenReturn(true);

        service.handle(event("APPROVED", null));

        verify(emails, never()).sendToApplicant(any(), any());
        verify(logs, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("losing the race for the unique slot skips the send instead of failing the message")
    void concurrentClaimIsSkipped() {
        when(logs.saveAndFlush(any(AccountNotificationLog.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        service.handle(event("APPROVED", null));

        verify(emails, never()).sendToApplicant(any(), any());
    }

    @Test
    @DisplayName("an applicant with no address on file is skipped rather than sent an empty e-mail")
    void blankApplicantAddressIsSkipped() {
        AccountStatusChangedEvent noAddress = new AccountStatusChangedEvent(UUID.randomUUID(), 42L,
                "COURIER", "APPROVED", "Nimal", "   ", null, Instant.now());

        service.handle(noAddress);

        verify(emails, never()).sendToApplicant(any(), any());
        verify(logs, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a ROLE_ prefixed role is normalised, so the row matches every other lookup")
    void prefixedRoleIsNormalised() {
        AccountStatusChangedEvent prefixed = new AccountStatusChangedEvent(UUID.randomUUID(), 42L,
                "ROLE_MERCHANT", "APPROVED", "Acme", APPLICANT_EMAIL, null, Instant.now());

        service.handle(prefixed);

        assertThat(savedRow().getAccountRole()).isEqualTo("MERCHANT");
    }

    // ----- helpers -----

    private AccountNotificationLog savedRow() {
        ArgumentCaptor<AccountNotificationLog> row = ArgumentCaptor.captor();
        verify(logs).saveAndFlush(row.capture());
        return row.getValue();
    }

    private static AccountStatusChangedEvent event(String changeType, String reason) {
        return new AccountStatusChangedEvent(UUID.randomUUID(), 42L, "COURIER", changeType,
                "Nimal Perera", APPLICANT_EMAIL, reason, Instant.now());
    }
}
