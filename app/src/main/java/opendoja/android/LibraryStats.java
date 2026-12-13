package opendoja.android;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * Per-game library data: favourite flag, last time played, total play time, the
 * folder the game was imported from and the phone group picked by hand.
 *
 * Stored in a small properties file next to the game ({@code <name>.stats}) rather
 * than in SharedPreferences, because play time is written by the {@code :game}
 * process while the library is read by the main process, and SharedPreferences
 * caches values per process.
 */
final class LibraryStats {
    private static final String SUFFIX = ".stats";
    private static final String KEY_FAVORITE = "favorite";
    private static final String KEY_LAST_PLAYED = "lastPlayed";
    private static final String KEY_PLAY_MILLIS = "playMillis";
    private static final String KEY_SOURCE = "source";
    private static final String KEY_PHONE = "phone";
    private static final Object LOCK = new Object();

    final boolean favorite;
    /** Wall-clock time of the last play session, or 0 if never played. */
    final long lastPlayed;
    final long playMillis;
    /** Absolute path of the folder the game was imported from, or null. */
    final String source;
    /** A {@link PhoneSeries} key chosen by the user, or null for automatic. */
    final String phone;

    private LibraryStats(boolean favorite, long lastPlayed, long playMillis, String source,
                         String phone) {
        this.favorite = favorite;
        this.lastPlayed = lastPlayed;
        this.playMillis = playMillis;
        this.source = source;
        this.phone = phone;
    }

    static File fileFor(File jam) {
        String name = jam.getName();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return new File(jam.getParentFile(), base + SUFFIX);
    }

    static LibraryStats read(File jam) {
        synchronized (LOCK) {
            Properties p = load(jam);
            return new LibraryStats(
                    Boolean.parseBoolean(p.getProperty(KEY_FAVORITE, "false")),
                    parseLong(p.getProperty(KEY_LAST_PLAYED)),
                    parseLong(p.getProperty(KEY_PLAY_MILLIS)),
                    p.getProperty(KEY_SOURCE),
                    p.getProperty(KEY_PHONE));
        }
    }

    static void setSource(File jam, String folder) {
        setOrRemove(jam, KEY_SOURCE, folder);
    }

    /** {@code key} null returns the game to automatic detection. */
    static void setPhone(File jam, String key) {
        setOrRemove(jam, KEY_PHONE, key);
    }

    private static void setOrRemove(File jam, String key, String value) {
        synchronized (LOCK) {
            Properties p = load(jam);
            if (value == null || value.isEmpty()) {
                p.remove(key);
            } else {
                p.setProperty(key, value);
            }
            store(jam, p);
        }
    }

    static void setFavorite(File jam, boolean favorite) {
        synchronized (LOCK) {
            Properties p = load(jam);
            if (favorite) {
                p.setProperty(KEY_FAVORITE, "true");
            } else {
                p.remove(KEY_FAVORITE);
            }
            store(jam, p);
        }
    }

    /** Adds one play session: updates the last-played time and the total. */
    static void addSession(File jam, long sessionMillis) {
        if (jam == null || sessionMillis <= 0L) {
            return;
        }
        synchronized (LOCK) {
            Properties p = load(jam);
            long total = parseLong(p.getProperty(KEY_PLAY_MILLIS)) + sessionMillis;
            p.setProperty(KEY_PLAY_MILLIS, Long.toString(total));
            p.setProperty(KEY_LAST_PLAYED, Long.toString(System.currentTimeMillis()));
            store(jam, p);
        }
    }

    static void delete(File jam) {
        File f = fileFor(jam);
        if (f.exists()) {
            f.delete();
        }
    }

    private static Properties load(File jam) {
        Properties p = new Properties();
        File f = fileFor(jam);
        if (f.isFile()) {
            try (FileInputStream in = new FileInputStream(f)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException ignored) {
                // A damaged stats file only loses library extras; start over.
            }
        }
        return p;
    }

    private static void store(File jam, Properties p) {
        File f = fileFor(jam);
        File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            p.store(out, null);
        } catch (IOException e) {
            tmp.delete();
            return;
        }
        // Replace in one step so the other process never reads a half-written file.
        if (!tmp.renameTo(f)) {
            f.delete();
            if (!tmp.renameTo(f)) {
                tmp.delete();
            }
        }
    }

    private static long parseLong(String value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Math.max(0L, Long.parseLong(value.trim()));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
