package com.docomostar.device.gesturereader;

/** Star view of the DoJa shake reader, which follows the phone's accelerometer. */
public final class ShakeReader extends GestureReader {
    private static final java.util.Map<Integer, ShakeReader> READERS = new java.util.HashMap<>();
    private final com.nttdocomo.device.gesturereader.ShakeReader host;

    private ShakeReader(com.nttdocomo.device.gesturereader.ShakeReader host) {
        this.host = host;
    }

    public static synchronized ShakeReader getShakeReader(int id) {
        var host = com.docomostar.device._DeviceExceptions.call(
                () -> com.nttdocomo.device.gesturereader.ShakeReader.getShakeReader(id));
        return READERS.computeIfAbsent(id, ignored -> new ShakeReader(host));
    }

    @Override
    public void start() {
        com.docomostar.device._DeviceExceptions.run(host::start);
    }

    @Override
    public void stop() {
        com.docomostar.device._DeviceExceptions.run(host::stop);
    }

    /** How hard the phone is being shaken, from 0 to 511. */
    public int getShakeData() {
        return com.docomostar.device._DeviceExceptions.call(host::getShakeData);
    }
}
