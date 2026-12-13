package opendoja.host;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Log file output with a size cap. When the file reaches {@link #MAX_BYTES} it
 * is moved to "&lt;name&gt;.old" (replacing the previous one) and a new file is
 * started, so the log never takes more than about twice the cap on disk, even
 * if debugging is left on for months.
 */
public final class CappedLogStream extends OutputStream {
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private final File file;
    private FileOutputStream out;
    private long written;

    public CappedLogStream(File file, boolean append) throws IOException {
        this.file = file;
        if (append && file.length() >= MAX_BYTES) {
            rotate(file);
        }
        this.out = new FileOutputStream(file, append);
        this.written = append ? file.length() : 0;
    }

    /**
     * Moves an oversized log aside. Older versions had no cap, so a log left
     * over from them can be very large; call this on startup to reclaim it.
     */
    public static void trimIfOversized(File file) {
        if (file != null && file.isFile() && file.length() >= MAX_BYTES) {
            rotate(file);
        }
    }

    private static void rotate(File file) {
        File old = new File(file.getPath() + ".old");
        //noinspection ResultOfMethodCallIgnored
        old.delete();
        if (!file.renameTo(old)) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        // Keep a moved-aside file only if it is itself within the cap; an
        // oversized one from an uncapped version is not worth its space.
        if (old.length() > MAX_BYTES * 2) {
            //noinspection ResultOfMethodCallIgnored
            old.delete();
        }
    }

    @Override
    public synchronized void write(int b) throws IOException {
        out.write(b);
        written++;
        rotateIfFull();
    }

    @Override
    public synchronized void write(byte[] b, int off, int len) throws IOException {
        out.write(b, off, len);
        written += len;
        rotateIfFull();
    }

    private void rotateIfFull() throws IOException {
        if (written < MAX_BYTES) {
            return;
        }
        out.close();
        rotate(file);
        out = new FileOutputStream(file, false);
        written = 0;
    }

    @Override
    public synchronized void flush() throws IOException {
        out.flush();
    }

    @Override
    public synchronized void close() throws IOException {
        out.close();
    }
}
