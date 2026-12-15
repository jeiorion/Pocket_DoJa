package opendoja.host.ogl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Cube maps (GraphicsOGL2) sampled through the generated sphere map. */
public class CubeMapTest {
    private static final int[] FACE_COLORS = {
            0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFFFF00FF, 0xFF00FFFF
    };

    private static OglRenderer.OglTexture solidCube(int faces) {
        OglRenderer.OglTexture cube = new OglRenderer.OglTexture();
        for (int i = 0; i < faces; i++) {
            OglRenderer.OglTexture face = cube.cubeFace(i);
            face.width = 4;
            face.height = 4;
            face.pixels = new int[16];
            java.util.Arrays.fill(face.pixels, FACE_COLORS[i]);
        }
        return cube;
    }

    @Test
    public void incompleteCubeHasNoSphereMap() {
        assertNull(solidCube(5).cubeSphereMap());
    }

    @Test
    public void majorAxisPicksTheFace() {
        OglRenderer.OglTexture cube = solidCube(6);
        assertEquals(FACE_COLORS[0], cube.sampleCube(1f, 0.2f, 0.1f));
        assertEquals(FACE_COLORS[1], cube.sampleCube(-1f, 0.2f, 0.1f));
        assertEquals(FACE_COLORS[2], cube.sampleCube(0.1f, 1f, 0.2f));
        assertEquals(FACE_COLORS[3], cube.sampleCube(0.1f, -1f, 0.2f));
        assertEquals(FACE_COLORS[4], cube.sampleCube(0.1f, 0.2f, 1f));
        assertEquals(FACE_COLORS[5], cube.sampleCube(0.1f, 0.2f, -1f));
    }

    @Test
    public void sphereMapLooksUpTheSameFaceAsTheCube() {
        OglRenderer.OglTexture cube = solidCube(6);
        OglRenderer.OglTexture sphere = cube.cubeSphereMap();
        assertNotNull(sphere);
        float[] st = new float[2];
        float[][] directions = {{1f, 0.1f, 0.2f}, {-1f, 0.1f, 0.2f}, {0.1f, 1f, 0.2f},
                {0.1f, -1f, 0.2f}, {0.1f, 0.2f, 1f}};
        for (int i = 0; i < directions.length; i++) {
            float[] d = directions[i];
            OglRenderer.OglTexture.sphereCoordinates(d[0], d[1], d[2], st);
            int x = Math.min(sphere.width - 1, (int) (st[0] * sphere.width));
            int y = Math.min(sphere.height - 1, (int) (st[1] * sphere.height));
            assertEquals("direction " + i, FACE_COLORS[i], sphere.pixels[y * sphere.width + x]);
        }
    }

    @Test
    public void sphereMapIsRebuiltAfterAFaceUpload() {
        OglRenderer.OglTexture cube = solidCube(6);
        OglRenderer.OglTexture first = cube.cubeSphereMap();
        assertEquals(first, cube.cubeSphereMap());
        OglRenderer.OglTexture face = cube.cubeFace(4);
        face.pixels = new int[16];
        java.util.Arrays.fill(face.pixels, 0xFF123456);
        OglRenderer.OglTexture second = cube.cubeSphereMap();
        float[] st = new float[2];
        OglRenderer.OglTexture.sphereCoordinates(0f, 0f, 1f, st);
        int x = (int) (st[0] * second.width);
        int y = (int) (st[1] * second.height);
        assertEquals(0xFF123456, second.pixels[y * second.width + x]);
    }
}
