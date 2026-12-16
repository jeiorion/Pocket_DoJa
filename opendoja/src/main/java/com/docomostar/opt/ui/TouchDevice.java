package com.docomostar.opt.ui;

/**
 * Star touch device. It is a view of the DoJa {@link com.nttdocomo.opt.ui.TouchDevice}, so
 * it reads the same touches on the game screen.
 */
public class TouchDevice {
    /**
     * Applications cannot create this object directly.
     */
    protected TouchDevice() {
    }

    public static void setEnabled(boolean b) {
        com.nttdocomo.opt.ui.TouchDevice.setEnabled(b);
    }

    public static boolean isEnabled() {
        return com.nttdocomo.opt.ui.TouchDevice.isEnabled();
    }

    /**
     * @return the x coordinate of the touch, or {@code -1} if the device is off or unavailable
     */
    public static int getX() {
        return com.nttdocomo.opt.ui.TouchDevice.getX();
    }

    /**
     * @return the y coordinate of the touch, or {@code -1} if the device is off or unavailable
     */
    public static int getY() {
        return com.nttdocomo.opt.ui.TouchDevice.getY();
    }

    public static boolean isAvailable() {
        return com.nttdocomo.opt.ui.TouchDevice.isAvailable();
    }
}
