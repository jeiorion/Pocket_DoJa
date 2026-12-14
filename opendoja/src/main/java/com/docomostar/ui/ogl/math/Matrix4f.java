package com.docomostar.ui.ogl.math;

/**
 * Star compatibility view of the DoJa 4x4 float matrix.
 */
public final class Matrix4f extends com.nttdocomo.ui.ogl.math.Matrix4f {
    /**
     * Creates a zero-filled matrix.
     */
    public Matrix4f() {
        super();
    }

    /**
     * Creates a copy of the specified matrix.
     *
     * @param matrix the matrix to copy
     */
    public Matrix4f(Matrix4f matrix) {
        super(matrix);
    }

    /**
     * Sets this matrix to the product of two matrices.
     *
     * @param left the left matrix
     * @param right the right matrix
     */
    public void mul(Matrix4f left, Matrix4f right) {
        super.mul(left, right);
    }

    /**
     * Post-multiplies this matrix by the specified matrix.
     *
     * @param matrix the matrix to multiply by
     */
    public void mul(Matrix4f matrix) {
        super.mul(matrix);
    }

    /**
     * Transforms the specified Star tuple in place.
     *
     * @param tuple the tuple to transform
     */
    public void transform(Tuple4f tuple) {
        if (tuple == null) {
            throw new NullPointerException("tuple");
        }
        com.nttdocomo.ui.ogl.math.Point4f point =
                new com.nttdocomo.ui.ogl.math.Point4f(tuple.x, tuple.y, tuple.z, tuple.w);
        super.transform(point);
        tuple.x = point.x;
        tuple.y = point.y;
        tuple.z = point.z;
        tuple.w = point.w;
    }

    @Override
    public void invert() {
        super.invert();
    }

    @Override
    public void setIdentity() {
        super.setIdentity();
    }

    /**
     * Sets this matrix to a look-at transform built from Star points and vectors.
     *
     * @param eye the eye position
     * @param center the point looked at
     * @param up the up direction
     */
    public void lookAt(Point3f eye, Point3f center, Vector3f up) {
        if (eye == null || center == null || up == null) {
            throw new NullPointerException("lookAt argument");
        }
        super.lookAt(new com.nttdocomo.ui.ogl.math.Point3f(eye.x, eye.y, eye.z),
                new com.nttdocomo.ui.ogl.math.Point3f(center.x, center.y, center.z),
                new com.nttdocomo.ui.ogl.math.Vector3f(up.x, up.y, up.z));
    }
}
