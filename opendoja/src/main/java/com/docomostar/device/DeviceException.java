package com.docomostar.device;

/**
 * Star view of the DoJa device exception, with the same status codes.
 */
public class DeviceException extends com.nttdocomo.device.DeviceException {
    public DeviceException() {
        super();
    }

    public DeviceException(int status) {
        super(status);
    }

    public DeviceException(int status, String message) {
        super(status, message);
    }
}
