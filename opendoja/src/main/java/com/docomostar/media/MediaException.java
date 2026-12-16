package com.docomostar.media;

/**
 * Raised when media data cannot be used, with a status code.
 */
public class MediaException extends RuntimeException {
    public static final int UNDEFINED = 0;
    private final int status;

    public MediaException() {
        this(UNDEFINED, null);
    }

    public MediaException(int status) {
        this(status, null);
    }

    public MediaException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }

    /** Host integration: a Star media failure carrying the DoJa UI status and cause. */
    public static MediaException from(com.nttdocomo.ui.UIException failure) {
        MediaException translated = new MediaException(failure.getStatus(), failure.getMessage());
        translated.initCause(failure);
        return translated;
    }
}
