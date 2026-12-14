package opendoja.android;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.opengl.GLSurfaceView;
import android.os.BatteryManager;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.content.ContentResolver;
import android.content.res.AssetFileDescriptor;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import opendoja.host.JamMetadataResolver;
import opendoja.host.OpenDoJaLog;

/**
 * Importing games into the library, from a folder tree picked with the
 * app's own browser (direct file access) or with the system picker (SAF).
 * Each folder with a .jam is copied into the library, keeping games that
 * share a file name, and a summary is shown at the end.
 */
final class GameImporter {
    private final HomeActivity home;

    GameImporter(HomeActivity home) {
        this.home = home;
    }

    void startBatchImport(Uri treeUri, List<DiscoveredFolder> folders) {
        android.app.ProgressDialog progress = new android.app.ProgressDialog(home);
        progress.setMessage("Importing games...");
        progress.setIndeterminate(true);
        progress.show();
        new Thread(() -> {
            ImportResult total = new ImportResult();
            for (DiscoveredFolder folder : folders) {
                ImportResult r = importJamFolder(treeUri, folder.documentId);
                total.games += r.games;
                total.skipped += r.skipped;
                total.failed += r.failed;
                total.files += r.files;
                total.errors.addAll(r.errors);
            }
            home.runOnUiThread(() -> {
                progress.dismiss();
                StringBuilder msg = new StringBuilder();
                msg.append("Imported ").append(total.games).append(" game(s)");
                if (total.skipped > 0) {
                    msg.append(", skipped ").append(total.skipped).append(" duplicate(s)");
                }
                if (total.failed > 0) {
                    msg.append(", failed ").append(total.failed);
                }
                if (!total.errors.isEmpty()) {
                    msg.append("\n").append(String.join("\n", total.errors));
                }
                Toast.makeText(home, msg.toString(),
                        total.errors.isEmpty() ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                home.refreshGames();
            });
        }).start();
    }

    List<DiscoveredFolder> scanJamFolders(Uri treeUri, String parentDocId, int depth, int[] counter) {
        List<DiscoveredFolder> result = new ArrayList<>();
        if (depth > 8 || counter[0] > 2000 || parentDocId == null) {
            return result;
        }
        ContentResolver resolver = home.getContentResolver();
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        List<String[]> dirs = new ArrayList<>();
        boolean hasJam = false;
        String firstJamDocId = null;
        try (Cursor cursor = resolver.query(childrenUri, new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
        }, null, null, null)) {
            if (cursor == null) {
                return result;
            }
            while (cursor.moveToNext()) {
                counter[0]++;
                if (counter[0] > 2000) {
                    break;
                }
                String docId = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (docId == null || name == null || mime == null) {
                    continue;
                }
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    dirs.add(new String[]{docId, name});
                } else if (name.toLowerCase().endsWith(".jam")) {
                    hasJam = true;
                    if (firstJamDocId == null) {
                        firstJamDocId = docId;
                    }
                }
            }
        } catch (Exception exception) {
            opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "scan failed", exception);
            return result;
        }
        if (hasJam) {
            String displayName = firstJamDocId != null ? readJamAppName(treeUri, firstJamDocId) : null;
            if (displayName == null || displayName.isEmpty()) {
                displayName = "Game folder";
            }
            result.add(new DiscoveredFolder(parentDocId, displayName));
        }
        for (String[] dir : dirs) {
            result.addAll(scanJamFolders(treeUri, dir[0], depth + 1, counter));
        }
        return result;
    }

    String readJamAppName(Uri treeUri, String jamDocId) {
        Uri documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, jamDocId);
        try (InputStream in = home.getContentResolver().openInputStream(documentUri)) {
            if (in == null) {
                return null;
            }
            Properties properties = new Properties();
            properties.load(in);
            String appName = properties.getProperty("AppName");
            if (appName != null && !appName.isBlank()) {
                return appName.trim();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * Imports games from the picked folder. A game is only imported when its
     * .jam, .jar and (if the jam declares SPsize) .sp files all live in that same
     * folder - i-mode titles load their assets from the scratchpad .sp file, so an
     * incomplete folder would install a broken game. Imported files are renamed to
     * a canonical shared basename so the runtime can resolve jar/sp next to the jam.
     */
    ImportResult importJamFolder(Uri treeUri, String targetDocumentId) {
        ImportResult result = new ImportResult();
        ContentResolver resolver = home.getContentResolver();
        String treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri);
        String targetId = (targetDocumentId == null || targetDocumentId.isEmpty())
                ? treeDocumentId : targetDocumentId;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetId);

        Map<String, Child> childDocs = new LinkedHashMap<>();
        try (Cursor cursor = resolver.query(children, new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
        }, null, null, null)) {
            if (cursor == null) {
                result.errors.add("?????????");
                return result;
            }
            while (cursor.moveToNext()) {
                String documentId = cursor.getString(0);
                String displayName = cursor.getString(1);
                String mimeType = cursor.getString(2);
                if (displayName == null || mimeType == null
                        || DocumentsContract.Document.MIME_TYPE_DIR.equals(mimeType)) {
                    continue;
                }
                childDocs.put(displayName.toLowerCase(), new Child(documentId, displayName));
            }
        } catch (RuntimeException exception) {
            opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "folder listing failed", exception);
            result.errors.add("?????????: " + exception.getMessage());
            return result;
        }

        List<String> jamNames = namesEndingIn(childDocs, ".jam");
        if (jamNames.isEmpty()) {
            result.errors.add("?????????.jam ??");
            return result;
        }
        List<String> jarNames = namesEndingIn(childDocs, ".jar");

        // destName(lower) -> source child; canonical names keep jam/jar/sp resolvable.
        Map<String, Child> toCopy = new LinkedHashMap<>();
        for (String jamName : jamNames) {
            String base = HomeActivity.stripExtension(jamName);
            // Duplicate detection: skip if a game with the same jam name is already imported.
            File existingJam = new File(JamAssets.gamesDir(home), jamName.toLowerCase(java.util.Locale.ROOT));
            if (existingJam.exists()) {
                result.skipped++;
                result.errors.add(jamName + ": already imported, skipped");
                continue;
            }
            List<String> reasons = new ArrayList<>();

            String jarName = findChild(childDocs, base + ".jar");
            if (jarName == null) {
                if (jarNames.isEmpty()) {
                    reasons.add("?? .jar");
                } else if (jarNames.size() == 1) {
                    jarName = jarNames.get(0);
                } else {
                    reasons.add("???? .jam ????.jar");
                }
            }

            // Also check sp/ subfolder for .sp files
            String spFolderId = null;
            for (Map.Entry<String, Child> e : childDocs.entrySet()) {
                if (e.getKey().equalsIgnoreCase("sp")) {
                    spFolderId = e.getValue().documentId;
                    break;
                }
            }
            if (spFolderId != null) {
                Uri spChildren = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, spFolderId);
                try (Cursor spCursor = resolver.query(spChildren, new String[]{
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                }, null, null, null)) {
                    if (spCursor != null) {
                        while (spCursor.moveToNext()) {
                            String spDocId = spCursor.getString(0);
                            String spName = spCursor.getString(1);
                            if (spName != null && spName.toLowerCase().endsWith(".sp")) {
                                childDocs.put(("sp/" + spName).toLowerCase(), new Child(spDocId, spName));
                            }
                        }
                    }
                }
            }
            String spName = findChild(childDocs, base + ".sp");
            if (spName == null) {
                spName = findChild(childDocs, "sp/" + base + ".sp");
            }
            if (spName == null && jamDeclaresScratchpad(treeUri, childDocs.get(jamName.toLowerCase()))) {
                reasons.add("Invalid .sp next to jam or missing SPsize");
            }

            if (!reasons.isEmpty()) {
                result.failed++;
                result.errors.add(jamName + ": " + String.join(", ", reasons));
                continue;
            }

            toCopy.put(jamName.toLowerCase(), childDocs.get(jamName.toLowerCase()));
            toCopy.put((base + ".jar").toLowerCase(), childDocs.get(jarName.toLowerCase()));
            if (spName != null) {
                toCopy.put((base + ".sp").toLowerCase(), childDocs.get(spName.toLowerCase()));
            }
            result.games++;
        }

        if (toCopy.isEmpty()) {
            return result;
        }

        File gamesDir = JamAssets.gamesDir(home);
        for (Map.Entry<String, Child> entry : toCopy.entrySet()) {
            String destName = entry.getKey();
            Child source = entry.getValue();
            Uri documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, source.documentId);
            try (InputStream in = resolver.openInputStream(documentUri);
                 OutputStream out = new FileOutputStream(new File(gamesDir, destName))) {
                if (in == null) {
                    result.errors.add("???? " + source.displayName);
                    continue;
                }
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                result.files++;
            } catch (IOException | SecurityException exception) {
                opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "cannot import " + source.displayName, exception);
                result.failed++;
                result.errors.add("????: " + source.displayName);
                continue;
            }
        }
        // Keep a pristine copy of each imported scratchpad so a later corrupt or
        // network-gated .sp can be restored without re-importing the game.
        for (String destName : toCopy.keySet()) {
            if (!destName.endsWith(".sp")) {
                continue;
            }
            File live = new File(gamesDir, destName);
            File snapshot = new File(gamesDir, destName + ".orig");
            if (live.exists() && !snapshot.exists()) {
                try {
                    java.nio.file.Files.copy(live.toPath(), snapshot.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }
            }
        }
        return result;
    }

    boolean jamDeclaresScratchpad(Uri treeUri, Child jamChild) {
        if (jamChild == null) {
            return true;
        }
        Uri documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, jamChild.documentId);
        try (InputStream in = home.getContentResolver().openInputStream(documentUri)) {
            if (in == null) {
                return true;
            }
            Properties properties = new Properties();
            properties.load(in);
            String spSize = properties.getProperty("SPsize");
            return spSize != null && !spSize.isBlank();
        } catch (IOException | RuntimeException exception) {
            opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "cannot read jam properties of " + jamChild.displayName, exception);
            // Be strict: when in doubt the game needs its .sp next to the .jam.
            return true;
        }
    }

    static List<String> namesEndingIn(Map<String, Child> childDocs, String suffix) {
        List<String> names = new ArrayList<>();
        for (Child child : childDocs.values()) {
            if (child.displayName.toLowerCase().endsWith(suffix)) {
                names.add(child.displayName);
            }
        }
        return names;
    }

    static String findChild(Map<String, Child> childDocs, String lowerName) {
        Child child = childDocs.get(lowerName.toLowerCase());
        return child == null ? null : child.displayName;
    }

    static final class DiscoveredFolder {
        final String documentId;
        final String displayName;

        DiscoveredFolder(String documentId, String displayName) {
            this.documentId = documentId;
            this.displayName = displayName;
        }
    }

    static final class Child {
        final String documentId;
        final String displayName;

        Child(String documentId, String displayName) {
            this.documentId = documentId;
            this.displayName = displayName;
        }
    }

    void startBatchImportFromFiles(File root) {
        android.app.ProgressDialog scanning = new android.app.ProgressDialog(home);
        scanning.setMessage(home.getString(R.string.import_scanning));
        scanning.setIndeterminate(true);
        scanning.setCancelable(false);
        scanning.show();
        new Thread(() -> {
            ScanProgress progress = new ScanProgress();
            List<File> folders = new ArrayList<>();
            scanJamFoldersFiles(root, 0, progress, folders, scanning);
            home.runOnUiThread(() -> {
                scanning.dismiss();
                if (folders.isEmpty()) {
                    new AlertDialog.Builder(home)
                            .setTitle(R.string.import_none_title)
                            .setMessage(R.string.import_none)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                    return;
                }
                new AlertDialog.Builder(home)
                        .setTitle(home.getString(R.string.import_found_title, progress.games))
                        .setMessage(home.getString(R.string.import_found_message,
                                progress.games, folders.size()))
                        .setPositiveButton(R.string.import_action, (dialog, which) ->
                                runBatchImport(folders, progress.games))
                        .setNegativeButton(R.string.cancel, null)
                        .show();
            });
        }).start();
    }

    void runBatchImport(List<File> folders, int expected) {
        android.app.ProgressDialog progress = new android.app.ProgressDialog(home);
        progress.setMessage(home.getString(R.string.importing, 0, expected));
        progress.setIndeterminate(true);
        progress.setCancelable(false);
        progress.show();
        new Thread(() -> {
            ImportResult total = new ImportResult();
            int done = 0;
            for (File folder : folders) {
                ImportResult r = importJamFolderFromFile(folder);
                total.games += r.games;
                total.skipped += r.skipped;
                total.failed += r.failed;
                total.files += r.files;
                total.errors.addAll(r.errors);
                done += r.games + r.skipped + r.failed;
                int shown = Math.min(done, expected);
                home.runOnUiThread(() -> progress.setMessage(home.getString(R.string.importing, shown, expected)));
            }
            home.runOnUiThread(() -> {
                progress.dismiss();
                showImportSummary(total);
                home.refreshGames();
            });
        }).start();
    }

    void showImportSummary(ImportResult total) {
        StringBuilder msg = new StringBuilder();
        msg.append(home.getString(R.string.import_summary_imported, total.games));
        if (total.skipped > 0) {
            msg.append('\n').append(home.getString(R.string.import_summary_skipped, total.skipped));
        }
        if (total.failed > 0) {
            msg.append('\n').append(home.getString(R.string.import_summary_failed, total.failed));
        }
        if (!total.errors.isEmpty()) {
            msg.append("\n\n");
            int shown = Math.min(total.errors.size(), 40);
            for (int i = 0; i < shown; i++) {
                msg.append("• ").append(total.errors.get(i)).append('\n');
            }
            if (total.errors.size() > shown) {
                msg.append("…");
            }
        }
        new AlertDialog.Builder(home)
                .setTitle(R.string.import_done_title)
                .setMessage(msg.toString().trim())
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    static final class ScanProgress {
        int folders;
        int games;
        long lastUpdate;
    }

    void scanJamFoldersFiles(File dir, int depth, ScanProgress progress, List<File> result,
                                     android.app.ProgressDialog dialog) {
        if (dir == null || depth > 24) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        progress.folders++;
        int jams = 0;
        List<File> subdirs = new ArrayList<>();
        for (File c : children) {
            String name = c.getName();
            if (name.startsWith(".")) continue;
            if (c.isDirectory()) {
                // Other apps' private folders cannot be read on recent Android.
                if (name.equals("data") || name.equals("obb")) {
                    File parent = c.getParentFile();
                    if (parent != null && parent.getName().equals("Android")) continue;
                }
                subdirs.add(c);
            } else if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".jam")) {
                jams++;
            }
        }
        if (jams > 0) {
            result.add(dir);
            progress.games += jams;
        }
        long now = android.os.SystemClock.uptimeMillis();
        if (now - progress.lastUpdate > 250) {
            progress.lastUpdate = now;
            int games = progress.games;
            int folders = progress.folders;
            home.runOnUiThread(() -> dialog.setMessage(
                    home.getString(R.string.import_scanning_progress, games, folders)));
        }
        subdirs.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File d : subdirs) scanJamFoldersFiles(d, depth + 1, progress, result, dialog);
    }

    ImportResult importJamFolderFromFile(File folder) {
        ImportResult result = new ImportResult();
        File[] children = folder.listFiles();
        if (children == null) {
            result.errors.add("cannot list folder");
            return result;
        }
        Map<String, File> childFiles = new LinkedHashMap<>();
        File spDir = null;
        List<String> jamNames = new ArrayList<>();
        List<String> jarNames = new ArrayList<>();
        for (File c : children) {
            if (c.isDirectory()) {
                if (c.getName().equalsIgnoreCase("sp")) spDir = c;
            } else {
                childFiles.put(c.getName().toLowerCase(java.util.Locale.ROOT), c);
                String lower = c.getName().toLowerCase(java.util.Locale.ROOT);
                if (lower.endsWith(".jam")) jamNames.add(c.getName());
                if (lower.endsWith(".jar")) jarNames.add(c.getName());
            }
        }
        if (jamNames.isEmpty()) {
            result.errors.add("no .jam in folder");
            return result;
        }

        Map<String, File> toCopy = new LinkedHashMap<>();
        for (String jamName : jamNames) {
            String base = HomeActivity.stripExtension(jamName);
            List<String> reasons = new ArrayList<>();
            String jarName = null;
            File jarFile = childFiles.get((base + ".jar").toLowerCase(java.util.Locale.ROOT));
            if (jarFile != null) {
                jarName = jarFile.getName();
            } else if (jarNames.isEmpty()) {
                reasons.add(home.getString(R.string.import_err_missing_jar));
            } else if (jarNames.size() == 1) {
                jarName = jarNames.get(0);
            } else {
                reasons.add(home.getString(R.string.import_err_multi_jar));
            }

            File spSrc = childFiles.get((base + ".sp").toLowerCase(java.util.Locale.ROOT));
            if (spSrc == null && spDir != null) {
                File[] spEntries = spDir.listFiles();
                if (spEntries != null) {
                    for (File spCandidate : spEntries) {
                        if (spCandidate.isFile() && spCandidate.getName().equalsIgnoreCase(base + ".sp")) {
                            spSrc = spCandidate;
                            break;
                        }
                    }
                }
                if (spSrc == null) {
                    File cand = new File(spDir, base + ".sp");
                    if (cand.isFile()) spSrc = cand;
                }
            }
            boolean spDeclared = jamDeclaresScratchpadFromFile(new File(folder, jamName));
            if (spDeclared && spSrc == null) {
                reasons.add(home.getString(R.string.import_err_missing_sp));
            }

            if (!reasons.isEmpty()) {
                result.failed++;
                result.errors.add(jamName + ": " + String.join(", ", reasons));
                continue;
            }

            File jamSrc = childFiles.get(jamName.toLowerCase(java.util.Locale.ROOT));
            File jf = jarName == null ? null : childFiles.get(jarName.toLowerCase(java.util.Locale.ROOT));
            // Collections reuse short file names for different games (d.jam,
            // 0000.jam...): keep each one under a free name instead of
            // treating it as already imported.
            String destBase = freeLibraryBase(base, jamSrc, jf);
            if (destBase == null) {
                result.skipped++;
                continue;
            }
            toCopy.put(destBase + ".jam", jamSrc);
            if (jf != null) toCopy.put(destBase + ".jar", jf);
            if (spSrc != null) {
                toCopy.put(destBase + ".sp", spSrc);
            }
            result.games++;
        }

        if (toCopy.isEmpty()) return result;

        File gamesDir = JamAssets.gamesDir(home);
        for (Map.Entry<String, File> entry : toCopy.entrySet()) {
            String destName = entry.getKey();
            File src = entry.getValue();
            try (java.io.InputStream in = new java.io.FileInputStream(src);
                 java.io.OutputStream out = new java.io.FileOutputStream(new File(gamesDir, destName))) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
                result.files++;
            } catch (java.io.IOException | SecurityException exception) {
                opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "cannot import " + src.getName(), exception);
                result.failed++;
                result.errors.add(home.getString(R.string.import_err_copy, src.getName()));
            }
        }
        // Remember where each game came from: the folder names often say which
        // phone it was dumped from, which the library uses to group it.
        for (String destName : toCopy.keySet()) {
            if (destName.endsWith(".jam")) {
                File imported = new File(gamesDir, destName);
                if (imported.isFile()) {
                    LibraryStats.setSource(imported, folder.getAbsolutePath());
                }
            }
        }
        return result;
    }

    /**
     * Library base name to import a game under: its own name when free, else
     * name_2, name_3... Returns null when a game with that name already in the
     * library is this same game (same .jam text and same .jar size).
     */
    String freeLibraryBase(String base, File jamSrc, File jarSrc) {
        File gamesDir = JamAssets.gamesDir(home);
        String lower = base.toLowerCase(java.util.Locale.ROOT);
        for (int n = 1; n < 1000; n++) {
            String candidate = n == 1 ? lower : lower + "_" + n;
            File existing = new File(gamesDir, candidate + ".jam");
            if (!existing.exists()) {
                return candidate;
            }
            if (sameGame(existing, new File(gamesDir, candidate + ".jar"), jamSrc, jarSrc)) {
                return null;
            }
        }
        return null;
    }

    static boolean sameGame(File jamA, File jarA, File jamB, File jarB) {
        try {
            if (jamB == null || !java.util.Arrays.equals(
                    java.nio.file.Files.readAllBytes(jamA.toPath()),
                    java.nio.file.Files.readAllBytes(jamB.toPath()))) {
                return false;
            }
        } catch (IOException e) {
            return false;
        }
        long a = jarA.isFile() ? jarA.length() : -1L;
        long b = jarB != null && jarB.isFile() ? jarB.length() : -1L;
        return a == b;
    }

    boolean jamDeclaresScratchpadFromFile(File jamFile) {
        try (java.io.InputStream in = new java.io.FileInputStream(jamFile)) {
            Properties p = new Properties();
            p.load(in);
            String spSize = p.getProperty("SPsize");
            return spSize != null && !spSize.isBlank();
        } catch (Exception e) {
            return true;
        }
    }

    // Handle pending custom import after returning from settings (Android 11+).
    // (onResume hook added separately.)

    static final class ImportResult {
        int games;
        int files;
        int skipped;
        int failed;
        final List<String> errors = new ArrayList<>();
    }
}
