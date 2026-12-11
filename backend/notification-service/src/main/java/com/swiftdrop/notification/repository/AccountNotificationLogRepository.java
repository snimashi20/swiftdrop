package com.swiftdrop.notification.repository;

import com.swiftdrop.notification.domain.AccountNotificationLog;
import com.swiftdrop.notification.domain.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AccountNotificationLogRepository extends JpaRepository<AccountNotificationLog, Long> {

    /** Guards against a redelivered event sending the same person the same e-mail twice. */
    boolean existsByEventIdAndRecipientUserIdAndType(UUID eventId, Long recipientUserId, NotificationType type);

    List<AccountNotificationLog> findByEventId(UUID eventId);

    List<AccountNotificationLog> findBySubjectUserIdOrderByCreatedAtDesc(Long subjectUserId);
}
