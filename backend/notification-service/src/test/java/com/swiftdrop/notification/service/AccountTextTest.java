package com.swiftdrop.notification.service;

import com.swiftdrop.notification.event.AccountStatusChangedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The wording of the account e-mails, which every channel and both audiences share. */
class AccountTextTest {

    @Test
    @DisplayName("the applicant's subject states the outcome rather than naming a status code")
    void applicantSubjectStatesTheOutcome() {
        assertThat(AccountText.subjectForApplicant(event("MERCHANT", "REGISTRATION_RECEIVED", null)))
                .isEqualTo("SwiftDrop: we have received your merchant account registration");
        assertThat(AccountText.subjectForApplicant(event("COURIER", "APPROVED", null)))
                .isEqualTo("SwiftDrop: your courier account has been approved");
        assertThat(AccountText.subjectForApplicant(event("COURIER", "REJECTED", "Blurred documents")))
                .isEqualTo("SwiftDrop: your courier account application was not approved");
        assertThat(AccountText.subjectForApplicant(event("MERCHANT", "DEACTIVATED", null)))
                .isEqualTo("SwiftDrop: your merchant account has been deactivated");
        assertThat(AccountText.subjectForApplicant(event("MERCHANT", "REACTIVATED", null)))
                .isEqualTo("SwiftDrop: your merchant account is active again");
    }

    @Test
    @DisplayName("a rejection subject never leaks the reason, which belongs in the body")
    void rejectionSubjectKeepsTheReasonOutOfIt() {
        String subject = AccountText.subjectForApplicant(
                event("COURIER", "REJECTED", "Driving licence expired in 2019"));

        assertThat(subject).doesNotContain("2019").doesNotContain("licence");
    }

    @Test
    @DisplayName("the admin alert names the applicant, because admins triage by who is waiting")
    void adminSubjectNamesTheApplicant() {
        assertThat(AccountText.subjectForAdmin(event("COURIER", "REGISTRATION_RECEIVED", null)))
                .isEqualTo("SwiftDrop: Acme Holdings is waiting for courier approval");
    }

    @Test
    @DisplayName("an applicant with no name on file still produces a sensible admin subject")
    void adminSubjectFallsBackWhenThereIsNoName() {
        AccountStatusChangedEvent nameless = new AccountStatusChangedEvent(UUID.randomUUID(), 7L,
                "MERCHANT", "REGISTRATION_RECEIVED", null, "a@example.com", null, Instant.now());

        assertThat(AccountText.subjectForAdmin(nameless))
                .isEqualTo("SwiftDrop: A new applicant is waiting for merchant approval");
    }

    @Test
    @DisplayName("the headline says plainly what happened, in the words the user asked for")
    void headlineSaysWhatHappened() {
        assertThat(AccountText.headline(event("MERCHANT", "REGISTRATION_RECEIVED", null)))
                .isEqualTo("Your registration was successful.");
        assertThat(AccountText.headline(event("MERCHANT", "APPROVED", null)))
                .isEqualTo("Your application has been approved.");
        assertThat(AccountText.headline(event("MERCHANT", "REJECTED", "no")))
                .isEqualTo("Your application has been rejected.");
    }

    @Test
    @DisplayName("every change tells the applicant what happens next")
    void everyChangeHasANextStep() {
        for (String type : new String[]{"REGISTRATION_RECEIVED", "APPROVED", "REJECTED",
                "DEACTIVATED", "REACTIVATED"}) {
            assertThat(AccountText.nextStep(event("COURIER", type, null)))
                    .as("next step for %s", type)
                    .isNotNull()
                    .isNotBlank();
        }
    }

    @Test
    @DisplayName("a change type added in core-api later still reads sensibly instead of failing")
    void unknownChangeTypeDegradesGracefully() {
        AccountStatusChangedEvent unknown = event("MERCHANT", "SUSPENDED_PENDING_REVIEW", null);

        assertThat(AccountText.subjectForApplicant(unknown))
                .isEqualTo("SwiftDrop: an update about your merchant account");
        assertThat(AccountText.headline(unknown)).isEqualTo("There is an update about your account.");
        // Nothing sensible can be promised about a step this service has never heard of.
        assertThat(AccountText.nextStep(unknown)).isNull();
    }

    @Test
    @DisplayName("change types are compared without regard to case or surrounding space")
    void changeTypeIsNormalised() {
        assertThat(AccountText.normalise("  approved ")).isEqualTo("APPROVED");
        assertThat(AccountText.normalise(null)).isEmpty();
    }

    @Test
    @DisplayName("a missing role still produces a readable noun rather than an empty gap")
    void accountNounFallsBack() {
        assertThat(AccountText.accountNoun(null)).isEqualTo("account");
        assertThat(AccountText.accountNoun("MERCHANT")).isEqualTo("merchant account");
    }

    private static AccountStatusChangedEvent event(String role, String changeType, String reason) {
        return new AccountStatusChangedEvent(UUID.randomUUID(), 42L, role, changeType,
                "Acme Holdings", "owner@example.com", reason, Instant.now());
    }
}
