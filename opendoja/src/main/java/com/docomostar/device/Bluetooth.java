package com.docomostar.device;

import com.docomostar.lang.UnsupportedOperationException;
import com.docomostar.system.InterruptedOperationException;

/**
 * Star Bluetooth. The emulator has no Bluetooth, so {@link #getInstance()}
 * throws {@link UnsupportedOperationException}, which games treat as a phone
 * without Bluetooth. The rest only exists so games that mention it can load.
 */
public class Bluetooth {
    public static final int SPP = 0;
    private int inquiryTimeout = 5;
    private boolean detachmentMode = true;

    Bluetooth() {
    }

    public static Bluetooth getInstance() {
        throw new UnsupportedOperationException("Bluetooth is not supported");
    }

    public RemoteDevice scan() throws InterruptedOperationException {
        throw new InterruptedOperationException();
    }

    public RemoteDevice selectDevice() throws InterruptedOperationException {
        throw new InterruptedOperationException();
    }

    public RemoteDevice searchAndSelectDevice() throws InterruptedOperationException {
        throw new InterruptedOperationException();
    }

    public RemoteDevice startPairingByOOB(int type, int timeout, byte[] data) throws InterruptedOperationException {
        throw new InterruptedOperationException();
    }

    public int getDiscoveredDevice() {
        return 0;
    }

    public void setInquiryTimeout(int time) {
        if (time <= 0 || time >= 21) {
            throw new IllegalArgumentException("time out of range: " + time);
        }
        inquiryTimeout = time;
    }

    public int getInquiryTimeout() {
        return inquiryTimeout;
    }

    public boolean isConnectable(int type) {
        return false;
    }

    public void turnOff() {
    }

    public void setDetachmentMode(boolean flag) {
        detachmentMode = flag;
    }

    public boolean isDetachmentMode() {
        return detachmentMode;
    }
}
