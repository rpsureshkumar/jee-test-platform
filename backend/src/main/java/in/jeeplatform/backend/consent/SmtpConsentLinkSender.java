package in.jeeplatform.backend.consent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends the consent link over SMTP. It never logs the link: the link is the secret. */
@Component
@ConditionalOnExpression("!'${spring.mail.host:}'.isBlank()")
class SmtpConsentLinkSender implements ConsentLinkSender {

    private static final Logger LOGGER = LoggerFactory.getLogger(SmtpConsentLinkSender.class);

    private final JavaMailSender mailSender;
    private final String from;

    SmtpConsentLinkSender(JavaMailSender mailSender, @Value("${app.consent.mail-from:}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(ParentContact parent, String link) {
        SimpleMailMessage message = new SimpleMailMessage();
        if (!from.isBlank()) {
            message.setFrom(from);
        }
        message.setTo(parent.parentEmail());
        message.setSubject("Consent needed for " + parent.studentName());
        message.setText("Dear " + parent.parentName() + ",\n\n" + parent.studentName()
                + " has been added to the JEE Test Platform and needs your consent to continue.\n"
                + "Please read the notice and agree here:\n\n" + link
                + "\n\nThe link works once and expires in 7 days.\n");
        try {
            mailSender.send(message);
        } catch (MailException failure) {
            LOGGER.warn("Consent email for student {} was not sent: {}", parent.studentId(),
                    failure.getClass().getSimpleName());
            throw new ConsentException(HttpStatus.BAD_GATEWAY, "EMAIL_FAILED",
                    "We could not send the email. Try again later.");
        }
    }
}
