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
 * In-app diagnostics for the home screen: a CPU/memory report shared from
 * the menu, copies of the runtime log, small text reports in Downloads, and
 * the start-up trim of logs left oversized by old versions.
 */
final class Diagnostics {
    private final HomeActivity home;

    Diagnostics(HomeActivity home) {
        this.home = home;
    }

    // ---- In-app diagnostics (no adb/terminal needed) ----

    static final class TaskCpu {
        final String name;
        final long ticks;

        TaskCpu(String name, long ticks) {
            this.name = name;
            this.ticks = ticks;
        }
    }

    void captureDiagnostics() {
        android.widget.Toast.makeText(home, "Sampling CPU for 2s...", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String report;
            java.io.File out = null;
            java.io.File logOut = null;
            try {
                report = buildDiagnosticsReport();
                out = writeDiagnostics(report);
                logOut = copyRuntimeLog();
            } catch (Throwable throwable) {
                report = "diagnostics failed: " + throwable;
            }
            final String finalReport = report;
            final java.io.File finalOut = out;
            final java.io.File finalLogOut = logOut;
            home.runOnUiThread(() -> {
                if (finalOut != null) {
                    String message = "Saved: " + finalOut.getAbsolutePath();
                    if (finalLogOut != null) {
                        message += "\nlog: " + finalLogOut.getAbsolutePath();
                    }
                    android.widget.Toast.makeText(home,
                            message, android.widget.Toast.LENGTH_LONG).show();
                }
                try {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_SUBJECT, "PocketDoJa diagnostics");
                    send.putExtra(Intent.EXTRA_TEXT, finalReport);
                    home.startActivity(Intent.createChooser(send, "Share diagnostics"));
                } catch (Throwable ignored) {
                }
            });
        }, "opendoja-diagnostics").start();
    }

    String buildDiagnosticsReport() throws Exception {
        StringBuilder sb = new StringBuilder(16384);
        sb.append("PocketDoJa diagnostics\n");
        sb.append("build: ").append(HomeActivity.DIAG_BUILD).append('\n');
        sb.append("time: ").append(new java.util.Date()).append('\n');
        try {
            android.content.pm.PackageInfo info = home.getPackageManager()
                    .getPackageInfo(home.getPackageName(), 0);
            sb.append("installed: ").append(new java.util.Date(info.lastUpdateTime))
                    .append(" versionCode=").append(info.versionCode)
                    .append(" versionName=").append(info.versionName).append('\n');
        } catch (Throwable ignored) {
        }
        Runtime rt = Runtime.getRuntime();
        long mb = 1024L * 1024L;
        sb.append("memory: used=").append((rt.totalMemory() - rt.freeMemory()) / mb)
                .append("MB total=").append(rt.totalMemory() / mb)
                .append("MB max=").append(rt.maxMemory() / mb).append("MB\n");
        sb.append("java threads: ").append(Thread.getAllStackTraces().size()).append('\n');

        java.util.Map<String, TaskCpu> before = readProcTasks();
        Thread.sleep(2000L);
        java.util.Map<String, TaskCpu> after = readProcTasks();
        long totalDelta = 0L;
        java.util.List<long[]> deltas = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.List<String> tids = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, TaskCpu> entry : after.entrySet()) {
            TaskCpu now = entry.getValue();
            TaskCpu then = before.get(entry.getKey());
            long delta = now.ticks - (then == null ? 0L : then.ticks);
            if (delta < 0L) {
                delta = 0L;
            }
            totalDelta += delta;
            deltas.add(new long[]{delta});
            names.add(now.name);
            tids.add(entry.getKey());
        }
        Integer[] order = new Integer[deltas.size()];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Long.compare(deltas.get(b)[0], deltas.get(a)[0]));
        sb.append(String.format(java.util.Locale.US, "total process CPU over 2s: %.1f%%%n", totalDelta / 2.0));
        sb.append("per-thread CPU (top 25):\n");
        for (int i = 0; i < Math.min(25, order.length); i++) {
            int idx = order[i];
            sb.append(String.format(java.util.Locale.US, "  %6.1f%%  %s (tid=%s)%n",
                    deltas.get(idx)[0] / 2.0, names.get(idx), tids.get(idx)));
        }

        // Stack traces of the busiest threads, so leftover game loops can be identified.
        // Match by name (the /proc tid is the native id and does not reliably equal
        // Thread.getId() on Android).
        java.util.Map<Thread, StackTraceElement[]> stacks = Thread.getAllStackTraces();
        java.util.Map<String, Thread> byName = new java.util.HashMap<>();
        for (Thread thread : stacks.keySet()) {
            byName.putIfAbsent(thread.getName(), thread);
        }
        sb.append("\nhot thread stacks:\n");
        for (int i = 0; i < Math.min(8, order.length); i++) {
            int idx = order[i];
            if (deltas.get(idx)[0] < 20L) {
                continue;
            }
            String comm = names.get(idx);
            Thread thread = byName.get(comm);
            if (thread == null) {
                for (Thread candidate : stacks.keySet()) {
                    String name = candidate.getName();
                    if (name.startsWith(comm) || comm.startsWith(name)) {
                        thread = candidate;
                        break;
                    }
                }
            }
            sb.append("--- ").append(comm).append(" tid=").append(tids.get(idx)).append('\n');
            StackTraceElement[] trace = thread != null ? stacks.get(thread) : null;
            if (trace == null || trace.length == 0) {
                sb.append("  (no java stack available)\n");
                continue;
            }
            for (int f = 0; f < Math.min(18, trace.length); f++) {
                sb.append("  at ").append(trace[f]).append('\n');
            }
        }

        ThemeRenderer renderer = home.themeRenderer;
        sb.append("\ntheme frames drawn: ").append(renderer != null ? renderer.drawCount() : -1L)
                .append("  surfaceCreated: ").append(renderer != null ? renderer.surfaceCreateCount() : -1L)
                .append("  tickActive: ").append(home.glFrameLoopActive)
                .append('\n');
        sb.append("theme events:\n").append(ThemeRenderer.recentEvents());

        try {
            java.io.File sdRoot = new java.io.File(home.getFilesDir(), ".opendoja/storage/ext0/SD_BIND");
            java.io.File[] sdFolders = sdRoot.listFiles();
            sb.append("\nSD_BIND folders:\n");
            if (sdFolders == null || sdFolders.length == 0) {
                sb.append("  (none)\n");
            } else {
                for (java.io.File folder : sdFolders) {
                    sb.append("  ").append(folder.getName())
                            .append(" (").append(GameDataTransfer.countFiles(folder)).append(" files)\n");
                    GameDataTransfer.appendFileNames(sb, folder, 20);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            java.io.File stubTrace = new java.io.File(home.getFilesDir(), ".opendoja/pocketdoja-http-stub.txt");
            sb.append("\nhttp-stub trace:\n");
            if (stubTrace.exists()) {
                sb.append(tail(stubTrace, 60));
            } else {
                sb.append("  (none)\n");
            }
        } catch (Throwable ignored) {
        }
        try {
            java.io.File log = new java.io.File(home.getExternalFilesDir(null), "pocketdoja-log.txt");
            if (!log.exists()) {
                log = new java.io.File(home.getFilesDir(), "pocketdoja-log.txt");
            }
            if (log.exists()) {
                appendLogMatches(sb, log);
                sb.append("\nlog (").append(log.getName()).append("):\n").append(tail(log, 4000));
            } else {
                sb.append("\n(no runtime log file; enable Debugging to capture it)\n");
            }
        } catch (Throwable ignored) {
        }
        return sb.toString();
    }

    /** Surfaces manifest/HTTP diagnostics even when they are far outside the log tail. */
    static void appendLogMatches(StringBuilder sb, java.io.File log) {
        sb.append("\nhttp/manifest log lines:\n");
        int shown = 0;
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(log))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String lower = line.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("manifest") || lower.contains("api.php") || lower.contains("zc=10")
                        || lower.contains("http request") || lower.contains("http response")
                        || lower.contains("appname") || lower.contains("package.lst")
                        || lower.contains("no runtime") || lower.contains("stub")
                        || lower.contains("text sample") || lower.contains("charset check")
                        || lower.contains("sjis")) {
                    if (shown < 80) {
                        sb.append("  ").append(line).append('\n');
                        shown++;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (shown == 0) {
            sb.append("  (none)\n");
        }
    }

    static java.util.Map<String, TaskCpu> readProcTasks() {
        java.util.Map<String, TaskCpu> map = new java.util.HashMap<>();
        java.io.File[] tasks = new java.io.File("/proc/self/task").listFiles();
        if (tasks == null) {
            return map;
        }
        for (java.io.File task : tasks) {
            String tid = task.getName();
            try {
                String comm = readFirstLine(new java.io.File(task, "comm"));
                String stat = readFirstLine(new java.io.File(task, "stat"));
                int close = stat.lastIndexOf(')');
                if (close < 0) {
                    continue;
                }
                String[] tokens = stat.substring(close + 2).split(" ");
                long ticks = Long.parseLong(tokens[11]) + Long.parseLong(tokens[12]);
                map.put(tid, new TaskCpu(comm, ticks));
            } catch (Throwable ignored) {
            }
        }
        return map;
    }

    static String readFirstLine(java.io.File file) throws java.io.IOException {
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line = reader.readLine();
            return line == null ? "" : line;
        }
    }

    java.io.File writeDiagnostics(String report) {
        java.io.File[] candidates = {
                new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS), "pocketdoja-diagnostics.txt"),
                new java.io.File(home.getExternalFilesDir(null), "pocketdoja-diagnostics.txt"),
                new java.io.File(home.getFilesDir(), "pocketdoja-diagnostics.txt")
        };
        for (java.io.File candidate : candidates) {
            try {
                java.io.File parent = candidate.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                try (java.io.FileWriter writer = new java.io.FileWriter(candidate, false)) {
                    writer.write(report);
                }
                return candidate;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** Saves the complete current runtime log next to the diagnostics report. */
    java.io.File copyRuntimeLog() {
        java.io.File source = new java.io.File(home.getExternalFilesDir(null), "pocketdoja-log.txt");
        if (!source.exists()) {
            source = new java.io.File(home.getFilesDir(), "pocketdoja-log.txt");
        }
        if (!source.exists()) {
            return null;
        }
        java.io.File[] candidates = {
                new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS), "pocketdoja-log.txt"),
                new java.io.File(home.getExternalFilesDir(null), "pocketdoja-log.txt"),
                new java.io.File(home.getFilesDir(), "pocketdoja-log.txt")
        };
        for (java.io.File candidate : candidates) {
            try {
                if (candidate.getCanonicalFile().equals(source.getCanonicalFile())) {
                    return candidate;
                }
                java.io.File parent = candidate.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                try (java.io.FileInputStream in = new java.io.FileInputStream(source);
                     java.io.FileOutputStream output = new java.io.FileOutputStream(candidate, false)) {
                    byte[] buffer = new byte[16384];
                    int read;
                    while ((read = in.read(buffer)) > 0) {
                        output.write(buffer, 0, read);
                    }
                }
                return candidate;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** Writes a small diagnostic report to Downloads / app storage under the given name. */
    java.io.File writeExternalReport(String name, String content) {
        java.io.File[] candidates = {
                new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS), name),
                new java.io.File(home.getExternalFilesDir(null), name),
                new java.io.File(home.getFilesDir(), name)
        };
        for (java.io.File candidate : candidates) {
            try {
                java.io.File parent = candidate.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                try (java.io.FileWriter writer = new java.io.FileWriter(candidate, false)) {
                    writer.write(content);
                }
                return candidate;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    static String tail(java.io.File file, int maxLines) {
        java.util.ArrayDeque<String> lines = new java.util.ArrayDeque<>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.addLast(line);
                if (lines.size() > maxLines) {
                    lines.removeFirst();
                }
            }
        } catch (Throwable throwable) {
            return "could not read log: " + throwable + "\n";
        }
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    /**
     * Versions before the log cap let the debug log grow without limit, and the
     * file stayed behind after debugging was turned off. Move any oversized log
     * aside (and drop it) once per start, off the main thread.
     */
    void trimOversizedLogs() {
        final java.io.File external = home.getExternalFilesDir(null);
        final java.io.File internal = home.getFilesDir();
        new Thread(() -> {
            if (external != null) {
                opendoja.host.CappedLogStream.trimIfOversized(
                        new java.io.File(external, "pocketdoja-log.txt"));
            }
            opendoja.host.CappedLogStream.trimIfOversized(
                    new java.io.File(internal, "pocketdoja-log.txt"));
        }, "log-trim").start();
    }
}
