package com.docomostar.system;

/**
 * Star view of the DoJa exception for an operation the user interrupted.
 */
public class InterruptedOperationException extends com.nttdocomo.system.InterruptedOperationException {
    public InterruptedOperationException() {
        super();
    }

    public InterruptedOperationException(String message) {
        super(message);
    }
}
