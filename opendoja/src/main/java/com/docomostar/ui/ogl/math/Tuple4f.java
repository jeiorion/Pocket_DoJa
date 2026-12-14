package com.docomostar.ui.ogl.math;

/**
 * Four float components.
 */
public abstract class Tuple4f {
    public float x;
    public float y;
    public float z;
    public float w;

    public Tuple4f() {
    }

    public Tuple4f(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public void add(Tuple4f tuple) {
        if (tuple == null) {
            throw new NullPointerException("tuple");
        }
        x += tuple.x;
        y += tuple.y;
        z += tuple.z;
        w += tuple.w;
    }

    /**
     * Transforms this tuple by the specified matrix.
     *
     * @param matrix the matrix
     */
    public void mul(Matrix4f matrix) {
        if (matrix == null) {
            throw new NullPointerException("matrix");
        }
        matrix.transform(this);
    }
}
