package com.docomostar.media;

/**
 * Star compatibility shim delegating to {@code com.nttdocomo.ui.MediaResource}.
 */
public interface MediaResource extends com.nttdocomo.ui.MediaResource {
    default void use(MediaResource overwritten, boolean useOnce)
            throws com.nttdocomo.io.ConnectionException {
        use((com.nttdocomo.ui.MediaResource) overwritten, useOnce);
    }
}