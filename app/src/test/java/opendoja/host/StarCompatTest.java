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

    @Test
    public void starTouchDeviceReadsTheSamePointer() {
        // fpuzzle polls the Star TouchDevice for the touch position.
        com.nttdocomo.opt.ui.PointingDevice.setPosition(12, 34);
        com.docomostar.opt.ui.TouchDevice.setEnabled(true);
        assertTrue(com.docomostar.opt.ui.TouchDevice.isEnabled());
        assertEquals(com.nttdocomo.opt.ui.TouchDevice.getX(), com.docomostar.opt.ui.TouchDevice.getX());
        assertEquals(com.nttdocomo.opt.ui.TouchDevice.getY(), com.docomostar.opt.ui.TouchDevice.getY());
        if (com.docomostar.opt.ui.TouchDevice.isAvailable()) {
            assertEquals(12, com.docomostar.opt.ui.TouchDevice.getX());
            assertEquals(34, com.docomostar.opt.ui.TouchDevice.getY());
        }
        com.docomostar.opt.ui.TouchDevice.setEnabled(false);
        assertEquals(-1, com.docomostar.opt.ui.TouchDevice.getX());
    }

    @Test
    public void starPointingDeviceSharesTheDojaState() {
        com.docomostar.opt.ui.PointingDevice.setEnabled(true);
        assertTrue(com.nttdocomo.opt.ui.PointingDevice.isEnabled());
        com.docomostar.opt.ui.PointingDevice.setMode(com.docomostar.opt.ui.PointingDevice.MODE_MOUSE);
        assertEquals(com.nttdocomo.opt.ui.PointingDevice.MODE_MOUSE,
                com.nttdocomo.opt.ui.PointingDevice.getMode());
        com.docomostar.opt.ui.PointingDevice.setEnabled(false);
    }

    @Test
    public void starAccelerationSensorGivesReadings() {
        // Ridge Racers (touch) reads roll and pitch through the Star sensor.
        com.docomostar.device.location.AccelerationSensor sensor =
                com.docomostar.device.location.AccelerationSensor.getAccelerationSensor();
        com.docomostar.device.location.AccelerationData data = sensor.getCurrentData();
        assertEquals(1, data.size());
        assertEquals(1, data.getRoll().length);
        assertEquals(1, data.getPitch().length);
        try {
            sensor.start(0);
            fail("a zero interval is invalid");
        } catch (IllegalArgumentException expected) {
        }
        sensor.start(100);
        try {
            sensor.start(100);
            fail("a second start is an illegal state");
        } catch (com.docomostar.device.DeviceException expected) {
        } finally {
            sensor.stop();
        }
    }

    @Test
    public void gyroSensorIsUnsupportedWithoutAPhone() {
        try {
            com.docomostar.device.location.GyroSensor.getGyroSensor();
            fail("the test JVM has no gyroscope");
        } catch (com.docomostar.lang.UnsupportedOperationException expected) {
        }
    }

    @Test
    public void silentSynthesizerAcceptsMessages() {
        com.docomostar.ui.Synthesizer synth = com.docomostar.ui.Synthesizer.getSynthesizer(0);
        synth.play();
        synth.sendMessage(new byte[]{(byte) 0x90, 60, 100}, 0, 3);
        synth.stop();
        assertTrue(com.docomostar.ui.Synthesizer.getAvailableMessageNum() > 0);
        try {
            synth.sendMessage(new byte[2], 1, 2);
            fail("the range runs past the array");
        } catch (ArrayIndexOutOfBoundsException expected) {
        }
    }

    @Test
    public void starConnectionFailuresKeepTheirStatus() {
        com.nttdocomo.io.ConnectionException doja =
                new com.nttdocomo.io.ConnectionException(com.nttdocomo.io.ConnectionException.TIMEOUT, "slow");
        com.docomostar.io.ConnectionException star = com.docomostar.io.ConnectionException.from(doja);
        assertEquals(com.docomostar.io.ConnectionException.TIMEOUT, star.getStatus());
        assertEquals("slow", star.getMessage());
        assertTrue(star.getCause() == doja);
        // A Star failure is passed through, and DoJa catch blocks still see it.
        assertTrue(com.docomostar.io.ConnectionException.from(star) == star);
        assertTrue(star instanceof com.nttdocomo.io.ConnectionException);
    }

    @Test
    public void starGraphicsOpensEruptionBlocks() {
        // Sonic Golf DX 3D casts its canvas graphics to GraphicsEruption.
        assertTrue(com.docomostar.opt.ui.eruption.GraphicsEruption.class
                .isAssignableFrom(com.docomostar.ui.Graphics.class));
    }

    @Test
    public void gyroDataTypesAreTheThreeAxes() throws Exception {
        java.lang.reflect.Constructor<com.docomostar.device.location.GyroSensor> constructor =
                com.docomostar.device.location.GyroSensor.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        com.docomostar.device.location.GyroSensor sensor = constructor.newInstance();
        int[] types = sensor.getAvailableData();
        assertEquals(3, types.length);
        assertEquals(Short.MIN_VALUE, sensor.getMinDataValue(types[0]));
        try {
            sensor.getMaxDataValue(4);
            fail("4 is not an axis");
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void tiltFollowsTheHandsetConventions() {
        float g = 9.81f;
        float s45 = (float) (g * Math.sqrt(0.5));
        // Held at 45 degrees, top edge raised: pitch 45, roll 0.
        assertEquals(45, opendoja.host.device.DoJaMotionSupport.tiltDegrees(s45, 0f, s45));
        assertEquals(0, opendoja.host.device.DoJaMotionSupport.tiltDegrees(-0f, s45, s45));
        // Lying flat with the right side down: gravity reads toward the left (x negative),
        // and roll is positive, which turns Katamari's prince right.
        assertEquals(30, opendoja.host.device.DoJaMotionSupport.tiltDegrees(
                (float) (g * Math.sin(Math.toRadians(30))), 0f, (float) (g * Math.cos(Math.toRadians(30)))));
        // Screen facing down keeps counting toward 180.
        assertEquals(150, opendoja.host.device.DoJaMotionSupport.tiltDegrees(
                (float) (g * Math.sin(Math.toRadians(30))), 0f, -(float) (g * Math.cos(Math.toRadians(30)))));
    }

    @Test
    public void screenOrientationIsInDegrees() {
        assertEquals(0, opendoja.host.device.DoJaMotionSupport.screenOrientation(0f, 9.8f, 0f, 90));
        assertEquals(180, opendoja.host.device.DoJaMotionSupport.screenOrientation(0f, -9.8f, 0f, 0));
        assertEquals(90, opendoja.host.device.DoJaMotionSupport.screenOrientation(9.8f, 0f, 0f, 0));
        assertEquals(270, opendoja.host.device.DoJaMotionSupport.screenOrientation(-9.8f, 0f, 0f, 0));
        // Lying flat keeps the last orientation.
        assertEquals(270, opendoja.host.device.DoJaMotionSupport.screenOrientation(0.2f, 0.1f, 9.8f, 270));
    }

    @Test
    public void rollReaderAcceptsBothCamerasAndReportsReliableFrames() throws Exception {
        com.nttdocomo.device.gesturereader.RollReader sub =
                com.nttdocomo.device.gesturereader.RollReader.getRollReader(1);
        sub.start();
        try {
            com.nttdocomo.device.gesturereader.RollData first = sub.getRollData();
            assertEquals(com.nttdocomo.device.gesturereader.RollData.QUALITY_RELIABLE, first.getQuality());
            // A second reading within one camera frame repeats the last result.
            assertEquals(com.nttdocomo.device.gesturereader.RollData.QUALITY_SAME_VALUE,
                    sub.getRollData().getQuality());
            Thread.sleep(80);
            assertEquals(com.nttdocomo.device.gesturereader.RollData.QUALITY_RELIABLE,
                    sub.getRollData().getQuality());
        } finally {
            sub.stop();
        }
        try {
            com.nttdocomo.device.gesturereader.RollReader.getRollReader(2);
            fail("there is no third camera");
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void starApisFromTheCompatibilityScanArePresent() throws Exception {
        // Versus games (Itadaki Street, Bomberman WIDE) declare these socket methods.
        com.docomostar.io.SocketConnection.class.getMethod("openRemotePort");
        com.docomostar.io.SocketConnection.class.getMethod("listen", String.class, int.class);
        // Ni no Kuni and Yusha no Kuse ni draw with these.
        assertEquals(com.docomostar.ui.Image.class,
                com.docomostar.opt.ui.Graphics2.class.getMethod("getImage", int.class, int.class, int.class, int.class)
                        .getReturnType());
        com.docomostar.ui.Graphics.class.getMethod("drawString", com.docomostar.lang.XString.class, int.class, int.class);
        com.docomostar.ui.Graphics.class.getMethod("drawSpriteSet", com.docomostar.ui.SpriteSet.class);
        com.docomostar.ui.Graphics.class.getMethod("drawImageMap", com.docomostar.ui.ImageMap.class, int.class, int.class);
        // Pawapuro, Wild Land and Gundam Online.
        com.docomostar.device.gesturereader.ShakeReader.class.getMethod("getShakeData");
        com.docomostar.device.location.AccelerationSensor.class.getMethod("getAccelerationSensor", int.class);
        com.docomostar.device.StorageDevice.class.getMethod("getPrintName");
    }

    @Test
    public void earlyOptionalCameraFollowsTheStandardOne() {
        // Rubik's and the Super 3D wallpaper box use the camera from before DoJa 3.
        com.nttdocomo.opt.ui.Camera camera = com.nttdocomo.opt.ui.Camera.getCamera(0);
        assertTrue(camera == com.nttdocomo.opt.ui.Camera.getCamera(0));
        // An attribute the standard camera does not know is ignored, not fatal.
        camera.setAttribute(999, 1);
    }
}
