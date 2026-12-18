package com.docomostar.opt.ui;

import opendoja.host.DesktopSurface;

/**
 * Star compatibility view of the DoJa 5.1 optional graphics surface.
 */
public class Graphics2 extends com.nttdocomo.opt.ui.Graphics2 {
    /**
     * Applications cannot create this object directly.
     */
    protected Graphics2() {
        super();
    }

    /**
     * Creates a graphics surface for the specified desktop surface.
     *
     * @param surface the backing surface
     */
    public Graphics2(DesktopSurface surface) {
        super(surface);
    }

    /**
     * Returns a captured image of the region as a Star image. The emulator's images are Star
     * images already, so DoJa games get the same object.
     */
    @Override
    public com.docomostar.ui.Image getImage(int x, int y, int width, int height) {
        return (com.docomostar.ui.Image) super.getImage(x, y, width, height);
    }
}
