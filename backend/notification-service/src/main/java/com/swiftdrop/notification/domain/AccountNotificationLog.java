package com.swiftdrop.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * One account lifecycle notification sent to one recipient on one channel.
 *
 * <p>Separate from {@link NotificationLog} because that table is built around a parcel and
 * requires a parcel id, tracking number and status on every row. core-api owns the migration
 * (V202612101200); this service only reads and writes.
 */
@Entity
@Table(name = "account_notification_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountNotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    /**
     * Whose account the message is about. Differs from the recipient on an admin alert, which is
     * about the applicant but addressed to an admin.
     */
    @Column(name = "subject_user_id", nullable = false)
    private Long subjectUserId;

    @Column(name = "account_role", nullable = false, length = 20)
    private String accountRole;

    @Column(name = "change_type", nullable = false, length = 30)
    private String changeType;

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "recipient_role", nullable = false, length = 20)
    private String recipientRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    /** The masked address the message went to; never the address in full. */
    @Column(nullable = false, length = 320)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private NotificationStatus status = NotificationStatus.PENDING;

    /** Why the send failed, as an exception class name. Never why the application was rejected. */
    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
