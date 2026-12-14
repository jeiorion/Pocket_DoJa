package com.docomostar.system;

/**
 * A mail for {@link MailAgent} to send.
 */
public class MailDraft extends com.nttdocomo.system.MailDraft {
    public MailDraft() {
        super();
    }

    public MailDraft(String subject, String[] addresses, String body) {
        super(subject, addresses, body);
    }
}
