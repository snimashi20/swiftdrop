# 8.1 B.K.S.N. Sumathipala - 235109M (Team Leader)

**Area of Responsibility:** Team leadership and project coordination, RabbitMQ event-driven messaging
infrastructure, notification microservice development, courier onboarding and approval administration,
shared-database migration management, and integration management across the system.

## Contributions

**Project Foundation:** Scaffolded the GitHub repository and core-api Spring Boot module with a
structured package organization for all team members. Configured GitHub Actions CI workflows,
`.env.example`, and `docker-compose.yml` services for RabbitMQ and Mailpit to support consistent local
development and integration. Extended the CI pipeline to actually execute the backend test suite and
publish JaCoCo coverage, and pinned `DOCKER_API_VERSION` so Testcontainers can reach the runner's
Docker engine. Added host-mode run scripts (`run-core-api.cmd`, `run-frontend.cmd`) and corrected the
containerised frontend's nginx configuration to re-resolve proxy upstreams at request time, so the
stack survives backend container restarts.

**RabbitMQ Topology:** Designed and implemented the `swiftdrop.parcel.events` topic exchange with
routing key `parcel.status.changed`, durable consumer queues for notifications and webhooks, and
dedicated dead-letter queues (DLQs). Mirrored queue declarations across services to ensure reliable
initialization regardless of service startup order.

**Event Contract & Publish-After-Commit:** Defined the shared `ParcelStatusChangedEvent` contract used
by both consumers, later extended to carry the merchant and assigned-courier identities and the parcel
failure reason. Status codes and failure reasons travel as plain strings so the notification service
never depends on core-api's enums. Implemented event publishing with `@TransactionalEventListener`
(`AFTER_COMMIT`) to prevent rolled-back status changes from triggering notifications. Broker failures
are logged without interrupting the original API request.

**Notification Consumer & Stakeholder Fan-Out:** Developed the RabbitMQ event listener and notification
service, including event validation, malformed-message routing to the DLQ, HTML email delivery and mock
SMS notifications. Extended delivery from the customer alone to every stakeholder of a parcel - customer,
merchant, assigned courier, and dispatch/admin staff. Centralised the routing rules in a
`NotificationPolicy` class: the customer is the only role reachable off-platform (in-app, email, and
SMS), while merchant, courier, and staff are in-app only, and staff are notified solely on the
transitions that need action (`CREATED`, `FAILED`, `CANCELLED`) rather than on every `IN_TRANSIT` of
every parcel. A `RecipientDirectory` resolves each recipient from the event. Implemented idempotent
message processing using a `UNIQUE (event_id, type)` database constraint, preventing duplicate
notifications during message redelivery.

**Real Email Delivery & Readable Wording:** Upgraded email delivery from the local Mailpit catcher to a
configurable SMTP provider, switchable entirely through environment variables (documented for Gmail
with a 16-character App Password), with explicit connection, read, and write timeouts so an
unresponsive provider fails a single notification instead of stalling the consumer queue. Introduced a
shared `StatusText` translator so the email subject, the SMS, and the in-app feed describe the same
change in the same words, and so failure reasons reach the customer as sentences
("Nobody was available to receive the parcel.") rather than as raw codes.

**Schema & Privacy:** Authored five Flyway migrations for the `notification_log` table, covering
nullable `old_status` values, indexed unread-count queries, read timestamps, recipient columns, and the
parcel failure reason. Kept the recipient columns nullable so the migration applies cleanly to the
shared cloud database already holding team data. Implemented recipient masking and exception-type
logging to prevent sensitive email addresses and phone numbers from being exposed in notification
records.

**Notifications API & UI:** Developed authenticated, role-scoped notification feeds, unread-count
retrieval, and mark-as-read endpoints using JWT-based identity verification, with pagination and
role-restricted administrative delivery logs. Built the frontend notification bell, unread indicators,
the dedicated notifications page, and an account settings page with password change. Added the
SwiftDrop favicon and shared brand mark used across the application shell, authentication screens, and
public tracking pages.

**Courier Onboarding & Approval Administration:** Implemented the courier application queue end to end -
a `courier_applications` table, an ADMIN-only `/api/v1/admin/couriers` API for listing, approving, and
rejecting applications with a reason, and a `CourierApprovalsPage` in the frontend. Couriers who
register through the public form are queued as pending instead of gaining immediate access, and approval
activates the rider profile so the courier can begin accepting parcels. Extended the demo seed script
with courier applications in each state for the demonstration.

**Shared Database & Migration Management:** Supported the team's move to a single shared cloud
PostgreSQL (Supabase) instance for development by configuring Flyway to tolerate both missing and
future migrations, so a member on an older branch can still boot against the shared schema. Landed the
notification migrations on `develop` ahead of the code that consumes them, keeping the shared database
and every branch in a working state.

**Team Leadership & Documentation:** Coordinated responsibilities and monitored progress across all 10
team members. Managed interim (1 November) and final (15 November) submissions, compiled the project
report, and prepared the Integration Design diagram (Section 4.1), integration documentation, and
design-pattern and SOLID-principle explanations. Coordinated implementation of the CANCELLED parcel
status, and reviewed, resolved, and merged the team's pull requests into the `develop` branch -
including the Google login and role verification, merchant webhooks and webhook sidebar, pricing,
cancel-parcel, receipt, and customer overview features - resolving the merge conflicts those
integrations produced.

## Testing and Verification

**Automated Tests:** The notification service carries 114 passing tests across 13 test classes,
including a Testcontainers end-to-end integration test using PostgreSQL and RabbitMQ that verifies
email/SMS delivery, duplicate suppression, and dead-letter handling, 11 API tests covering
authentication, cross-customer data isolation, and role-based access restrictions, and unit tests for
the recipient policy, the recipient directory, status wording, JWT handling, and recipient masking. The
courier approval feature adds 24 backend tests (service, MockMvc, and rider-activation) and 15 frontend
tests for the approvals page, alongside 9 frontend tests for the customer notifications page.

**Code Coverage:** The most recent local JaCoCo run reports 94.6% line coverage (350 of 370 lines) for
the notification service, the uncovered remainder being the application bootstrap and defensive
branches in the recipient directory.
