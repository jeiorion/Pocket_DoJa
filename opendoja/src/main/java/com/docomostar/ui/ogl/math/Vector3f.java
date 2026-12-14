package com.docomostar.ui.ogl.math;

/**
 * A 3-component vector.
 */
public final class Vector3f extends Tuple3f {
    public Vector3f() {
    }

    public Vector3f(float x, float y, float z) {
        super(x, y, z);
    }

    public void normalize() {
        float len = (float) java.lang.Math.sqrt(x * x + y * y + z * z);
        if (len > 0f) {
            x /= len;
            y /= len;
            z /= len;
        }
    }

    public float dot(Vector3f vector) {
        if (vector == null) {
            throw new NullPointerException("vector");
        }
        return x * vector.x + y * vector.y + z * vector.z;
    }

    public void cross(Vector3f left, Vector3f right) {
        if (left == null || right == null) {
            throw new NullPointerException("vector");
        }
        float nextX = left.y * right.z - left.z * right.y;
        float nextY = left.z * right.x - left.x * right.z;
        float nextZ = left.x * right.y - left.y * right.x;
        x = nextX;
        y = nextY;
        z = nextZ;
    }
}
