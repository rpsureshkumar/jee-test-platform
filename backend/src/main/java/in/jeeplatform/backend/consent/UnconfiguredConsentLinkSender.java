package in.jeeplatform.backend.consent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Stand-in until an email provider is wired in. It never logs the link: the link is the secret. */
@Component
@ConditionalOnExpression("'${spring.mail.host:}'.isBlank()")
class UnconfiguredConsentLinkSender implements ConsentLinkSender {

    private static final Logger LOGGER = LoggerFactory.getLogger(UnconfiguredConsentLinkSender.class);

    @Override
    public void send(ParentContact parent, String link) {
        LOGGER.warn("No email provider is configured; consent link for student {} was not sent", parent.studentId());
        throw new ConsentException(HttpStatus.BAD_GATEWAY, "EMAIL_FAILED",
                "We could not send the email. Try again later.");
    }
}
