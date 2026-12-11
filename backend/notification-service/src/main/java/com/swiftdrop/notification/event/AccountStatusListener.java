package com.swiftdrop.notification.event;

import com.swiftdrop.notification.config.RabbitConfig;
import com.swiftdrop.notification.service.AccountNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountStatusListener {

    private final AccountNotificationService accountNotificationService;

    @RabbitListener(queues = RabbitConfig.ACCOUNT_NOTIFICATION_QUEUE)
    public void onAccountStatusChanged(AccountStatusChangedEvent event) {
        // An event missing any of these cannot be delivered or logged, and retrying will not add
        // the fields back, so it goes straight to the dead-letter queue rather than looping.
        if (event.eventId() == null || event.userId() == null
                || event.changeType() == null || event.email() == null || event.email().isBlank()) {
            throw new AmqpRejectAndDontRequeueException("Account event is missing required fields");
        }
        accountNotificationService.handle(event);
    }
}
