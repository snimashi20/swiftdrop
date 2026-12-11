package com.swiftdrop.notification.service;

import com.swiftdrop.notification.domain.AccountNotificationLog;
import com.swiftdrop.notification.domain.NotificationStatus;
import com.swiftdrop.notification.domain.NotificationType;
import com.swiftdrop.notification.event.AccountStatusChangedEvent;
import com.swiftdrop.notification.repository.AccountNotificationLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Turns one account lifecycle event into the e-mails it owes.
 *
 * <p>Email only, and that is the whole point of this path: a merchant or courier waiting on a
 * decision is by definition not logged in, and a rejected or deactivated account may not be able
 * to log in at all. Every other message for those roles stays in-app
 * (see {@link NotificationPolicy}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountNotificationService {

    private final AccountEmailNotifier emails;
    private final AdminDirectory admins;
    private final AccountNotificationLogRepository logs;

    public void handle(AccountStatusChangedEvent event) {
        // The applicant is always told. Their address rides on the event, so there is nothing to
        // resolve and a disabled account is still reachable.
        deliver(event, event.userId(), NotificationRecipient.role(event.accountRole()), event.email(),
                () -> emails.sendToApplicant(event.email(), event));

        if (AccountText.REGISTRATION_RECEIVED.equals(AccountText.normalise(event.changeType()))) {
            alertAdmins(event);
        }
    }

    /**
     * Tells every active admin that someone is waiting. Without this an application sits in the
     * approvals queue until an admin happens to look, which is how a demo stalls.
     */
    private void alertAdmins(AccountStatusChangedEvent event) {
        List<NotificationRecipient> staff = admins.activeAdmins();
        if (staff.isEmpty()) {
            log.warn("No active admin to alert about account event {} for user {}",
                    event.eventId(), event.userId());
            return;
        }
        for (NotificationRecipient admin : staff) {
            // An admin who is also the applicant would otherwise be written to twice for one event;
            // the unique constraint already covers it, but skipping is clearer than relying on it.
            if (admin.userId().equals(event.userId())) {
                continue;
            }
            deliver(event, admin.userId(), NotificationRecipient.ADMIN, admin.email(),
                    () -> emails.sendToAdmin(admin.email(), event));
        }
    }

    private void deliver(AccountStatusChangedEvent event, Long recipientUserId, String recipientRole,
                         String address, Runnable send) {
        if (recipientUserId == null || address == null || address.isBlank()) {
            return;
        }
        if (logs.existsByEventIdAndRecipientUserIdAndType(event.eventId(), recipientUserId, NotificationType.EMAIL)) {
            log.info("Skipping duplicate account EMAIL for event {} to user {}",
                    event.eventId(), recipientUserId);
            return;
        }

        String masked = Masking.email(address);

        // PENDING first, so the unique (event_id, recipient_user_id, type) constraint claims the
        // slot before anything is sent and a redelivery cannot send twice.
        AccountNotificationLog row;
        try {
            row = logs.saveAndFlush(AccountNotificationLog.builder()
                    .eventId(event.eventId())
                    .subjectUserId(event.userId())
                    .accountRole(NotificationRecipient.role(event.accountRole()))
                    .changeType(AccountText.normalise(event.changeType()))
                    .recipientUserId(recipientUserId)
                    .recipientRole(recipientRole)
                    .type(NotificationType.EMAIL)
                    .recipient(masked)
                    .status(NotificationStatus.PENDING)
                    .build());
        } catch (DataIntegrityViolationException e) {
            log.info("Skipping duplicate account EMAIL for event {} to user {} (claimed concurrently)",
                    event.eventId(), recipientUserId);
            return;
        }

        try {
            send.run();
            row.setStatus(NotificationStatus.SENT);
            row.setSentAt(Instant.now());
            log.info("Sent account EMAIL ({}) for event {} to {}",
                    AccountText.normalise(event.changeType()), event.eventId(), masked);
        } catch (RuntimeException e) {
            // Only the exception type is stored; the log line carries the provider's own reason with
            // addresses masked, because "MailSendException" alone cannot tell a rejected password
            // from an unreachable host.
            row.setStatus(NotificationStatus.FAILED);
            row.setFailureReason(e.getClass().getSimpleName());
            log.warn("Failed account EMAIL for event {} to {}: {} - {}", event.eventId(), masked,
                    e.getClass().getSimpleName(), Masking.text(rootCauseMessage(e)));
        }
        logs.save(row);
    }

    /** The deepest message in the chain, which is where a mail provider puts its own reason. */
    private static String rootCauseMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return message == null ? cause.getClass().getSimpleName() : message;
    }
}
