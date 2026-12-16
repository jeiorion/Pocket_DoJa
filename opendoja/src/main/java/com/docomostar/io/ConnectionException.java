package com.docomostar.io;

/**
 * Star view of the DoJa communication exception, with the same status codes.
 * Star titles catch this type, so host failures are translated with {@link #from}.
 */
public class ConnectionException extends com.nttdocomo.io.ConnectionException {
    public static final int P2P_NOT_LISTENING = 16;
    public static final int SERVICE_UNAVAILABLE = 17;

    public ConnectionException() {
        super();
    }

    public ConnectionException(int status) {
        super(status);
    }

    public ConnectionException(int status, String message) {
        super(status, message);
    }

    /** Host integration: preserve the backend's status, message, and cause. */
    public static ConnectionException from(com.nttdocomo.io.ConnectionException failure) {
        if (failure instanceof ConnectionException star) {
            return star;
        }
        ConnectionException translated = new ConnectionException(failure.getStatus(), failure.getMessage());
        translated.initCause(failure);
        return translated;
    }
}
