package com.docomostar.device;

/**
 * Receives Bluetooth connection state changes.
 */
public interface BTStateListener {
    int DISCONNECT = 0;

    void stateChanged(int state);
}
