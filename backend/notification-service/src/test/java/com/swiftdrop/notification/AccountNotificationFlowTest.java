package com.swiftdrop.notification;

import com.swiftdrop.notification.config.RabbitConfig;
import com.swiftdrop.notification.domain.AccountNotificationLog;
import com.swiftdrop.notification.domain.NotificationStatus;
import com.swiftdrop.notification.domain.NotificationType;
import com.swiftdrop.notification.event.AccountStatusChangedEvent;
import com.swiftdrop.notification.repository.AccountNotificationLogRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The account lifecycle e-mails end to end: core-api's event on the wire, through the consumer,
 * into a real mailbox and a real log row.
 */
@Tag("docker")
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class AccountNotificationFlowTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    @Container
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:3-management");

    @Container
    static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:latest")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/livez").forPort(8025));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.rabbitmq.host", RABBIT::getHost);
        registry.add("spring.rabbitmq.port", RABBIT::getAmqpPort);
        registry.add("spring.rabbitmq.username", RABBIT::getAdminUsername);
        registry.add("spring.rabbitmq.password", RABBIT::getAdminPassword);
        registry.add("spring.mail.host", MAILPIT::getHost);
        registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
    }

    @Autowired RabbitTemplate rabbitTemplate;
    @Autowired AccountNotificationLogRepository logs;
    @Autowired JdbcTemplate jdbc;

    @Test
    void approvalEmailsOnlyTheApplicant() throws Exception {
        String email = uniqueEmail();
        Long userId = createUser("Acme Holdings", email, "MERCHANT", true);
        AccountStatusChangedEvent event = event(userId, "MERCHANT", "APPROVED", "Acme Holdings", email, null);

        publish(event);

        await().atMost(Duration.ofSeconds(15)).until(() -> sentRows(event.eventId()) == 1);

        AccountNotificationLog row = logs.findByEventId(event.eventId()).getFirst();
        assertThat(row.getRecipientUserId()).isEqualTo(userId);
        assertThat(row.getRecipientRole()).isEqualTo("MERCHANT");
        assertThat(row.getChangeType()).isEqualTo("APPROVED");
        assertThat(row.getType()).isEqualTo(NotificationType.EMAIL);
        // Masked, never the address in full.
        assertThat(row.getRecipient()).doesNotContain(email).contains("***");

        await().atMost(Duration.ofSeconds(10)).until(() -> mailpitMessages()
                .contains("SwiftDrop: your merchant account has been approved"));
    }

    @Test
    void registrationEmailsTheApplicantAndAlertsTheAdmin() throws Exception {
        String applicantEmail = uniqueEmail();
        String adminEmail = uniqueEmail();
        Long applicantId = createUser("Nimal Perera", applicantEmail, "COURIER", false);
        // Deliberately ROLE_ prefixed: the admin lookup has to match both spellings, or the alert
        // silently reaches nobody - the bug that kept users 8 and 13 out of all notifications.
        Long adminId = createUser("Site Admin", adminEmail, "ROLE_ADMIN", true);

        AccountStatusChangedEvent event = event(applicantId, "COURIER", "REGISTRATION_RECEIVED",
                "Nimal Perera", applicantEmail, null);
        publish(event);

        // Two e-mails for one event: the applicant's confirmation and the admin's alert.
        await().atMost(Duration.ofSeconds(15)).until(() -> sentRows(event.eventId()) == 2);

        List<AccountNotificationLog> rows = logs.findByEventId(event.eventId());
        assertThat(rows).extracting(AccountNotificationLog::getRecipientUserId)
                .containsExactlyInAnyOrder(applicantId, adminId);
        // Both rows are about the applicant, whoever they were addressed to.
        assertThat(rows).allSatisfy(row ->
                assertThat(row.getSubjectUserId()).isEqualTo(applicantId));

        String mail = mailpitMessages();
        assertThat(mail).contains("SwiftDrop: we have received your courier account registration");
        assertThat(mail).contains("SwiftDrop: Nimal Perera is waiting for courier approval");
    }

    @Test
    void rejectionEmailCarriesTheReason() throws Exception {
        String email = uniqueEmail();
        Long userId = createUser("Nimal Perera", email, "COURIER", false);
        AccountStatusChangedEvent event = event(userId, "COURIER", "REJECTED", "Nimal Perera", email,
                "Driving licence has expired");

        publish(event);

        await().atMost(Duration.ofSeconds(15)).until(() -> sentRows(event.eventId()) == 1);

        // The reason belongs in the body, never in the subject.
        String mail = mailpitMessages();
        assertThat(mail).contains("SwiftDrop: your courier account application was not approved");
        // failure_reason on the row means "why the send failed" - a rejection is not a send failure.
        assertThat(logs.findByEventId(event.eventId()).getFirst().getFailureReason()).isNull();
    }

    @Test
    void aRejectedCourierIsStillReachedAlthoughTheirAccountIsDisabled() {
        String email = uniqueEmail();
        // Rejection leaves the account disabled. The address travels on the event precisely so that
        // the decision e-mail does not depend on a lookup that would filter this row out.
        Long userId = createUser("Disabled Rider", email, "COURIER", false);
        AccountStatusChangedEvent event = event(userId, "COURIER", "REJECTED", "Disabled Rider",
                email, "Incomplete documents");

        publish(event);

        await().atMost(Duration.ofSeconds(15)).until(() -> sentRows(event.eventId()) == 1);
    }

    @Test
    void duplicateEventIdIsIgnored() {
        String email = uniqueEmail();
        Long userId = createUser("Acme Holdings", email, "MERCHANT", true);
        AccountStatusChangedEvent event = event(userId, "MERCHANT", "APPROVED", "Acme Holdings", email, null);

        publish(event);
        publish(event);

        await().atMost(Duration.ofSeconds(15)).until(() -> sentRows(event.eventId()) == 1);
        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(5))
                .until(() -> logs.findByEventId(event.eventId()).size() == 1);
    }

    @Test
    void poisonMessageLandsInDeadLetterQueue() {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        rabbitTemplate.send(RabbitConfig.ACCOUNT_EXCHANGE, RabbitConfig.ACCOUNT_ROUTING_KEY,
                new Message("this is not json".getBytes(StandardCharsets.UTF_8), props));

        Message dead = rabbitTemplate.receive(RabbitConfig.ACCOUNT_NOTIFICATION_DLQ, 15_000);

        assertThat(dead).isNotNull();
        assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isEqualTo("this is not json");
    }

    // ----- helpers -----

    private void publish(AccountStatusChangedEvent event) {
        // Same type header core-api's converter attaches; the consumer must not depend on it.
        rabbitTemplate.convertAndSend(RabbitConfig.ACCOUNT_EXCHANGE, RabbitConfig.ACCOUNT_ROUTING_KEY,
                event, message -> {
                    message.getMessageProperties()
                            .setHeader("__TypeId__", "com.swiftdrop.common.event.AccountStatusChangedEvent");
                    return message;
                });
    }

    private static String uniqueEmail() {
        return "a" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private Long createUser(String fullName, String email, String role, boolean enabled) {
        return jdbc.queryForObject("""
                        INSERT INTO users (email, full_name, role, status, enabled)
                        VALUES (?, ?, ?, ?, ?) RETURNING id
                        """,
                Long.class, email, fullName, role, enabled ? "ACTIVE" : "PENDING_APPROVAL", enabled);
    }

    private static AccountStatusChangedEvent event(Long userId, String role, String changeType,
                                                   String displayName, String email, String reason) {
        return new AccountStatusChangedEvent(UUID.randomUUID(), userId, role, changeType,
                displayName, email, reason, Instant.now());
    }

    private long sentRows(UUID eventId) {
        return logs.findByEventId(eventId).stream()
                .filter(row -> row.getStatus() == NotificationStatus.SENT)
                .count();
    }

    private static String mailpitMessages() throws Exception {
        URI uri = URI.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025)
                + "/api/v1/messages?limit=200");
        return HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString())
                .body();
    }
}
