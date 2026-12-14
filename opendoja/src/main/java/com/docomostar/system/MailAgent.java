package com.docomostar.system;

/**
 * Sends mail through the DoJa mail agent, which never sends real mail.
 */
public final class MailAgent {
    private MailAgent() {
    }

    /**
     * Sends a mail.
     *
     * @param mail the mail
     * @return {@code true} if it was sent
     * @throws InterruptedOperationException if the user cancelled
     */
    public static boolean send(MailDraft mail) throws InterruptedOperationException {
        if (mail == null) {
            throw new NullPointerException("mail");
        }
        try {
            return com.nttdocomo.system.MailAgent.send(mail);
        } catch (com.nttdocomo.system.InterruptedOperationException exception) {
            throw new InterruptedOperationException(exception.getMessage());
        } catch (com.nttdocomo.system.MailException | com.nttdocomo.system.StoreException exception) {
            return false;
        }
    }
}
