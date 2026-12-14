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
 * Moving a game's data in and out: exporting and importing its saves as a
 * .pdsave archive, and copying a folder of SD-card data into the game's SD
 * folder. Uses the app's own pickers, or the system ones (SAF) when direct
 * storage access cannot be granted.
 */
final class GameDataTransfer {
    private final HomeActivity home;

    GameDataTransfer(HomeActivity home) {
        this.home = home;
    }

    void startExportSave(HomeActivity.GameEntry game) {
        // Built-in folder picker first: it is fully D-pad navigable. The
        // system CREATE_DOCUMENT screen is only a fallback for devices where
        // direct shared-storage access cannot be granted.
        home.runWithStorageAccess(true,
                () -> exportSaveCustom(game),
                () -> launchSafExportSave(game));
    }

    void exportSaveCustom(HomeActivity.GameEntry game) {
        CustomFilePicker.pickFolder(home, "Choose export folder", dir -> {
            final HomeActivity.GameEntry target = game;
            new Thread(() -> {
                try {
                    File out = new File(dir, HomeActivity.stripExtension(target.jam.getName()) + ".pdsave");
                    exportSaveToUri(target, Uri.fromFile(out));
                    home.runOnUiThread(() -> Toast.makeText(home,
                            "Save exported to " + out.getAbsolutePath(), Toast.LENGTH_LONG).show());
                } catch (Exception exception) {
                    home.runOnUiThread(() -> Toast.makeText(home,
                            "Export failed: " + exception.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        });
    }

    void launchSafExportSave(HomeActivity.GameEntry game) {
        home.pendingSaveGame = game;
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/zip");
            intent.putExtra(Intent.EXTRA_TITLE,
                    HomeActivity.stripExtension(game.jam.getName()) + ".pdsave");
            home.startActivityForResult(intent, HomeActivity.REQUEST_EXPORT_SAVE);
        } catch (Exception exception) {
            home.pendingSaveGame = null;
            Toast.makeText(home, "No system file picker available", Toast.LENGTH_LONG).show();
        }
    }

    void startImportSave(HomeActivity.GameEntry game) {
        // Built-in file picker (filtered to save archives); fall back to the
        // system OPEN_DOCUMENT screen when direct storage is unavailable.
        home.runWithStorageAccess(false,
                () -> importSaveCustom(game),
                () -> launchSafImportSave(game));
    }

    void importSaveCustom(HomeActivity.GameEntry game) {
        CustomFilePicker.pickFile(home, "Select save file", new String[]{".pdsave", ".zip"}, file -> {
            final HomeActivity.GameEntry target = game;
            new Thread(() -> {
                try {
                    importSaveFromUri(target, Uri.fromFile(file));
                    home.runOnUiThread(() -> Toast.makeText(home, "Save imported", Toast.LENGTH_SHORT).show());
                } catch (Exception exception) {
                    home.runOnUiThread(() -> Toast.makeText(home,
                            "Import failed: " + exception.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        });
    }

    void launchSafImportSave(HomeActivity.GameEntry game) {
        home.pendingSaveGame = game;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            home.startActivityForResult(intent, HomeActivity.REQUEST_IMPORT_SAVE);
        } catch (Exception exception) {
            home.pendingSaveGame = null;
            Toast.makeText(home, "No system file picker available", Toast.LENGTH_LONG).show();
        }
    }

    void exportSaveToUri(HomeActivity.GameEntry game, Uri uri) throws Exception {
        File jam = game.jam;
        String base = HomeActivity.stripExtension(jam.getName());
        File sp = HomeActivity.siblingFile(jam, ".sp");

        opendoja.host.LaunchConfig config = null;
        try {
            config = opendoja.host.JamLauncher.buildLaunchConfig(
                    java.nio.file.Paths.get(jam.getAbsolutePath()), false, java.nio.file.Paths.get(home.getFilesDir().getAbsolutePath()).resolve("scratchpad"));
        } catch (Exception ignored) {
        }
        String namespace = null;
        if (config != null) {
            String raw = config.sourceUrl();
            if (raw == null || raw.isBlank()) {
                raw = config.applicationClass() == null ? null : config.applicationClass().getName();
            }
            if (raw == null || raw.isBlank()) {
                raw = config.parameters().get("AppName");
            }
            if (raw != null && !raw.isBlank()) {
                namespace = java.util.UUID.nameUUIDFromBytes(
                        raw.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
            }
        }

        java.util.List<String[]> entries = new java.util.ArrayList<>(); // relPath, absPath
        if (sp.exists()) {
            entries.add(new String[]{"games/" + base + ".sp", sp.getAbsolutePath()});
        }
        File scratchDir = new File(home.getFilesDir(), "scratchpad");
        if (scratchDir.isDirectory() && namespace != null) {
            final String ns = namespace;
            File[] files = scratchDir.listFiles((d, n) ->
                    n.startsWith("sp-" + ns + "-") && n.endsWith(".bin"));
            if (files != null) {
                for (File f : files) {
                    entries.add(new String[]{"scratchpad/" + f.getName(), f.getAbsolutePath()});
                }
            }
        }

        // SD storage scope (best effort)
        String scopeKey = null;
        String scopeDisplayName = null;
        if (config != null) {
            scopeKey = config.sourceUrl();
            if (scopeKey == null || scopeKey.isBlank()) {
                scopeKey = config.applicationClass() == null ? null : config.applicationClass().getName();
            }
            if (scopeKey == null || scopeKey.isBlank()) {
                scopeKey = config.parameters().get("AppName");
            }
            scopeDisplayName = config.parameters().get("AppName");
            if (scopeDisplayName == null || scopeDisplayName.isBlank()) {
                scopeDisplayName = config.applicationClass() == null ? null
                        : config.applicationClass().getSimpleName();
            }
        }
        if (scopeKey != null && !scopeKey.isBlank()) {
            String stableId = java.util.UUID.nameUUIDFromBytes(
                    scopeKey.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString()
                    .replace("-", "").toLowerCase(java.util.Locale.ROOT);
            File bindingRoot = new File(home.getFilesDir(), ".opendoja/storage/ext0");
            java.util.List<String> candidateDirs = new java.util.ArrayList<>();
            String sanitized = scopeDisplayName == null ? null : scopeDisplayName.trim();
            if (sanitized != null && !sanitized.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (char ch : sanitized.toCharArray()) {
                    if (Character.isLetterOrDigit(ch) || ch == '-' || ch == '_' || ch == '.') {
                        sb.append(ch);
                    } else {
                        sb.append('_');
                    }
                }
                candidateDirs.add(sb.toString());
            }
            candidateDirs.add("app-" + stableId);
            if (bindingRoot.isDirectory()) {
                for (String cand : candidateDirs) {
                    File scopeDir = new File(bindingRoot, cand);
                    if (scopeDir.isDirectory()) {
                        collectFiles(scopeDir, scopeDir, "storage/ext0/" + cand, entries);
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            throw new IOException("No save data found for home game");
        }

        java.util.Properties manifest = new java.util.Properties();
        manifest.setProperty("pocketdoja.save.version", "1");
        manifest.setProperty("game.baseName", base);
        manifest.setProperty("game.jamName", jam.getName());
        manifest.setProperty("game.displayName", game.displayName == null ? "" : game.displayName);
        if (namespace != null) manifest.setProperty("legacy.namespace", namespace);

        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(baos);
        // manifest
        java.util.zip.ZipEntry me = new java.util.zip.ZipEntry("manifest.properties");
        zos.putNextEntry(me);
        java.io.ByteArrayOutputStream mbos = new java.io.ByteArrayOutputStream();
        manifest.store(mbos, null);
        zos.write(mbos.toByteArray());
        zos.closeEntry();
        for (String[] e : entries) {
            File src = new File(e[1]);
            if (!src.isFile()) continue;
            java.util.zip.ZipEntry ze = new java.util.zip.ZipEntry(e[0]);
            zos.putNextEntry(ze);
            java.io.FileInputStream fis = new java.io.FileInputStream(src);
            byte[] buf = new byte[8192];
            int r;
            while ((r = fis.read(buf)) > 0) zos.write(buf, 0, r);
            fis.close();
            zos.closeEntry();
        }
        zos.finish();
        zos.close();

        try (java.io.OutputStream out = home.getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("Cannot open destination");
            baos.writeTo(out);
            out.flush();
        }
    }

    void collectFiles(File root, File dir, String prefix, java.util.List<String[]> entries) {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File c : children) {
            if (c.isDirectory()) {
                collectFiles(root, c, prefix + "/" + c.getName(), entries);
            } else if (c.isFile()) {
                entries.add(new String[]{prefix + "/" + c.getName(), c.getAbsolutePath()});
            }
        }
    }

    void importSaveFromUri(HomeActivity.GameEntry game, Uri uri) throws Exception {
        File jam = game.jam;
        String base = HomeActivity.stripExtension(jam.getName());
        java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(home.getContentResolver().openInputStream(uri));
        java.util.Properties manifest = null;
        java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
        java.util.zip.ZipEntry entry;
        while ((entry = zis.getNextEntry()) != null) {
            if (entry.isDirectory()) { zis.closeEntry(); continue; }
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = zis.read(buf)) > 0) bos.write(buf, 0, r);
            if ("manifest.properties".equals(entry.getName())) {
                manifest = new java.util.Properties();
                manifest.load(new java.io.ByteArrayInputStream(bos.toByteArray()));
            } else {
                files.put(entry.getName(), bos.toByteArray());
            }
            zis.closeEntry();
        }
        zis.close();
        if (manifest == null) {
            throw new IOException("Invalid save file (missing manifest)");
        }
        String savedBase = manifest.getProperty("game.baseName");
        if (savedBase == null || !savedBase.equals(base)) {
            throw new IOException("Save file is for a different game");
        }
        String savedJam = manifest.getProperty("game.jamName");
        if (savedJam != null && !savedJam.isEmpty() && !savedJam.equals(jam.getName())) {
            throw new IOException("Save file is for a different game");
        }

        // Extract files
        for (java.util.Map.Entry<String, byte[]> fe : files.entrySet()) {
            String rel = fe.getKey();
            if (rel.contains("..")) throw new IOException("Invalid entry path");
            File target;
            if (rel.startsWith("games/")) {
                target = new File(JamAssets.gamesDir(home), rel.substring("games/".length()));
            } else if (rel.startsWith("scratchpad/")) {
                target = new File(home.getFilesDir(), rel);
            } else if (rel.startsWith("storage/ext0/") || rel.startsWith(".opendoja/")) {
                // normalize
                String path = rel;
                if (path.startsWith("storage/")) {
                    path = ".opendoja/" + path;
                }
                target = new File(home.getFilesDir(), path);
            } else if (rel.startsWith(".opendoja/")) {
                target = new File(home.getFilesDir(), rel);
            } else {
                // skip unknown
                continue;
            }
            File parent = target.getParentFile();
            if (parent != null) parent.mkdirs();
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(target)) {
                fos.write(fe.getValue());
            }
        }
        // A freshly imported save must not be rolled back by a journal left over from the
        // session that corrupted the old save.
        try {
            File undo = new File(JamAssets.gamesDir(home), base + ".sp.undo");
            if (undo.exists()) {
                undo.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Import a game's external SD-card data (e.g. a "sdcarddata" folder) into its SD folder. */
    void pickSdDataFolder(HomeActivity.GameEntry game) {
        pickSdFolderCustom(game.jam);
    }

    void pickSdFolderCustom(File jam) {
        // Built-in folder picker, same UI and D-pad support as the other flows.
        home.runWithStorageAccess(false,
                () -> pickSdFolderDirect(jam),
                () -> launchSafSdData(jam));
    }

    void pickSdFolderDirect(File jam) {
        CustomFilePicker.pickFolder(home, "Select SD data folder", dir -> {
            final File jamFile = jam;
            new Thread(() -> {
                try {
                    String appName = readJamAppName(jamFile);
                    if (appName == null) {
                        appName = HomeActivity.stripExtension(jamFile.getName());
                    }
                    File target = new File(home.getFilesDir(),
                            ".opendoja/storage/ext0/SD_BIND/" + sanitizeSdName(appName));
                    if (!target.exists() && !target.mkdirs()) {
                        throw new java.io.IOException("cannot create " + target);
                    }
                    File source = new File(dir, "sdcarddata");
                    if (!source.isDirectory()) {
                        source = dir;
                    }
                    int count = copyDirectoryTo(source, target);
                    final int copied = count;
                    home.diagnostics.writeExternalReport("pocketdoja-sd-import.txt",
                            "source=File\ndir=" + dir.getAbsolutePath()
                                    + "\nusedSource=" + source.getAbsolutePath()
                                    + "\ntarget=" + target.getAbsolutePath()
                                    + "\ncopied=" + count + "\n");
                    home.runOnUiThread(() -> {
                        Toast.makeText(home,
                                "Imported " + copied + " SD file(s) into " + target.getAbsolutePath(),
                                Toast.LENGTH_LONG).show();
                        if (copied == 0) {
                            Toast.makeText(home,
                                    "No files found in that folder (select the folder containing the .BIN files).",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (Throwable throwable) {
                    home.runOnUiThread(() -> Toast.makeText(home,
                            "SD data import failed: " + throwable.getMessage(), Toast.LENGTH_LONG).show());
                }
            }).start();
        });
    }

    void launchSafSdData(File jam) {
        home.pendingSdDataGame = jam;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            home.startActivityForResult(intent, HomeActivity.REQUEST_IMPORT_SD_DATA);
        } catch (Exception exception) {
            home.pendingSdDataGame = null;
            Toast.makeText(home, "No system folder picker available", Toast.LENGTH_LONG).show();
        }
    }

    static int copyDirectoryTo(File sourceDir, File destDir) throws java.io.IOException {
        destDir.mkdirs();
        File[] children = sourceDir.listFiles();
        if (children == null) {
            return 0;
        }
        int copied = 0;
        for (File child : children) {
            File out = new File(destDir, child.getName());
            if (child.isDirectory()) {
                copied += copyDirectoryTo(child, out);
            } else {
                try (java.io.InputStream in = new java.io.FileInputStream(child);
                     java.io.OutputStream os = new java.io.FileOutputStream(out)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) > 0) {
                        os.write(buffer, 0, read);
                    }
                    copied++;
                }
            }
        }
        return copied;
    }

    static String readJamAppName(File jam) {
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(jam))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int eq = line.indexOf('=');
                if (eq > 0 && line.substring(0, eq).trim().equalsIgnoreCase("AppName")) {
                    String value = line.substring(eq + 1).trim();
                    return value.isEmpty() ? null : value;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    static String sanitizeSdName(String value) {
        StringBuilder builder = new StringBuilder();
        boolean replaced = false;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '-' || ch == '.') {
                builder.append(ch);
                replaced = false;
            } else if (!replaced) {
                builder.append('_');
                replaced = true;
            }
        }
        String sanitized = builder.toString();
        return sanitized.isEmpty() ? "app" : sanitized;
    }

    /** Finds a child directory named "sdcarddata" (so picking the game folder still works). */
    String findSdcardDataChild(Uri treeUri, String parentDocId) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        try (android.database.Cursor cursor = home.getContentResolver().query(children, new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null)) {
            if (cursor == null) {
                return null;
            }
            while (cursor.moveToNext()) {
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)
                        && name != null && name.equalsIgnoreCase("sdcarddata")) {
                    return cursor.getString(0);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    static int countFiles(File dir) {
        File[] children = dir.listFiles();
        if (children == null) {
            return 0;
        }
        int count = 0;
        for (File child : children) {
            count += child.isDirectory() ? countFiles(child) : 1;
        }
        return count;
    }

    static void appendFileNames(StringBuilder sb, File dir, int max) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        java.util.Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        int shown = 0;
        for (File child : children) {
            if (shown >= max) {
                sb.append("    ...\n");
                break;
            }
            sb.append("    ").append(child.isDirectory() ? child.getName() + "/" : child.getName()).append('\n');
            shown++;
        }
    }

    int copyTreeToDir(Uri treeUri, String parentDocId, File destDir, int depth) throws Exception {
        if (depth > 8) {
            return 0;
        }
        destDir.mkdirs();
        int copied = 0;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        try (android.database.Cursor cursor = home.getContentResolver().query(children, new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null)) {
            if (cursor == null) {
                return 0;
            }
            while (cursor.moveToNext()) {
                String docId = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (name == null || name.isEmpty()) {
                    continue;
                }
                File out = new File(destDir, name);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    copied += copyTreeToDir(treeUri, docId, out, depth + 1);
                } else {
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    try (java.io.InputStream in = home.getContentResolver().openInputStream(docUri);
                         java.io.OutputStream os = new java.io.FileOutputStream(out)) {
                        if (in != null) {
                            byte[] buffer = new byte[8192];
                            int read;
                            while ((read = in.read(buffer)) > 0) {
                                os.write(buffer, 0, read);
                            }
                            copied++;
                        }
                    }
                }
            }
        }
        return copied;
    }

}
