package com.docomostar.device;

import com.docomostar.io.BTConnection;
import com.docomostar.system.InterruptedOperationException;

/**
 * A Bluetooth device found by {@link Bluetooth}. The emulator never finds one.
 */
public class RemoteDevice {
    RemoteDevice() {
    }

    public String getAddress() {
        return null;
    }

    public String getDeviceName() {
        return null;
    }

    public String getDeviceClass() {
        return null;
    }

    public boolean isAvailable(int profile) {
        return false;
    }

    public BTConnection connect(int profile) throws InterruptedOperationException {
        throw new InterruptedOperationException();
    }

    public BTConnection accept(int profile) throws InterruptedOperationException {
        throw new InterruptedOperationException();
    }

    public void interruptAcceptance() {
    }

    public void dispose() {
    }
}
