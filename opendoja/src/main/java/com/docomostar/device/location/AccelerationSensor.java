package com.docomostar.device.location;

/**
 * Star acceleration sensor: a view of the DoJa
 * {@link com.nttdocomo.device.location.AccelerationSensor}, which reads the phone's
 * accelerometer.
 */
public class AccelerationSensor {
    public static final int ACCELERATION_X = com.nttdocomo.device.location.AccelerationSensor.ACCELERATION_X;
    public static final int ACCELERATION_Y = com.nttdocomo.device.location.AccelerationSensor.ACCELERATION_Y;
    public static final int ACCELERATION_Z = com.nttdocomo.device.location.AccelerationSensor.ACCELERATION_Z;
    public static final int ROLL = com.nttdocomo.device.location.AccelerationSensor.ROLL;
    public static final int PITCH = com.nttdocomo.device.location.AccelerationSensor.PITCH;
    public static final int SCREEN_ORIENTATION = com.nttdocomo.device.location.AccelerationSensor.SCREEN_ORIENTATION;
    public static final int DOUBLE_TAP_LEFT = com.nttdocomo.device.location.AccelerationSensor.DOUBLE_TAP_LEFT;
    public static final int DOUBLE_TAP_RIGHT = com.nttdocomo.device.location.AccelerationSensor.DOUBLE_TAP_RIGHT;
    public static final int DOUBLE_TAP_FRONT = com.nttdocomo.device.location.AccelerationSensor.DOUBLE_TAP_FRONT;
    public static final int DOUBLE_TAP_BACK = com.nttdocomo.device.location.AccelerationSensor.DOUBLE_TAP_BACK;
    public static final int EVENT_SCREEN_ORIENTATION = com.nttdocomo.device.location.AccelerationSensor.EVENT_SCREEN_ORIENTATION;
    public static final int EVENT_DOUBLE_TAP = com.nttdocomo.device.location.AccelerationSensor.EVENT_DOUBLE_TAP;

    private static AccelerationSensor instance;

    private final com.nttdocomo.device.location.AccelerationSensor sensor;
    private final AccelerationData currentData = new AccelerationData();
    private final AccelerationData bufferedData = new AccelerationData();
    private final AccelerationData latestData = new AccelerationData();

    private AccelerationSensor(com.nttdocomo.device.location.AccelerationSensor sensor) {
        this.sensor = sensor;
    }

    public static synchronized AccelerationSensor getAccelerationSensor() {
        if (instance == null) {
            try {
                instance = new AccelerationSensor(
                        com.nttdocomo.device.location.AccelerationSensor.getAccelerationSensor());
            } catch (RuntimeException e) {
                throw _StarSensors.translate(e);
            }
        }
        return instance;
    }

    /** The sensor with the given ID; the phone has one, ID 0. */
    public static AccelerationSensor getAccelerationSensor(int id) {
        if (id != 0) {
            throw new IllegalArgumentException("sensor id out of range: " + id);
        }
        return getAccelerationSensor();
    }

    /** Sets the listener for screen-orientation and double-tap events, or clears it with null. */
    public void setEventListener(AccelerationEventListener listener) {
        try {
            sensor.setEventListener(listener == null ? null
                    : (source, event, value) -> listener.actionPerformed(this, event, value));
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public int[] getAvailableData() {
        return sensor.getAvailableData();
    }

    public int getMinDataValue(int type) {
        return sensor.getMinDataValue(type);
    }

    public int getMaxDataValue(int type) {
        return sensor.getMaxDataValue(type);
    }

    public AccelerationData getCurrentData() {
        try {
            return currentData.wrap(sensor.getCurrentData());
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public void start(int interval) {
        try {
            sensor.start(interval);
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public void stop() {
        sensor.stop();
    }

    public int getIntervalResolution() {
        return sensor.getIntervalResolution();
    }

    public int getMaxDataSize() {
        return sensor.getMaxDataSize();
    }

    public int getDataSize() {
        return sensor.getDataSize();
    }

    public AccelerationData getData() {
        return bufferedData.wrap(sensor.getData());
    }

    public AccelerationData peekLatestData() {
        return latestData.wrap(sensor.peekLatestData());
    }

    public void disposeData() {
        sensor.disposeData();
    }

    public int[] getAvailableEvent() {
        return sensor.getAvailableEvent();
    }

    public void startEventDetection(int event) {
        try {
            sensor.startEventDetection(event);
        } catch (RuntimeException e) {
            throw _StarSensors.translate(e);
        }
    }

    public void stopEventDetection() {
        sensor.stopEventDetection();
    }
}
