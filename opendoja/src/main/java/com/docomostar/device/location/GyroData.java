package com.docomostar.device.location;

/** Angular velocity readings from the {@link GyroSensor}, in degrees per second. */
public class GyroData {
    private int[] x = new int[0];
    private int[] y = new int[0];
    private int[] z = new int[0];

    GyroData() {
    }

    void update(int[] x, int[] y, int[] z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public int[] getAngularVelocityX() {
        return x;
    }

    public int[] getAngularVelocityY() {
        return y;
    }

    public int[] getAngularVelocityZ() {
        return z;
    }

    public int size() {
        return x.length;
    }
}
