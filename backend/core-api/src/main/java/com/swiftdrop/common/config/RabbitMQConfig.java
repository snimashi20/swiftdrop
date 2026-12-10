package com.swiftdrop.common.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "swiftdrop.parcel.events";
    public static final String ROUTING_KEY = "parcel.status.changed";

    public static final String NOTIFICATION_QUEUE = "notification.parcel-status";
    public static final String NOTIFICATION_DLQ = "notification.parcel-status.dlq";

    public static final String WEBHOOK_QUEUE = "webhook.parcel-status";
    public static final String WEBHOOK_DLQ = "webhook.parcel-status.dlq";

    // Account lifecycle events ride their own exchange. They are not parcel events and nothing
    // bound to the parcel exchange should ever see them.
    public static final String ACCOUNT_EXCHANGE = "swiftdrop.account.events";
    public static final String ACCOUNT_ROUTING_KEY = "account.status.changed";
    public static final String ACCOUNT_NOTIFICATION_QUEUE = "notification.account-status";
    public static final String ACCOUNT_NOTIFICATION_DLQ = "notification.account-status.dlq";

    @Bean
    public TopicExchange parcelEventsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    // --- Notification queue + dead-letter ---

    @Bean
    public Queue notificationDeadLetterQueue() {
        return QueueBuilder.durable(NOTIFICATION_DLQ).build();
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_DLQ)
                .build();
    }

    @Bean
    public Binding notificationBinding(Queue notificationQueue, TopicExchange parcelEventsExchange) {
        return BindingBuilder.bind(notificationQueue).to(parcelEventsExchange).with(ROUTING_KEY);
    }

    // --- Webhook queue + dead-letter ---

    @Bean
    public Queue webhookDeadLetterQueue() {
        return QueueBuilder.durable(WEBHOOK_DLQ).build();
    }

    @Bean
    public Queue webhookQueue() {
        return QueueBuilder.durable(WEBHOOK_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", WEBHOOK_DLQ)
                .build();
    }

    @Bean
    public Binding webhookBinding(Queue webhookQueue, TopicExchange parcelEventsExchange) {
        return BindingBuilder.bind(webhookQueue).to(parcelEventsExchange).with(ROUTING_KEY);
    }

    // --- Account lifecycle queue + dead-letter ---

    @Bean
    public TopicExchange accountEventsExchange() {
        return new TopicExchange(ACCOUNT_EXCHANGE);
    }

    @Bean
    public Queue accountNotificationDeadLetterQueue() {
        return QueueBuilder.durable(ACCOUNT_NOTIFICATION_DLQ).build();
    }

    @Bean
    public Queue accountNotificationQueue() {
        return QueueBuilder.durable(ACCOUNT_NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", ACCOUNT_NOTIFICATION_DLQ)
                .build();
    }

    @Bean
    public Binding accountNotificationBinding(Queue accountNotificationQueue,
                                              TopicExchange accountEventsExchange) {
        return BindingBuilder.bind(accountNotificationQueue)
                .to(accountEventsExchange).with(ACCOUNT_ROUTING_KEY);
    }

    // JSON on the wire; notification-service and the webhook consumer read it with the same converter.
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
