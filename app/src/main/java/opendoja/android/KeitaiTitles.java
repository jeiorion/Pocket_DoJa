package opendoja.android;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * English and romanized titles from Keitai Archive's "Fully-Working i-Appli"
 * collection (https://keitaiarchive.org/), where each game sits in a folder
 * named by the archive's curators. The table in assets maps each game's .jam
 * (SHA-1 of its bytes) and .jar size to that folder name and, when the
 * archive keeps several versions, the version folder ("Patched",
 * "F-09C Version"...). Games are recognized by content, so renamed files and
 * games imported one by one are found too.
 */
final class KeitaiTitles {
    private static final String ASSET = "keitai_titles.tsv";
    private static volatile Map<String, List<Entry>> table;

    private static final class Entry {
        final long jarSize;
        final String title;
        final String variant;

        Entry(long jarSize, String title, String variant) {
            this.jarSize = jarSize;
            this.title = title;
            this.variant = variant;
        }

        String label() {
            return variant.isEmpty() ? title : title + " (" + variant + ")";
        }
    }

    private KeitaiTitles() {
    }

    /** The archive's title for this game, or null when it is not in the collection. */
    static String lookup(Context context, File jam, File jar) {
        Map<String, List<Entry>> map = load(context);
        if (map.isEmpty()) {
            return null;
        }
        List<Entry> entries;
        try {
            entries = map.get(sha1(jam));
        } catch (IOException e) {
            return null;
        }
        if (entries == null || entries.isEmpty()) {
            return null;
        }
        if (entries.size() == 1) {
            return entries.get(0).label();
        }
        long jarSize = jar != null && jar.isFile() ? jar.length() : -1;
        List<Entry> matching = new ArrayList<>();
        for (Entry e : entries) {
            if (e.jarSize == jarSize) {
                matching.add(e);
            }
        }
        if (matching.size() == 1) {
            return matching.get(0).label();
        }
        // Several versions with the same .jam (and .jar size): the title
        // alone when they agree on it, rather than guessing the version.
        List<Entry> candidates = matching.isEmpty() ? entries : matching;
        String title = candidates.get(0).title;
        for (Entry e : candidates) {
            if (!e.title.equals(title)) {
                return null;
            }
        }
        return title;
    }

    private static Map<String, List<Entry>> load(Context context) {
        Map<String, List<Entry>> map = table;
        if (map != null) {
            return map;
        }
        synchronized (KeitaiTitles.class) {
            if (table != null) {
                return table;
            }
            map = new HashMap<>();
            try (InputStream raw = context.getAssets().open(ASSET);
                 BufferedReader r = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String[] f = line.split("\t", -1);
                    if (f.length < 4) {
                        continue;
                    }
                    long size;
                    try {
                        size = Long.parseLong(f[1]);
                    } catch (NumberFormatException e) {
                        size = -1;
                    }
                    map.computeIfAbsent(f[0], k -> new ArrayList<>(1)).add(new Entry(size, f[2], f[3]));
                }
            } catch (IOException e) {
                opendoja.host.OpenDoJaLog.warn(KeitaiTitles.class, "cannot read " + ASSET, e);
            }
            table = map;
            return map;
        }
    }

    private static String sha1(File file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            md.update(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file.getAbsolutePath())));
            StringBuilder hex = new StringBuilder(40);
            for (byte b : md.digest()) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
