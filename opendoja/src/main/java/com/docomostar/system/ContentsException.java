package com.docomostar.system;

/**
 * Raised when an application's contents cannot be used.
 */
public class ContentsException extends Exception {
    public static final int UNDEFINED = 0;
    private final int status;

    public ContentsException() {
        this(UNDEFINED, null);
    }

    public ContentsException(String message) {
        this(UNDEFINED, message);
    }

    public ContentsException(int status) {
        this(status, null);
    }

    public ContentsException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
