package com.nttdocomo.opt.ui;

import com.nttdocomo.ui.MediaImage;
import java.io.InputStream;

/**
 * The optional camera of early handsets (before {@link com.nttdocomo.device.Camera} became
 * part of DoJa), used by games such as Rubik's and the Super 3D wallpaper box. It works like
 * the standard camera, which it passes every call to.
 */
public class Camera {
    public static final int DEV_CONTINUOUS_SHOT = com.nttdocomo.device.Camera.DEV_CONTINUOUS_SHOT;
    public static final int ATTR_CONTINUOUS_SHOT_OFF = com.nttdocomo.device.Camera.ATTR_CONTINUOUS_SHOT_OFF;
    public static final int ATTR_CONTINUOUS_SHOT_ON = com.nttdocomo.device.Camera.ATTR_CONTINUOUS_SHOT_ON;
    public static final int DEV_QUALITY = com.nttdocomo.device.Camera.DEV_QUALITY;
    public static final int ATTR_QUALITY_HIGH = com.nttdocomo.device.Camera.ATTR_QUALITY_HIGH;
    public static final int ATTR_QUALITY_STANDARD = com.nttdocomo.device.Camera.ATTR_QUALITY_STANDARD;
    public static final int ATTR_QUALITY_LOW = com.nttdocomo.device.Camera.ATTR_QUALITY_LOW;
    public static final int DEV_SOUND = com.nttdocomo.device.Camera.DEV_SOUND;
    public static final int ATTR_VOLUME_MIN = com.nttdocomo.device.Camera.ATTR_VOLUME_MIN;
    public static final int ATTR_VOLUME_MAX = com.nttdocomo.device.Camera.ATTR_VOLUME_MAX;

    private static final java.util.Map<Integer, Camera> CAMERAS = new java.util.HashMap<>();

    private final com.nttdocomo.device.Camera camera;

    private Camera(com.nttdocomo.device.Camera camera) {
        this.camera = camera;
    }

    public static Camera getCamera(int id) {
        synchronized (CAMERAS) {
            Camera existing = CAMERAS.get(id);
            if (existing == null) {
                existing = new Camera(com.nttdocomo.device.Camera.getCamera(id));
                CAMERAS.put(id, existing);
            }
            return existing;
        }
    }

    public void takePicture() throws com.nttdocomo.system.InterruptedOperationException {
        camera.takePicture();
    }

    public int getNumberOfImages() {
        return camera.getNumberOfImages();
    }

    public long getImageLength(int index) {
        return camera.getImageLength(index);
    }

    public MediaImage getImage(int index) {
        return camera.getImage(index);
    }

    public InputStream getInputStream(int index) {
        return camera.getInputStream(index);
    }

    public void disposeImages() {
        camera.disposeImages();
    }

    public void setImageSize(int width, int height) {
        camera.setImageSize(width, height);
    }

    public int[][] getAvailablePictureSizes() {
        return camera.getAvailablePictureSizes();
    }

    public boolean isAvailable(int attr) {
        return camera.isAvailable(attr);
    }

    /**
     * Sets a camera attribute. Attributes the standard camera does not know are ignored, as
     * the early handsets differed in which ones they offered.
     */
    public void setAttribute(int attr, int value) {
        try {
            camera.setAttribute(attr, value);
        } catch (IllegalArgumentException unknownAttribute) {
            // Not offered here; the game keeps the default.
        }
    }

    public int getAttribute(int attr) {
        try {
            return camera.getAttribute(attr);
        } catch (IllegalArgumentException unknownAttribute) {
            return 0;
        }
    }
}
