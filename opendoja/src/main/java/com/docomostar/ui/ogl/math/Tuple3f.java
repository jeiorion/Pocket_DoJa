package com.docomostar.ui.ogl.math;

/**
 * Three float components.
 */
public abstract class Tuple3f {
    public float x;
    public float y;
    public float z;

    public Tuple3f() {
    }

    public Tuple3f(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void add(Tuple3f tuple) {
        if (tuple == null) {
            throw new NullPointerException("tuple");
        }
        x += tuple.x;
        y += tuple.y;
        z += tuple.z;
    }
}
