package com.docomostar.device.location;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Star gyro sensor. It reads the phone's gyroscope; {@link #start(int, boolean)} samples it
 * at a fixed interval into a buffer that {@link #getData()} empties.
 */
public class GyroSensor {
    private static final int INTERVAL_RESOLUTION = 10;
    private static final int MAX_DATA_SIZE = 64;
    private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "openDoJa-gyro");
        thread.setDaemon(true);
        return thread;
    });
    private static GyroSensor instance;

    private final Deque<int[]> buffer = new ArrayDeque<>();
    private final GyroData data = new GyroData();
    private final GyroData currentData = new GyroData();
    private boolean enabled;
    private boolean measuring;
    private ScheduledFuture<?> task;

    private GyroSensor() {
    }

    public static final int ANGULAR_VELOCITY_X = 1;
    public static final int ANGULAR_VELOCITY_Y = 2;
    public static final int ANGULAR_VELOCITY_Z = 3;

    public static synchronized GyroSensor getGyroSensor() {
        if (!phoneGyroscope()) {
            throw new com.docomostar.lang.UnsupportedOperationException("This phone has no gyroscope");
        }
        if (instance == null) {
            instance = new GyroSensor();
        }
        return instance;
    }

    public synchronized void setEnabled(boolean b) {
        enabled = b;
        if (!b) {
            stop();
        }
    }

    public synchronized boolean isEnabled() {
        return enabled;
    }

    /** The data types this sensor reports: angular velocity around X, Y and Z. */
    public int[] getAvailableData() {
        return new int[]{ANGULAR_VELOCITY_X, ANGULAR_VELOCITY_Y, ANGULAR_VELOCITY_Z};
    }

    public int getMinDataValue(int type) {
        checkType(type);
        return Short.MIN_VALUE;
    }

    public int getMaxDataValue(int type) {
        checkType(type);
        return Short.MAX_VALUE;
    }

    private static void checkType(int type) {
        if (type < ANGULAR_VELOCITY_X || type > ANGULAR_VELOCITY_Z) {
            throw new IllegalArgumentException("type");
        }
    }

    public int getIntervalResolution() {
        return INTERVAL_RESOLUTION;
    }

    public int getMaxDataSize() {
        return MAX_DATA_SIZE;
    }

    /**
     * Starts sampling every {@code interval} milliseconds, rounded up to the resolution.
     * The flag is accepted for compatibility; old samples always make room for new ones.
     */
    public synchronized void start(int interval, boolean b) {
        if (interval <= 0) {
            throw new IllegalArgumentException("interval out of range: " + interval);
        }
        if (measuring) {
            throw new com.docomostar.device.DeviceException(
                    com.nttdocomo.device.DeviceException.ILLEGAL_STATE, "Gyro measurement is already in progress");
        }
        buffer.clear();
        int step = ((interval + INTERVAL_RESOLUTION - 1) / INTERVAL_RESOLUTION) * INTERVAL_RESOLUTION;
        measuring = true;
        task = EXECUTOR.scheduleAtFixedRate(this::capture, step, step, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        measuring = false;
        if (task != null) {
            task.cancel(false);
            task = null;
        }
    }

    public synchronized int getDataSize() {
        return buffer.size();
    }

    public synchronized GyroData getData() {
        int size = buffer.size();
        int[] x = new int[size];
        int[] y = new int[size];
        int[] z = new int[size];
        int i = 0;
        for (int[] sample : buffer) {
            x[i] = sample[0];
            y[i] = sample[1];
            z[i] = sample[2];
            i++;
        }
        buffer.clear();
        data.update(x, y, z);
        return data;
    }

    /** One reading taken now, outside any measurement. */
    public synchronized GyroData getCurrentData() {
        int[] sample = sample();
        currentData.update(new int[]{sample[0]}, new int[]{sample[1]}, new int[]{sample[2]});
        return currentData;
    }

    public synchronized void disposeData() {
        buffer.clear();
    }

    private synchronized void capture() {
        if (!measuring) {
            return;
        }
        if (buffer.size() >= MAX_DATA_SIZE) {
            buffer.removeFirst();
        }
        buffer.addLast(sample());
    }

    private static int[] sample() {
        try {
            return opendoja.host.device.DoJaMotionSupport.angularVelocitySample();
        } catch (Throwable noAndroid) {
            return new int[3];
        }
    }

    private static boolean phoneGyroscope() {
        try {
            return opendoja.host.device.DoJaMotionSupport.hasGyroscope();
        } catch (Throwable noAndroid) {
            return false;
        }
    }
}
