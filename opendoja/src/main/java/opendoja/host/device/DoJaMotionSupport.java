package opendoja.host.device;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;

/**
 * Feeds the phone's accelerometer and gyroscope to the DoJa and Star motion sensor APIs.
 *
 * <p>The sensors are only switched on once a game asks for a reading, and the host switches
 * them off again when the game is paused or closed. Readings use the axes of the phone
 * itself, as the handsets did: x to the right, y to the top, z out of the screen.</p>
 *
 * <p>Units follow the DoJa ranges: acceleration in thousandths of g (-4000 to 4000), roll
 * and pitch in degrees (-180 to 180), angular velocity in degrees per second.</p>
 */
public final class DoJaMotionSupport {
    private static final float MILLI_G_PER_MS2 = 1000f / SensorManager.GRAVITY_EARTH;
    private static final float DEGREES_PER_RADIAN = (float) (180.0 / Math.PI);

    private static final Object LOCK = new Object();
    private static Context applicationContext;
    private static SensorManager sensorManager;
    private static HandlerThread sensorThread;
    private static boolean listening;
    private static boolean paused;

    /** x, y, z (mG), roll, pitch (degrees), screen orientation. */
    private static final int[] acceleration = {0, 0, 1000, 0, 0, 0};
    /** x, y, z angular velocity (degrees per second). */
    private static final int[] angularVelocity = {0, 0, 0};
    private static volatile boolean haveAcceleration;

    /** How strongly the tilt angles are smoothed before they count as movement (0 to 1). */
    private static final double TILT_SMOOTHING = 0.25;
    /** Turning slower than this, in radians per second, is treated as the gyroscope's drift. */
    private static final double GYRO_DEAD_ZONE = 0.03;
    /**
     * Movement of the phone since the sensors started, in degrees: [0] to the right (turning
     * or tilting the phone right), [1] tilting the top edge away from the player.
     */
    private static final double[] motionTotal = {0, 0};
    private static final double[] up = {0, 0, 1};
    private static double smoothRoll;
    private static double smoothPitch;
    private static boolean haveTilt;
    private static long lastGyroNanos;
    /** How hard the phone is being shaken, in m/s^2 away from gravity; fades over time. */
    private static volatile double shake;

    private static final SensorEventListener LISTENER = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                storeAcceleration(event.values[0], event.values[1], event.values[2]);
            } else if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
                synchronized (angularVelocity) {
                    angularVelocity[0] = Math.round(event.values[0] * DEGREES_PER_RADIAN);
                    angularVelocity[1] = Math.round(event.values[1] * DEGREES_PER_RADIAN);
                    angularVelocity[2] = Math.round(event.values[2] * DEGREES_PER_RADIAN);
                }
                storeTurn(event.values[0], event.values[1], event.values[2], event.timestamp);
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    private DoJaMotionSupport() {
    }

    /** Supplies the Android context used to find the sensors. */
    public static void initialize(Context context) {
        if (context == null) {
            return;
        }
        synchronized (LOCK) {
            Context app = context.getApplicationContext();
            applicationContext = app != null ? app : context;
        }
    }

    public static boolean hasAccelerometer() {
        SensorManager manager = manager();
        return manager != null && manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null;
    }

    public static boolean hasGyroscope() {
        SensorManager manager = manager();
        return manager != null && manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null;
    }

    /**
     * The latest acceleration reading: x, y, z, roll, pitch and screen orientation.
     * Starts the sensors on the first call.
     */
    public static int[] accelerationSample() {
        ensureListening();
        synchronized (acceleration) {
            return acceleration.clone();
        }
    }

    /** The latest angular velocity around x, y and z. Starts the sensors on the first call. */
    public static int[] angularVelocitySample() {
        ensureListening();
        synchronized (angularVelocity) {
            return angularVelocity.clone();
        }
    }

    /** Switches the sensors off while the game is in the background. */
    public static void pause() {
        synchronized (LOCK) {
            paused = true;
            stopListeningLocked();
            synchronized (motionTotal) {
                // The phone may move while the game is away; that is not game movement.
                haveTilt = false;
                lastGyroNanos = 0L;
            }
        }
    }

    /** Lets the sensors start again on the next reading. */
    public static void resume() {
        synchronized (LOCK) {
            paused = false;
        }
    }

    /** Switches the sensors off when the game closes. */
    public static void release() {
        synchronized (LOCK) {
            stopListeningLocked();
            haveAcceleration = false;
            synchronized (motionTotal) {
                haveTilt = false;
                lastGyroNanos = 0L;
            }
        }
    }

    /**
     * The total movement of the phone, in degrees: [0] to the right, [1] with the top edge
     * tilting away. Gesture readers subtract two totals to get the movement between readings.
     * Starts the sensors on the first call.
     */
    public static double[] motionTotal() {
        ensureListening();
        synchronized (motionTotal) {
            return motionTotal.clone();
        }
    }

    /** Adds turning around the real vertical axis (from the gyroscope) to the movement. */
    private static void storeTurn(float gx, float gy, float gz, long timestampNanos) {
        synchronized (motionTotal) {
            long last = lastGyroNanos;
            lastGyroNanos = timestampNanos;
            double seconds = (timestampNanos - last) / 1e9;
            if (last == 0L || seconds <= 0 || seconds > 0.2) {
                return;
            }
            // Turning clockwise seen from above (to the right) is negative around "up".
            double vertical = gx * up[0] + gy * up[1] + gz * up[2];
            if (Math.abs(vertical) < GYRO_DEAD_ZONE) {
                return;
            }
            motionTotal[0] -= Math.toDegrees(vertical) * seconds;
        }
    }

    /** Adds the change in sideways and forward tilt (from the accelerometer) to the movement. */
    private static void storeTilt(float ax, float ay, float az) {
        double length = Math.sqrt(ax * ax + ay * ay + az * az);
        if (length < 1e-3) {
            return;
        }
        double roll = tiltAngle(-ax, ay, az);
        double pitch = tiltAngle(ay, ax, az);
        synchronized (motionTotal) {
            up[0] = ax / length;
            up[1] = ay / length;
            up[2] = az / length;
            if (!haveTilt) {
                smoothRoll = roll;
                smoothPitch = pitch;
                haveTilt = true;
                return;
            }
            double nextRoll = smoothRoll + TILT_SMOOTHING * wrapDegrees(roll - smoothRoll);
            double nextPitch = smoothPitch + TILT_SMOOTHING * wrapDegrees(pitch - smoothPitch);
            motionTotal[0] += wrapDegrees(nextRoll - smoothRoll);
            motionTotal[1] -= wrapDegrees(nextPitch - smoothPitch);
            smoothRoll = wrapDegrees(nextRoll);
            smoothPitch = wrapDegrees(nextPitch);
        }
    }

    private static double wrapDegrees(double degrees) {
        double d = degrees % 360.0;
        if (d >= 180.0) {
            d -= 360.0;
        } else if (d < -180.0) {
            d += 360.0;
        }
        return d;
    }

    /**
     * How hard the phone is being shaken, from 0 (still) to 511 (two g or more away from
     * gravity), as the handsets' shake reader reported it. Starts the sensors on the first call.
     */
    public static int shakeLevel() {
        ensureListening();
        return (int) Math.min(511, Math.round(shake / (2 * SensorManager.GRAVITY_EARTH) * 511));
    }

    static void storeAcceleration(float ax, float ay, float az) {
        storeTilt(ax, ay, az);
        double away = Math.abs(Math.sqrt(ax * ax + ay * ay + az * az) - SensorManager.GRAVITY_EARTH);
        shake = Math.max(away, shake * 0.85);
        int x = clamp(Math.round(ax * MILLI_G_PER_MS2), -4000, 4000);
        int y = clamp(Math.round(ay * MILLI_G_PER_MS2), -4000, 4000);
        int z = clamp(Math.round(az * MILLI_G_PER_MS2), -4000, 4000);
        int roll = tiltDegrees(-ax, ay, az);
        int pitch = tiltDegrees(ay, ax, az);
        synchronized (acceleration) {
            acceleration[0] = x;
            acceleration[1] = y;
            acceleration[2] = z;
            acceleration[3] = roll;
            acceleration[4] = pitch;
            acceleration[5] = screenOrientation(ax, ay, az, acceleration[5]);
        }
        haveAcceleration = true;
    }

    /**
     * The tilt around one axis, in degrees from -180 to 179, measured against the horizontal.
     * Roll is positive with the right side down, pitch with the top edge raised, as games such
     * as Katamari Damacy expect. Measuring against the horizontal keeps one axis steady while
     * the other moves, also with the phone held almost upright. Past 90 degrees, with the
     * screen facing down, the angle keeps counting up to 180.
     */
    public static int tiltDegrees(float along, float across, float normal) {
        int degrees = (int) Math.round(tiltAngle(along, across, normal));
        return degrees >= 180 ? -180 : degrees;
    }

    static double tiltAngle(float along, float across, float normal) {
        double angle = Math.toDegrees(Math.atan2(along, Math.hypot(across, Math.abs(normal))));
        if (normal < 0f) {
            angle = Math.copySign(180.0 - Math.abs(angle), along);
        }
        return angle;
    }

    /**
     * The screen orientation in degrees: 0 upright, 90 turned left, 180 upside down and 270
     * turned right. Lying flat, the phone keeps the last orientation.
     */
    public static int screenOrientation(float ax, float ay, float az, int previous) {
        float side = Math.max(Math.abs(ax), Math.abs(ay));
        if (side < Math.abs(az) * 0.35f) {
            return previous;
        }
        if (Math.abs(ay) >= Math.abs(ax)) {
            return ay >= 0 ? 0 : 180;
        }
        return ax >= 0 ? 90 : 270;
    }

    private static void ensureListening() {
        synchronized (LOCK) {
            if (listening || paused) {
                return;
            }
            SensorManager manager = manager();
            if (manager == null) {
                return;
            }
            if (sensorThread == null) {
                sensorThread = new HandlerThread("openDoJa-motion");
                sensorThread.start();
            }
            Handler handler = new Handler(sensorThread.getLooper());
            Sensor accel = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            Sensor gyro = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
            if (accel != null) {
                manager.registerListener(LISTENER, accel, SensorManager.SENSOR_DELAY_GAME, handler);
            }
            if (gyro != null) {
                manager.registerListener(LISTENER, gyro, SensorManager.SENSOR_DELAY_GAME, handler);
            }
            listening = accel != null || gyro != null;
        }
    }

    private static void stopListeningLocked() {
        if (listening && sensorManager != null) {
            sensorManager.unregisterListener(LISTENER);
        }
        listening = false;
    }

    private static SensorManager manager() {
        synchronized (LOCK) {
            if (sensorManager == null && applicationContext != null) {
                sensorManager = (SensorManager) applicationContext.getSystemService(Context.SENSOR_SERVICE);
            }
            return sensorManager;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
