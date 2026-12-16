package com.docomostar.device.location;

/** Turns the DoJa sensor exceptions into their Star subclasses, which Star games catch. */
final class _StarSensors {
    private _StarSensors() {
    }

    static RuntimeException translate(RuntimeException e) {
        if (e instanceof com.docomostar.lang.UnsupportedOperationException
                || e instanceof com.docomostar.device.DeviceException) {
            return e;
        }
        if (e instanceof com.nttdocomo.lang.UnsupportedOperationException) {
            return new com.docomostar.lang.UnsupportedOperationException(e.getMessage());
        }
        if (e instanceof com.nttdocomo.device.DeviceException deviceException) {
            return new com.docomostar.device.DeviceException(deviceException.getStatus(), e.getMessage());
        }
        return e;
    }
}
