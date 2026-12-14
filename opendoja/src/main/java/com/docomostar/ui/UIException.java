package com.docomostar.ui;

/**
 * Star view of the DoJa UI exception, with the same status codes.
 */
public class UIException extends com.nttdocomo.ui.UIException {
    public UIException() {
        super();
    }

    public UIException(int status) {
        super(status);
    }

    public UIException(int status, String message) {
        super(status, message);
    }
}
