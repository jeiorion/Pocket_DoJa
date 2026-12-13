package opendoja.android;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.Properties;
import java.util.Set;

import opendoja.host.JamMetadataResolver;
import opendoja.host.storage.DoJaStorageHost;

/**
 * Measures where the app's disk space goes: per game (game files, save data,
 * rebuildable cache, SD data), SD data folders that match no installed game,
 * other emulator files, and the largest single files.
 *
 * Paths mirror the ones the game process uses: games in files/games, the host
 * data root in files/.opendoja (SD data under storage/ext0/SD_BIND/&lt;AppName&gt;),
 * converted code in code_cache/jam-dex.
 */
final class StorageUsage {

    static final class Game {
        final File jam;
        final String name;
        long gameBytes;
        long saveBytes;
        long cacheBytes;
        long sdBytes;
        final List<File> cacheFiles = new ArrayList<>();
        final List<File> sdFolders = new ArrayList<>();

        Game(File jam, String name) {
            this.jam = jam;
            this.name = name;
        }

        long total() {
            return gameBytes + saveBytes + cacheBytes + sdBytes;
        }
    }

    static final class Entry {
        final File file;
        final String label;
        final long bytes;

        Entry(File file, String label, long bytes) {
            this.file = file;
            this.label = label;
            this.bytes = bytes;
        }
    }

    private static final int LARGEST_COUNT = 20;

    final List<Game> games = new ArrayList<>();
    /** SD_BIND folders whose name matches no installed game's AppName/CPName. */
    final List<Entry> unmatchedSd = new ArrayList<>();
    /** Other places: rest of the host data root, scratchpad root, logs, caches. */
    final List<Entry> other = new ArrayList<>();
    final List<Entry> largest = new ArrayList<>();
    long totalBytes;

    private final File filesDir;

    private StorageUsage(Context context) {
        filesDir = context.getFilesDir();
    }

    static File sdBindRoot(Context context) {
        return new File(new File(new File(new File(context.getFilesDir(), ".opendoja"), "storage"), "ext0"),
                "SD_BIND");
    }

    static StorageUsage measure(Context context) {
        StorageUsage usage = new StorageUsage(context);
        usage.measureGames(context);
        usage.measureOther(context);
        usage.measureLargest(context);
        usage.games.sort((a, b) -> Long.compare(b.total(), a.total()));
        usage.unmatchedSd.sort((a, b) -> Long.compare(b.bytes, a.bytes));
        usage.other.sort((a, b) -> Long.compare(b.bytes, a.bytes));
        return usage;
    }

    private void measureGames(Context context) {
        File gamesDir = JamAssets.gamesDir(context);
        File[] jams = gamesDir.listFiles((dir, n) -> n.toLowerCase(Locale.ROOT).endsWith(".jam"));
        if (jams == null) {
            jams = new File[0];
        }
        File sdRoot = sdBindRoot(context);
        File dexCache = new File(context.getCodeCacheDir(), "jam-dex");
        File[] dexCacheFiles = dexCache.listFiles();
        Set<String> matchedSd = new HashSet<>();
        for (File jam : jams) {
            String base = strip(jam.getName());
            String lower = base.toLowerCase(Locale.ROOT);
            Properties props = new Properties();
            try {
                props = JamMetadataResolver.loadJamProperties(jam.toPath());
            } catch (Exception ignored) {
            }
            String appName = trim(props.getProperty("AppName"));
            Game game = new Game(jam, displayName(jam, appName, base));

            game.gameBytes += size(jam) + size(sibling(jam, ".jar"))
                    + size(sibling(jam, ".icon.png")) + size(sibling(jam, ".name.txt"));
            game.saveBytes += size(sibling(jam, ".sp")) + size(sibling(jam, ".sp.orig")) + size(sibling(jam, SaveBaseline.SUFFIX))
                    + size(sibling(jam, ".sp.undo"))
                    + size(new File(new File(gamesDir, "sp"), base + ".sp"));
            addCache(game, sibling(jam, ".dex"));
            addCache(game, new File(gamesDir, base + ".jar.dex.ok"));
            addCache(game, new File(gamesDir, base + ".jar.sjisfix.jar"));
            if (dexCacheFiles != null) {
                for (File f : dexCacheFiles) {
                    if (f.getName().toLowerCase(Locale.ROOT).contains(lower)) {
                        addCache(game, f);
                    }
                }
            }
            for (String key : new String[]{appName, trim(props.getProperty("CPName"))}) {
                String dirName = key == null ? null : DoJaStorageHost.sanitizeDirectoryName(key);
                if (dirName == null) {
                    continue;
                }
                File sd = new File(sdRoot, dirName);
                if (sd.isDirectory() && !game.sdFolders.contains(sd)) {
                    game.sdFolders.add(sd);
                    game.sdBytes += size(sd);
                    matchedSd.add(sd.getName());
                }
            }
            games.add(game);
        }
        File[] sdDirs = sdRoot.listFiles();
        if (sdDirs != null) {
            for (File dir : sdDirs) {
                if (!matchedSd.contains(dir.getName())) {
                    unmatchedSd.add(new Entry(dir, dir.getName(), size(dir)));
                }
            }
        }
    }

    private void addCache(Game game, File f) {
        if (f.exists()) {
            game.cacheFiles.add(f);
            game.cacheBytes += size(f);
        }
    }

    private void measureOther(Context context) {
        File hostRoot = new File(filesDir, ".opendoja");
        long hostOther = size(hostRoot) - size(sdBindRoot(context));
        addOther(hostRoot, "files/.opendoja (excluding SD_BIND)", hostOther);
        File scratch = new File(filesDir, "scratchpad");
        addOther(scratch, "files/scratchpad", size(scratch));
        // Everything in files/ that is not games, .opendoja or scratchpad.
        File[] top = filesDir.listFiles();
        if (top != null) {
            for (File f : top) {
                String n = f.getName();
                if (n.equals("games") || n.equals(".opendoja") || n.equals("scratchpad")) {
                    continue;
                }
                addOther(f, "files/" + n, size(f));
            }
        }
        addOther(context.getCacheDir(), "cache", size(context.getCacheDir()));
        File external = context.getExternalFilesDir(null);
        if (external != null) {
            addOther(external, "Android/data/…/files", size(external));
        }
        File externalCache = context.getExternalCacheDir();
        if (externalCache != null) {
            addOther(externalCache, "Android/data/…/cache", size(externalCache));
        }
        // code_cache outside jam-dex (jam-dex is counted per game; leftovers show here).
        File codeCache = context.getCodeCacheDir();
        long jamDexMatched = 0L;
        for (Game g : games) {
            for (File f : g.cacheFiles) {
                if (codeCache.equals(f.getParentFile() == null ? null : f.getParentFile().getParentFile())) {
                    jamDexMatched += size(f);
                }
            }
        }
        addOther(codeCache, "code_cache (not linked to a game)", size(codeCache) - jamDexMatched);

        totalBytes = size(filesDir) + size(context.getCacheDir()) + size(codeCache)
                + (external != null ? size(external) : 0L)
                + (externalCache != null ? size(externalCache) : 0L);
    }

    private void addOther(File f, String label, long bytes) {
        if (bytes > 0L) {
            other.add(new Entry(f, label, bytes));
        }
    }

    private void measureLargest(Context context) {
        PriorityQueue<Entry> top = new PriorityQueue<>((a, b) -> Long.compare(a.bytes, b.bytes));
        File[] roots = {filesDir, context.getCacheDir(), context.getCodeCacheDir(),
                context.getExternalFilesDir(null), context.getExternalCacheDir()};
        File appRoot = filesDir.getParentFile();
        for (File root : roots) {
            if (root != null) {
                collectLargest(root, top, appRoot);
            }
        }
        largest.addAll(top);
        largest.sort((a, b) -> Long.compare(b.bytes, a.bytes));
    }

    private static void collectLargest(File f, PriorityQueue<Entry> top, File appRoot) {
        File[] children = f.listFiles();
        if (children == null) {
            if (f.isFile()) {
                long len = f.length();
                if (top.size() < LARGEST_COUNT || len > top.peek().bytes) {
                    top.add(new Entry(f, relative(f, appRoot), len));
                    if (top.size() > LARGEST_COUNT) {
                        top.poll();
                    }
                }
            }
            return;
        }
        for (File c : children) {
            if (!isSymlink(c)) {
                collectLargest(c, top, appRoot);
            }
        }
    }

    /** Plain-text summary to paste into a bug report. */
    String report(java.util.function.LongFunction<String> fmt) {
        StringBuilder sb = new StringBuilder();
        sb.append("Pocket DoJa storage report\nTotal: ").append(fmt.apply(totalBytes)).append("\n\nGames:\n");
        for (Game g : games) {
            sb.append("- ").append(g.name).append(" [").append(g.jam.getName()).append("]: ")
                    .append(fmt.apply(g.total()))
                    .append(" (SD ").append(fmt.apply(g.sdBytes))
                    .append(", save ").append(fmt.apply(g.saveBytes))
                    .append(", cache ").append(fmt.apply(g.cacheBytes))
                    .append(", game ").append(fmt.apply(g.gameBytes)).append(")\n");
        }
        sb.append("\nSD folders without a game:\n");
        for (Entry e : unmatchedSd) {
            sb.append("- ").append(e.label).append(": ").append(fmt.apply(e.bytes)).append('\n');
        }
        sb.append("\nOther:\n");
        for (Entry e : other) {
            sb.append("- ").append(e.label).append(": ").append(fmt.apply(e.bytes)).append('\n');
        }
        sb.append("\nLargest files:\n");
        for (Entry e : largest) {
            sb.append("- ").append(e.label).append(": ").append(fmt.apply(e.bytes)).append('\n');
        }
        return sb.toString();
    }

    /** Deletes files and folders; returns the bytes freed. */
    static long delete(List<File> targets) {
        long freed = 0L;
        for (File f : targets) {
            freed += deleteRecursive(f);
        }
        return freed;
    }

    private static long deleteRecursive(File f) {
        long freed = 0L;
        if (f.isDirectory() && !isSymlink(f)) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) {
                    freed += deleteRecursive(c);
                }
            }
        }
        long len = f.isFile() ? f.length() : 0L;
        if (f.delete()) {
            freed += len;
        }
        return freed;
    }

    static long size(File f) {
        if (f == null || !f.exists()) {
            return 0L;
        }
        if (f.isFile()) {
            return f.length();
        }
        if (isSymlink(f)) {
            return 0L;
        }
        long total = 0L;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                total += size(c);
            }
        }
        return total;
    }

    private static boolean isSymlink(File f) {
        return java.nio.file.Files.isSymbolicLink(f.toPath());
    }

    private static String relative(File f, File appRoot) {
        String path = f.getAbsolutePath();
        if (appRoot != null) {
            String root = appRoot.getAbsolutePath() + File.separator;
            if (path.startsWith(root)) {
                return path.substring(root.length());
            }
        }
        int idx = path.indexOf("/Android/data/");
        return idx >= 0 ? path.substring(idx + 1) : path;
    }

    static long sizeOf(File f) {
        return size(f);
    }

    /** Bytes of a game's save files (scratchpad, undo copy and baseline). */
    static long saveBytesFor(File jam) {
        return size(sibling(jam, ".sp")) + size(sibling(jam, ".sp.undo"))
                + size(sibling(jam, SaveBaseline.LEGACY_SUFFIX))
                + size(sibling(jam, SaveBaseline.SUFFIX));
    }

    /**
     * The SD_BIND folders of a game that no other installed game maps to.
     * Folders are named after AppName/CPName, so two versions of a game can
     * share one; a shared folder is left alone.
     */
    static List<File> sdFoldersOnlyFor(Context context, File jam) {
        File sdRoot = sdBindRoot(context);
        List<File> mine = new ArrayList<>();
        for (String name : sdFolderNames(jam)) {
            File sd = new File(sdRoot, name);
            if (sd.isDirectory() && !mine.contains(sd)) {
                mine.add(sd);
            }
        }
        if (mine.isEmpty()) {
            return mine;
        }
        File[] jams = JamAssets.gamesDir(context)
                .listFiles((dir, n) -> n.toLowerCase(Locale.ROOT).endsWith(".jam"));
        if (jams != null) {
            for (File other : jams) {
                if (other.getName().equals(jam.getName())) {
                    continue;
                }
                for (String name : sdFolderNames(other)) {
                    mine.remove(new File(sdRoot, name));
                }
            }
        }
        return mine;
    }

    private static Set<String> sdFolderNames(File jam) {
        Set<String> names = new HashSet<>();
        Properties props;
        try {
            props = JamMetadataResolver.loadJamProperties(jam.toPath());
        } catch (Exception e) {
            return names;
        }
        for (String key : new String[]{trim(props.getProperty("AppName")),
                trim(props.getProperty("CPName"))}) {
            String dirName = key == null ? null : DoJaStorageHost.sanitizeDirectoryName(key);
            if (dirName != null) {
                names.add(dirName);
            }
        }
        return names;
    }

    private static File sibling(File jam, String ext) {
        return new File(jam.getParentFile(), strip(jam.getName()) + ext);
    }

    private static String strip(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    private static String trim(String v) {
        if (v == null) {
            return null;
        }
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private static String displayName(File jam, String appName, String base) {
        File nameFile = sibling(jam, ".name.txt");
        if (nameFile.isFile()) {
            try {
                String custom = new String(java.nio.file.Files.readAllBytes(nameFile.toPath()),
                        java.nio.charset.StandardCharsets.UTF_8).trim();
                if (!custom.isEmpty()) {
                    return custom;
                }
            } catch (java.io.IOException ignored) {
            }
        }
        return appName != null ? appName : base;
    }
}
