package opendoja.android;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The pristine copy of a game's scratchpad (.sp) that "Reset Game Data"
 * restores. It is stored gzip-compressed as "&lt;base&gt;.sp.orig.gz"; older
 * versions kept an uncompressed "&lt;base&gt;.sp.orig", which is still read and
 * is converted on the next launch.
 */
final class SaveBaseline {
    static final String LEGACY_SUFFIX = ".sp.orig";
    static final String SUFFIX = ".sp.orig.gz";

    private SaveBaseline() {
    }

    static File legacyFile(File dir, String base) {
        return new File(dir, base + LEGACY_SUFFIX);
    }

    static File file(File dir, String base) {
        return new File(dir, base + SUFFIX);
    }

    static boolean exists(File dir, String base) {
        return file(dir, base).isFile() || legacyFile(dir, base).isFile();
    }

    /** Stores {@code seed} as the baseline, replacing any older one. */
    static void create(File seed, File dir, String base) throws IOException {
        File target = file(dir, base);
        File tmp = new File(dir, base + SUFFIX + ".tmp");
        try (InputStream in = new FileInputStream(seed);
             OutputStream out = new GZIPOutputStream(new FileOutputStream(tmp))) {
            copy(in, out);
        }
        if (!tmp.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("could not store " + target);
        }
        //noinspection ResultOfMethodCallIgnored
        legacyFile(dir, base).delete();
    }

    /** Compresses an uncompressed baseline left by an older version. */
    static void migrate(File dir, String base) {
        File legacy = legacyFile(dir, base);
        if (!legacy.isFile()) {
            return;
        }
        try {
            create(legacy, dir, base);
        } catch (IOException ignored) {
            // Keep the uncompressed copy; it still works.
        }
    }

    /** Uncompressed size of the baseline, or -1 when there is none. */
    static long length(File dir, String base) {
        File legacy = legacyFile(dir, base);
        if (legacy.isFile()) {
            return legacy.length();
        }
        File gz = file(dir, base);
        if (!gz.isFile() || gz.length() < 4) {
            return -1;
        }
        // The gzip trailer ends with the input size modulo 2^32, little-endian.
        try (RandomAccessFile raf = new RandomAccessFile(gz, "r")) {
            raf.seek(gz.length() - 4);
            long b0 = raf.read();
            long b1 = raf.read();
            long b2 = raf.read();
            long b3 = raf.read();
            return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
        } catch (IOException e) {
            return -1;
        }
    }

    /** Writes the baseline over {@code target}. Returns false when there is none. */
    static boolean restore(File dir, String base, File target) throws IOException {
        File legacy = legacyFile(dir, base);
        File gz = file(dir, base);
        InputStream in;
        if (legacy.isFile()) {
            in = new FileInputStream(legacy);
        } else if (gz.isFile()) {
            in = new GZIPInputStream(new FileInputStream(gz));
        } else {
            return false;
        }
        File tmp = new File(target.getPath() + ".restore");
        try (InputStream src = in; OutputStream out = new FileOutputStream(tmp)) {
            copy(src, out);
        }
        if (!tmp.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("could not restore " + target);
        }
        return true;
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
    }
}
