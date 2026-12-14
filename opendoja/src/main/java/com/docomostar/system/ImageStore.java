package com.docomostar.system;

import java.io.InputStream;

/**
 * The handset's picture folder, read through the DoJa image store.
 */
public final class ImageStore {
    private final com.nttdocomo.system.ImageStore delegate;

    private ImageStore(com.nttdocomo.system.ImageStore delegate) {
        this.delegate = delegate;
    }

    private static ImageStore wrap(com.nttdocomo.system.ImageStore store) {
        return store == null ? null : new ImageStore(store);
    }

    public static ImageStore selectEntry() throws InterruptedOperationException {
        try {
            return wrap(com.nttdocomo.system.ImageStore.selectEntry());
        } catch (com.nttdocomo.system.InterruptedOperationException exception) {
            throw new InterruptedOperationException(exception.getMessage());
        }
    }

    public static ImageStore getEntry(int id) throws StoreException {
        try {
            return wrap(com.nttdocomo.system.ImageStore.getEntry(id));
        } catch (com.nttdocomo.system.StoreException exception) {
            throw new StoreException(exception.getMessage());
        }
    }

    public static int[] getEntryIds(int folderId) throws StoreException {
        try {
            return com.nttdocomo.system.ImageStore.getEntryIds(folderId);
        } catch (com.nttdocomo.system.StoreException exception) {
            throw new StoreException(exception.getMessage());
        }
    }

    public static int addEntry(com.docomostar.media.MediaImage image) throws InterruptedOperationException {
        return addEntry(image, false);
    }

    public static int addEntry(com.docomostar.media.MediaImage image, boolean exclusive)
            throws InterruptedOperationException {
        try {
            return com.nttdocomo.system.ImageStore.addEntry(image, exclusive);
        } catch (com.nttdocomo.system.InterruptedOperationException exception) {
            throw new InterruptedOperationException(exception.getMessage());
        }
    }

    public int getId() {
        return delegate.getId();
    }

    public com.docomostar.media.MediaImage getImage() {
        return com.docomostar.media.MediaManager.adaptImage(delegate.getImage());
    }

    public InputStream getInputStream() {
        return delegate.getInputStream();
    }
}
