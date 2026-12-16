package com.docomostar.opt.ui;

/**
 * Star pointing device. It is a view of the DoJa {@link com.nttdocomo.opt.ui.PointingDevice},
 * so both share one pointer.
 */
public class PointingDevice {
    /** Mouse mode (=0). */
    public static final int MODE_MOUSE = com.nttdocomo.opt.ui.PointingDevice.MODE_MOUSE;
    /** Joystick mode (=1). */
    public static final int MODE_JOYSTICK = com.nttdocomo.opt.ui.PointingDevice.MODE_JOYSTICK;
    /** Maximum X-axis direction component (=127). */
    public static final int MAX_DIRECTION_X = com.nttdocomo.opt.ui.PointingDevice.MAX_DIRECTION_X;
    /** Minimum X-axis direction component (=-128). */
    public static final int MIN_DIRECTION_X = com.nttdocomo.opt.ui.PointingDevice.MIN_DIRECTION_X;
    /** Maximum Y-axis direction component (=127). */
    public static final int MAX_DIRECTION_Y = com.nttdocomo.opt.ui.PointingDevice.MAX_DIRECTION_Y;
    /** Minimum Y-axis direction component (=-128). */
    public static final int MIN_DIRECTION_Y = com.nttdocomo.opt.ui.PointingDevice.MIN_DIRECTION_Y;

    /**
     * Applications cannot create this object directly.
     */
    protected PointingDevice() {
    }

    public static void setEnabled(boolean b) {
        com.nttdocomo.opt.ui.PointingDevice.setEnabled(b);
    }

    public static boolean isEnabled() {
        return com.nttdocomo.opt.ui.PointingDevice.isEnabled();
    }

    public static int getX() {
        return com.nttdocomo.opt.ui.PointingDevice.getX();
    }

    public static int getY() {
        return com.nttdocomo.opt.ui.PointingDevice.getY();
    }

    public static void setPosition(int x, int y) {
        com.nttdocomo.opt.ui.PointingDevice.setPosition(x, y);
    }

    public static void setVisible(boolean b) {
        com.nttdocomo.opt.ui.PointingDevice.setVisible(b);
    }

    public static boolean isAvailable() {
        return com.nttdocomo.opt.ui.PointingDevice.isAvailable();
    }

    public static final void setMode(int mode) {
        com.nttdocomo.opt.ui.PointingDevice.setMode(mode);
    }

    public static final int getMode() {
        return com.nttdocomo.opt.ui.PointingDevice.getMode();
    }

    public static int getDirectionX() {
        return com.nttdocomo.opt.ui.PointingDevice.getDirectionX();
    }

    public static int getDirectionY() {
        return com.nttdocomo.opt.ui.PointingDevice.getDirectionY();
    }

    public static int getDirectionZ() {
        return com.nttdocomo.opt.ui.PointingDevice.getDirectionZ();
    }

    public static int getMaxDirectionZ() {
        return com.nttdocomo.opt.ui.PointingDevice.getMaxDirectionZ();
    }
}
