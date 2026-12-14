package opendoja.host;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.docomostar.ui.graphics3d.Primitive;
import com.docomostar.ui.ogl.math.Matrix4f;
import com.docomostar.ui.ogl.math.Vector3f;
import com.docomostar.ui.ogl.math.Vector4f;
import org.junit.Test;

/** Checks the Star compatibility classes that games such as Puzzle Bobble rely on. */
public class StarCompatTest {

    @Test
    public void pointSpritesHaveEightValuesEach() {
        // Puzzle Bobble writes all eight values of one shared sprite.
        Primitive shared = new Primitive(Primitive.PRIMITIVE_POINT_SPRITES,
                Primitive.POINT_SPRITE_PER_PRIMITIVE | 0x10, 1);
        assertEquals(8, shared.getPointSpriteArray().length);
        Primitive perPoint = new Primitive(Primitive.PRIMITIVE_POINT_SPRITES,
                Primitive.POINT_SPRITE_PER_VERTEX, 3);
        assertEquals(24, perPoint.getPointSpriteArray().length);
    }

    @Test
    public void otherPrimitivesHaveNoSpriteArray() {
        Primitive triangles = new Primitive(Primitive.PRIMITIVE_TRIANGLES, 0, 2);
        assertNull(triangles.getPointSpriteArray());
    }

    @Test
    public void matrixTransformsStarTuples() {
        Matrix4f matrix = new Matrix4f();
        matrix.setIdentity();
        matrix.translate(1f, 2f, 3f);
        Vector4f point = new Vector4f(1f, 1f, 1f, 1f);
        point.mul(matrix);
        assertEquals(2f, point.x, 1e-5f);
        assertEquals(3f, point.y, 1e-5f);
        assertEquals(4f, point.z, 1e-5f);
        assertEquals(1f, point.w, 1e-5f);
    }

    @Test
    public void invertLeavesMatrixWithNoInverseAlone() {
        // The matrix Katamari Damacy Mobile inverts while loading a level.
        float[] katamari = {0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 0f,
                -19.63767f, -5.5296335f, -7.609485f, 1f};
        com.nttdocomo.ui.ogl.math.Matrix4f matrix = new com.nttdocomo.ui.ogl.math.Matrix4f();
        System.arraycopy(katamari, 0, matrix.m, 0, 16);
        matrix.invert();
        for (int i = 0; i < 16; i++) {
            assertEquals("m[" + i + "]", katamari[i], matrix.m[i], 0f);
        }
    }

    @Test
    public void invertStillInvertsSmallScales() {
        com.nttdocomo.ui.ogl.math.Matrix4f matrix = new com.nttdocomo.ui.ogl.math.Matrix4f();
        matrix.setIdentity();
        matrix.scale(1e-5f, 2f, 4f);
        matrix.invert();
        assertEquals(1e5f, matrix.m[0], 1f);
        assertEquals(0.5f, matrix.m[5], 1e-6f);
        assertEquals(0.25f, matrix.m[10], 1e-6f);
    }

    @Test
    public void vectorCrossAndNormalize() {
        Vector3f result = new Vector3f();
        result.cross(new Vector3f(1f, 0f, 0f), new Vector3f(0f, 1f, 0f));
        assertEquals(1f, result.z, 1e-6f);
        Vector3f v = new Vector3f(3f, 0f, 4f);
        v.normalize();
        assertEquals(0.6f, v.x, 1e-6f);
        assertEquals(0.8f, v.z, 1e-6f);
    }

    @Test
    public void bluetoothReportsItIsMissing() {
        try {
            com.docomostar.device.Bluetooth.getInstance();
            fail("Bluetooth should be reported as unsupported");
        } catch (com.docomostar.lang.UnsupportedOperationException expected) {
            // Games catch this (or Exception) and turn Bluetooth play off.
        }
    }

    @Test
    public void starMatrixLookAtTakesStarTypes() {
        Matrix4f star = new Matrix4f();
        star.lookAt(new com.docomostar.ui.ogl.math.Point3f(0f, 0f, 5f),
                new com.docomostar.ui.ogl.math.Point3f(0f, 0f, 0f), new Vector3f(0f, 1f, 0f));
        com.nttdocomo.ui.ogl.math.Matrix4f doja = new com.nttdocomo.ui.ogl.math.Matrix4f();
        doja.lookAt(new com.nttdocomo.ui.ogl.math.Point3f(0f, 0f, 5f),
                new com.nttdocomo.ui.ogl.math.Point3f(0f, 0f, 0f),
                new com.nttdocomo.ui.ogl.math.Vector3f(0f, 1f, 0f));
        for (int i = 0; i < 16; i++) {
            assertEquals("m[" + i + "]", doja.m[i], star.m[i], 0f);
        }
    }

    @Test
    public void j3d2FixedPointAddAndSubtract() {
        assertEquals(0x30000, com.nttdocomo.opt.ui.j3d2.C3DMath.add(0x10000, 0x20000));
        assertEquals(-0x8000, com.nttdocomo.opt.ui.j3d2.C3DMath.sub(0x8000, 0x10000));
    }

    @Test
    public void starExceptionsKeepTheirStatus() {
        assertEquals(5, new com.docomostar.system.ContentsException(5, "bad").getStatus());
        assertEquals(0, new com.docomostar.system.ContentsException("bad").getStatus());
        assertEquals(2, new com.docomostar.media.MediaException(2).getStatus());
        assertEquals(3, new com.docomostar.ui.UIException(3, "busy").getStatus());
        assertEquals(2, new com.docomostar.device.BluetoothException(2).getStatus());
        assertTrue(new com.docomostar.ui.UIException() instanceof com.nttdocomo.ui.UIException);
    }
}
