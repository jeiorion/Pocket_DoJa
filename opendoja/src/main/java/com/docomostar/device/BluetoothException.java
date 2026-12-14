package com.docomostar.device;

/**
 * Star view of the DoJa Bluetooth exception, with the same status codes.
 */
public class BluetoothException extends com.nttdocomo.device.BluetoothException {
    public BluetoothException() {
        super();
    }

    public BluetoothException(int status) {
        super(status);
    }

    public BluetoothException(int status, String message) {
        super(status, message);
    }
}
