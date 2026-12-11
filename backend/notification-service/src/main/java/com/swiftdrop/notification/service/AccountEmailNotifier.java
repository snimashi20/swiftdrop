package com.swiftdrop.notification.service;

import com.swiftdrop.notification.event.AccountStatusChangedEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.io.UnsupportedEncodingException;

/**
 * Sends the account lifecycle e-mails: registration received, approved, rejected, deactivated,
 * reactivated, and the admin alert about a new application.
 *
 * <p>Deliberately separate from {@link EmailNotifier}: that one is about a parcel and takes a
 * parcel event. Sharing one class would mean a method that ignores half its own parameters.
 */
@Component
public class AccountEmailNotifier {

    private static final String TEMPLATE = "account-notification-email";

    private final JavaMailSender mailSender;
    private final ITemplateEngine templateEngine;
    private final String from;
    private final String fromName;

    public AccountEmailNotifier(JavaMailSender mailSender, ITemplateEngine templateEngine,
                                @Value("${app.mail.from}") String from,
                                @Value("${app.mail.from-name:SwiftDrop}") String fromName) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.from = from;
        this.fromName = fromName;
    }

    /** The e-mail to the applicant themselves. */
    public void sendToApplicant(String to, AccountStatusChangedEvent event) {
        Context context = baseContext(event);
        context.setVariable("forAdmin", false);
        context.setVariable("headline", AccountText.headline(event));
        context.setVariable("nextStep", AccountText.nextStep(event));
        send(to, AccountText.subjectForApplicant(event), context);
    }

    /** The alert telling an admin that someone is waiting to be reviewed. */
    public void sendToAdmin(String to, AccountStatusChangedEvent event) {
        Context context = baseContext(event);
        context.setVariable("forAdmin", true);
        context.setVariable("headline", "A new application is waiting for review.");
        context.setVariable("nextStep", "Open the SwiftDrop admin approvals page to review it.");
        send(to, AccountText.subjectForAdmin(event), context);
    }

    private Context baseContext(AccountStatusChangedEvent event) {
        Context context = new Context();
        context.setVariable("changeType", AccountText.normalise(event.changeType()));
        context.setVariable("accountRole", event.accountRole());
        context.setVariable("accountNoun", AccountText.accountNoun(event.accountRole()));
        context.setVariable("displayName", event.displayName());
        // Only a rejection carries one; the template leaves the block out when it is null.
        context.setVariable("reason", event.reason());
        context.setVariable("applicantEmail", event.email());
        return context;
    }

    private void send(String to, String subject, Context context) {
        String html = templateEngine.process(TEMPLATE, context);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            // Blank display name means there is no name to show, so fall back to the bare address
            // rather than sending an empty one.
            if (fromName == null || fromName.isBlank()) {
                helper.setFrom(from);
            } else {
                helper.setFrom(from, fromName);
            }
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException("Could not build account email", e);
        }
    }
}
