package com.docomostar.system;

/**
 * Raised when a handset store entry cannot be read or written.
 */
public class StoreException extends Exception {
    public StoreException() {
        super();
    }

    public StoreException(String message) {
        super(message);
    }
}
