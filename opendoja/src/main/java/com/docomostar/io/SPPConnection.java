package com.docomostar.io;

/**
 * A Bluetooth serial port connection.
 */
public interface SPPConnection extends BTConnection {
    java.io.InputStream openInputStream() throws java.io.IOException;

    java.io.OutputStream openOutputStream() throws java.io.IOException;
}
