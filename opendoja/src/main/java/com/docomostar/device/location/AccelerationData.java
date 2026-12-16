package com.docomostar.device.location;

/** Star acceleration readings: a view of the DoJa {@link com.nttdocomo.device.location.AccelerationData}. */
public class AccelerationData {
    private com.nttdocomo.device.location.AccelerationData data;

    AccelerationData() {
    }

    AccelerationData wrap(com.nttdocomo.device.location.AccelerationData data) {
        this.data = data;
        return this;
    }

    public int[] getAccelerationX() {
        try {
            return data.getAccelerationX();
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int[] getAccelerationY() {
        try {
            return data.getAccelerationY();
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int[] getAccelerationZ() {
        try {
            return data.getAccelerationZ();
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int[] getRoll() {
        try {
            return data.getRoll();
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int[] getPitch() {
        try {
            return data.getPitch();
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int[] getScreenOrientation() {
        try {
            return data.getScreenOrientation();
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int size() {
        return data == null ? 0 : data.size();
    }
}
