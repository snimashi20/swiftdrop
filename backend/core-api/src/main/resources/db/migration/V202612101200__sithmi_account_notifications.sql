-- Account lifecycle notifications: registration received, approved, rejected, deactivated,
-- reactivated. These are the only e-mails a merchant or courier receives; every operational
-- message for those roles stays in-app (see NotificationPolicy).
--
-- A new table rather than new columns on notification_log, on purpose. That table is built
-- around a parcel: parcel_id, tracking_number, new_status and customer_id are all NOT NULL,
-- and an account event has none of them. Widening those four columns would alter a table the
-- whole team shares and whose NOT NULL constraints every member's entity validates against.
-- Adding a table changes nothing that already exists.
CREATE TABLE IF NOT EXISTS account_notification_log (
    id                BIGSERIAL    PRIMARY KEY,
    event_id          UUID         NOT NULL,
    -- Whose account the message is about. Not the same as the recipient: an admin alert about a
    -- new application is about the applicant but addressed to the admin.
    subject_user_id   BIGINT       NOT NULL,
    account_role      VARCHAR(20)  NOT NULL,
    change_type       VARCHAR(30)  NOT NULL,
    recipient_user_id BIGINT       NOT NULL,
    recipient_role    VARCHAR(20)  NOT NULL,
    type              VARCHAR(20)  NOT NULL,
    recipient         VARCHAR(320) NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    -- Why the send failed, as an exception class name. Never why the application was rejected.
    failure_reason    TEXT,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sent_at           TIMESTAMPTZ,
    -- Makes redelivery idempotent: RabbitMQ can hand the same event over twice, and the insert
    -- claims the slot before anything is sent.
    CONSTRAINT uq_account_notification_event_recipient_type UNIQUE (event_id, recipient_user_id, type)
);

CREATE INDEX IF NOT EXISTS idx_account_notification_recipient
    ON account_notification_log (recipient_user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_account_notification_subject
    ON account_notification_log (subject_user_id, created_at DESC);
