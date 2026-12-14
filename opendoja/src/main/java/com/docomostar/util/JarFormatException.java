package com.docomostar.util;

/**
 * Star view of the DoJa exception for a malformed JAR.
 */
public class JarFormatException extends com.nttdocomo.util.JarFormatException {
    public JarFormatException() {
        super();
    }

    public JarFormatException(String message) {
        super(message);
    }
}
