package com.swiftdrop.common.event;

import com.swiftdrop.common.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Puts account lifecycle events on the queue once the change they describe is safely committed.
 *
 * <p>{@code fallbackExecution = true} is deliberate and load-bearing. The approval services run
 * inside a transaction, but {@code AdminUserController} approves, rejects and deactivates users
 * straight through the repository with no transaction of its own. Without the fallback, Spring
 * would silently drop every event raised from there - the account would change and no e-mail
 * would ever be sent, with nothing in the log to say why.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publish(AccountStatusChangedEvent event) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.ACCOUNT_EXCHANGE, RabbitMQConfig.ACCOUNT_ROUTING_KEY, event);
            log.info("Published account event {} for user {} ({} {})",
                    event.eventId(), event.userId(), event.accountRole(), event.changeType());
        } catch (AmqpException e) {
            // The account change is already committed. A broker outage must not turn an approval
            // the admin has already made into a failed request.
            log.error("Could not publish account event {} for user {}: {}",
                    event.eventId(), event.userId(), e.getClass().getSimpleName());
        }
    }
}
