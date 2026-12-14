package com.docomostar.io;

import com.docomostar.device.BTStateListener;

/**
 * A Bluetooth connection.
 */
public interface BTConnection {
    void setBTStateListener(BTStateListener listener);

    void close() throws java.io.IOException;
}
