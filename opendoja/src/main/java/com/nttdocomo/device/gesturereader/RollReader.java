package com.nttdocomo.device.gesturereader;

import com.nttdocomo.device.DeviceException;
import com.nttdocomo.lang.UnsupportedOperationException;
import opendoja.host.device.DoJaCameraSupport;

import java.util.HashMap;
import java.util.Map;

/**
 * Defines the gesture-recognition function for roll gestures.
 */
public final class RollReader extends GestureReader {
    /**
     * Camera image pixels per degree the phone moves. A camera of the period showed about
     * 50 to 60 degrees across 240 to 320 pixels.
     */
    static final float PIXELS_PER_DEGREE = 5f;
    /** A camera of the period delivered about 15 images a second. */
    private static final long FRAME_NANOS = 66_000_000L;
    private static final Map<Integer, RollReader> READERS = new HashMap<>();

    private final RollData rollData = new RollData();
    private long lastFrameNanos;
    private double[] lastTotal = new double[2];

    private RollReader(int cameraId) {
        super(cameraId);
    }

    /**
     * Gets the roll-reader object for the specified camera ID.
     * When this method is called for that camera ID for the first time, a
     * roll-reader object is created and returned.
     * After that, a reference to the same object is always returned for the
     * same camera ID.
     *
     * <p>The handsets measured the movement of the camera image. Here the movement comes
     * from the phone's motion sensors: turning or tilting the phone to the right moves x
     * up, and tilting its top edge away from the player moves y up.</p>
     *
     * @param id the camera ID
     * @return the roll-reader object
     * @throws UnsupportedOperationException if the specified camera supports
     *         camera capture but does not support gesture recognition
     * @throws IllegalArgumentException if {@code id} is invalid
     * @throws DeviceException if the camera device cannot be secured
     */
    public static RollReader getRollReader(int id) {
        DoJaCameraSupport.validateGestureCameraId(id);
        synchronized (READERS) {
            return READERS.computeIfAbsent(id, RollReader::new);
        }
    }

    /**
     * Resets the reference image.
     *
     * @throws DeviceException if the gesture-recognition engine is in the STOP
     *         state
     * @throws GestureException if the reference image cannot be reset
     */
    public synchronized void recenter() {
        requireStarted();
        restart();
    }

    /**
     * Gets the {@link RollData} object that holds the latest roll-recognition
     * result: the movement since the previous new image.
     * Within one camera frame the previous result is returned again, marked
     * {@link RollData#QUALITY_SAME_VALUE}.
     * The same object is always returned after its contents are updated.
     *
     * @return the roll-data object
     * @throws DeviceException if the gesture-recognition engine is in the STOP
     *         state
     * @throws GestureException if the recognition result cannot be acquired
     */
    public synchronized RollData getRollData() {
        requireStarted();
        long now = System.nanoTime();
        if (lastFrameNanos != 0L && now - lastFrameNanos < FRAME_NANOS) {
            rollData.update(RollData.QUALITY_SAME_VALUE,
                    rollData.getImmediateMotion()[0], rollData.getImmediateMotion()[1],
                    rollData.getAccumulatedMotion()[0], rollData.getAccumulatedMotion()[1]);
            return rollData;
        }
        lastFrameNanos = now;
        double[] total = motionTotal();
        float dx = (float) ((total[0] - lastTotal[0]) * PIXELS_PER_DEGREE);
        float dy = (float) ((total[1] - lastTotal[1]) * PIXELS_PER_DEGREE);
        lastTotal = total;
        rollData.update(RollData.QUALITY_RELIABLE, dx, dy, dx, dy);
        return rollData;
    }

    @Override
    synchronized void onStart() {
        restart();
    }

    @Override
    synchronized void onStop() {
        lastFrameNanos = 0L;
    }

    private void restart() {
        lastFrameNanos = 0L;
        lastTotal = motionTotal();
        rollData.update(RollData.QUALITY_RELIABLE, 0.0f, 0.0f, 0.0f, 0.0f);
    }

    private static double[] motionTotal() {
        try {
            return opendoja.host.device.DoJaMotionSupport.motionTotal();
        } catch (Throwable noAndroid) {
            return new double[2];
        }
    }
}
