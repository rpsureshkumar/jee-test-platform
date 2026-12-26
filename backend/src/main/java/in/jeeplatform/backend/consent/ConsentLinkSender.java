package in.jeeplatform.backend.consent;

/** Delivers the consent link to the parent. The email provider is not chosen yet, so it sits behind this port. */
public interface ConsentLinkSender {

    /** @throws ConsentException with status 502 when the message could not be handed over */
    void send(ParentContact parent, String link);
}
