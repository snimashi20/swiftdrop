package com.swiftdrop.notification.service;

import com.swiftdrop.notification.event.AccountStatusChangedEvent;

import java.util.Locale;

/**
 * The words an account e-mail uses. Kept apart from the sender so the subject and the body cannot
 * drift, and so the wording can be asserted without building a MIME message.
 *
 * <p>Change types arrive as plain strings rather than an enum, because core-api owns
 * {@code AccountChangeType} and this service deliberately does not depend on it. Every method
 * therefore falls back to something sensible for a value added later, instead of failing.
 */
public final class AccountText {

    public static final String REGISTRATION_RECEIVED = "REGISTRATION_RECEIVED";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String DEACTIVATED = "DEACTIVATED";
    public static final String REACTIVATED = "REACTIVATED";

    private AccountText() {
    }

    public static String normalise(String changeType) {
        return changeType == null ? "" : changeType.trim().toUpperCase(Locale.ROOT);
    }

    /** "merchant account" / "courier account", for a sentence. */
    public static String accountNoun(String accountRole) {
        if (accountRole == null || accountRole.isBlank()) {
            return "account";
        }
        return accountRole.trim().toLowerCase(Locale.ROOT) + " account";
    }

    /**
     * The subject the applicant sees. Each one states the outcome rather than naming a status:
     * the subject line may be all they read, and for a decision it is the whole message.
     */
    public static String subjectForApplicant(AccountStatusChangedEvent event) {
        return switch (normalise(event.changeType())) {
            case REGISTRATION_RECEIVED -> "SwiftDrop: we have received your "
                    + accountNoun(event.accountRole()) + " registration";
            case APPROVED -> "SwiftDrop: your " + accountNoun(event.accountRole())
                    + " has been approved";
            case REJECTED -> "SwiftDrop: your " + accountNoun(event.accountRole())
                    + " application was not approved";
            case DEACTIVATED -> "SwiftDrop: your " + accountNoun(event.accountRole())
                    + " has been deactivated";
            case REACTIVATED -> "SwiftDrop: your " + accountNoun(event.accountRole())
                    + " is active again";
            default -> "SwiftDrop: an update about your " + accountNoun(event.accountRole());
        };
    }

    /** The subject an admin sees. Names the applicant, because admins triage by who is waiting. */
    public static String subjectForAdmin(AccountStatusChangedEvent event) {
        String who = event.displayName() == null || event.displayName().isBlank()
                ? "A new applicant"
                : event.displayName();
        return "SwiftDrop: " + who + " is waiting for "
                + accountNoun(event.accountRole()).replace(" account", "")
                + " approval";
    }

    /** The one-line headline inside the e-mail body. */
    public static String headline(AccountStatusChangedEvent event) {
        return switch (normalise(event.changeType())) {
            case REGISTRATION_RECEIVED -> "Your registration was successful.";
            case APPROVED -> "Your application has been approved.";
            case REJECTED -> "Your application has been rejected.";
            case DEACTIVATED -> "Your account has been deactivated.";
            case REACTIVATED -> "Your account has been reactivated.";
            default -> "There is an update about your account.";
        };
    }

    /** What happens next, which is the part that stops the applicant having to ask. */
    public static String nextStep(AccountStatusChangedEvent event) {
        return switch (normalise(event.changeType())) {
            case REGISTRATION_RECEIVED -> "Our team will review your details and email you again "
                    + "once a decision has been made. You do not need to do anything in the meantime.";
            case APPROVED -> "You can now sign in to SwiftDrop and start using your account.";
            case REJECTED -> "You can correct the details above and submit a new application, "
                    + "or reply to this email if you believe this was a mistake.";
            case DEACTIVATED -> "You will not be able to sign in while your account is deactivated. "
                    + "Contact SwiftDrop support if you think this is an error.";
            case REACTIVATED -> "You can sign in again and pick up where you left off.";
            default -> null;
        };
    }
}
