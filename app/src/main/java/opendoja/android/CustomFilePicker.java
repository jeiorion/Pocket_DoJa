package opendoja.android;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Built-in file/folder browser used for every import/select flow. It browses the real
 * filesystem (the app holds MANAGE_EXTERNAL_STORAGE / READ_EXTERNAL_STORAGE), so it
 * works even on devices without DocumentsUI and is fully D-pad navigable.
 *
 * <p>Full screen, in the app's theme: shortcuts to each storage volume, Downloads and
 * the last folder used; a tappable path; folders that say how many games they hold;
 * and, for folder pickers, a fixed accept button. Back goes up one folder.</p>
 */
public final class CustomFilePicker {
    public interface FileListener {
        void onFile(File file);
    }

    public interface FolderListener {
        void onFolder(File folder);
    }

    private static final String PREFS = "file_picker";

    private CustomFilePicker() {
    }

    public static void pickFile(Activity activity, String title, String[] extensions, FileListener listener) {
        if (!ensureBrowseAccess(activity)) {
            return;
        }
        new Browser(activity, title, extensions, listener, null, null, null).show();
    }

    public static void pickFolder(Activity activity, String title, FolderListener listener) {
        pickFolder(activity, title, activity.getString(R.string.picker_use_folder), null, listener);
    }

    /**
     * A folder picker whose accept button reads {@code acceptLabel}, with an
     * optional line under it explaining what happens (e.g. subfolders included).
     */
    public static void pickFolder(Activity activity, String title, String acceptLabel,
                                  String acceptHint, FolderListener listener) {
        if (!ensureBrowseAccess(activity)) {
            return;
        }
        new Browser(activity, title, null, null, listener, acceptLabel, acceptHint).show();
    }

    private static boolean ensureBrowseAccess(Activity activity) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    android.content.Intent intent = new android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.setData(android.net.Uri.parse("package:" + activity.getPackageName()));
                    activity.startActivity(intent);
                } catch (Exception exception) {
                    try {
                        activity.startActivity(new android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    } catch (Exception ignored) {
                    }
                }
                Toast.makeText(activity, R.string.picker_grant_all_files, Toast.LENGTH_LONG).show();
                return false;
            }
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            boolean readGranted = activity.checkSelfPermission(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (!readGranted) {
                // READ and WRITE share the "Storage" system prompt on this API
                // range. Browsing/import only needs READ; WRITE is for exports.
                activity.requestPermissions(new String[]{
                        android.Manifest.permission.READ_EXTERNAL_STORAGE,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 9100);
                Toast.makeText(activity, R.string.picker_grant_storage, Toast.LENGTH_LONG).show();
                return false;
            }
        }
        return true;
    }

    private static boolean matches(String name, String[] extensions) {
        if (extensions == null || extensions.length == 0) {
            return true;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : extensions) {
            if (lower.endsWith(extension.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** A storage root shown as a shortcut and as the first step of the path. */
    private static final class Place {
        final String label;
        final int icon;
        final File dir;

        Place(String label, int icon, File dir) {
            this.label = label;
            this.icon = icon;
            this.dir = dir;
        }
    }

    private static final class Browser {
        private final Activity activity;
        private final String title;
        private final String[] extensions;
        private final FileListener fileListener;
        private final FolderListener folderListener;
        private final String acceptLabel;
        private final String acceptHint;
        private final SettingsUi ui;
        private final Dialog dialog;
        private final SettingsUi.Page page;
        private final List<Place> volumes = new ArrayList<>();
        private final ExecutorService counter = Executors.newSingleThreadExecutor();
        private final Handler main = new Handler(Looper.getMainLooper());
        private final Collator collator = Collator.getInstance();
        private File current;
        /** Bumped on every navigation so stale folder counts are dropped. */
        private int generation;

        Browser(Activity activity, String title, String[] extensions, FileListener fileListener,
                FolderListener folderListener, String acceptLabel, String acceptHint) {
            this.activity = activity;
            this.title = title;
            this.extensions = extensions;
            this.fileListener = fileListener;
            this.folderListener = folderListener;
            this.acceptLabel = acceptLabel;
            this.acceptHint = acceptHint;
            this.ui = new SettingsUi(activity);
            findVolumes();

            dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            page = ui.page(title, this::goUpOrClose);
            if (folderListener != null) {
                ((LinearLayout) page.root).addView(acceptBar(), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            dialog.setContentView(page.root);
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(SettingsUi.BG));
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);
            }
            dialog.setOnKeyListener((d, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.getAction() == KeyEvent.ACTION_UP) {
                        goUpOrClose();
                    }
                    return true;
                }
                return false;
            });
            dialog.setOnDismissListener(d -> counter.shutdownNow());
        }

        void show() {
            dialog.show();
            navigate(startDir());
        }

        private String mode() {
            return folderListener != null ? "folder" : "file";
        }

        private SharedPreferences prefs() {
            return activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
        }

        private File startDir() {
            String last = prefs().getString("last_" + mode(), null);
            if (last != null) {
                File f = new File(last);
                if (f.isDirectory() && f.canRead()) {
                    return f;
                }
            }
            return volumes.isEmpty() ? activity.getFilesDir() : volumes.get(0).dir;
        }

        private void remember(File dir) {
            prefs().edit().putString("last_" + mode(), dir.getAbsolutePath()).apply();
        }

        /** Internal storage first, then each removable volume (SD card, USB). */
        private void findVolumes() {
            File internal = Environment.getExternalStorageDirectory();
            if (internal != null && internal.isDirectory()) {
                volumes.add(new Place(activity.getString(R.string.picker_internal),
                        SettingsUi.Icon.STORAGE, internal));
            }
            File[] appDirs = activity.getExternalFilesDirs(null);
            if (appDirs != null) {
                for (File appDir : appDirs) {
                    if (appDir == null) {
                        continue;
                    }
                    String path = appDir.getAbsolutePath();
                    int cut = path.indexOf("/Android/data/");
                    if (cut <= 0) {
                        continue;
                    }
                    File root = new File(path.substring(0, cut));
                    if (internal != null && root.equals(internal)) {
                        continue;
                    }
                    if (root.isDirectory() && root.canRead()) {
                        volumes.add(new Place(activity.getString(R.string.picker_sd),
                                SettingsUi.Icon.SD_CARD, root));
                    }
                }
            }
            if (volumes.isEmpty()) {
                volumes.add(new Place(activity.getString(R.string.picker_internal),
                        SettingsUi.Icon.STORAGE, activity.getFilesDir()));
            }
        }

        private Place volumeOf(File dir) {
            String path = dir.getAbsolutePath();
            Place best = null;
            for (Place v : volumes) {
                String root = v.dir.getAbsolutePath();
                if ((path.equals(root) || path.startsWith(root + "/"))
                        && (best == null || root.length() > best.dir.getAbsolutePath().length())) {
                    best = v;
                }
            }
            return best;
        }

        private void goUpOrClose() {
            Place volume = current == null ? null : volumeOf(current);
            File parent = current == null ? null : current.getParentFile();
            if (volume == null || current.equals(volume.dir) || parent == null) {
                dialog.dismiss();
                return;
            }
            File from = current;
            navigate(parent, from);
        }

        private void navigate(File dir) {
            navigate(dir, null);
        }

        /**
         * Shows {@code dir}. {@code focusChild}, when coming up from a subfolder,
         * gets the focus so the D-pad position is not lost.
         */
        private void navigate(File dir, File focusChild) {
            if (dir == null || !dir.isDirectory()) {
                Toast.makeText(activity, R.string.picker_no_access, Toast.LENGTH_SHORT).show();
                return;
            }
            File[] children = dir.listFiles();
            if (children == null) {
                Toast.makeText(activity, R.string.picker_no_access, Toast.LENGTH_SHORT).show();
                if (current == null) {
                    dialog.dismiss();
                }
                return;
            }
            current = dir;
            generation++;
            remember(dir);

            List<File> dirs = new ArrayList<>();
            List<File> files = new ArrayList<>();
            for (File child : children) {
                if (child.getName().startsWith(".")) {
                    continue;
                }
                if (child.isDirectory()) {
                    dirs.add(child);
                } else if (fileListener != null && child.isFile()
                        && matches(child.getName(), extensions)) {
                    files.add(child);
                }
            }
            dirs.sort((a, b) -> collator.compare(a.getName(), b.getName()));
            files.sort((a, b) -> collator.compare(a.getName(), b.getName()));

            LinearLayout content = page.content;
            content.removeAllViews();
            content.addView(shortcuts(), matchWrap());
            content.addView(breadcrumb(dir), matchWrap());

            View focus = null;
            View first = null;
            LinearLayout group = ui.group(content);
            Place volume = volumeOf(dir);
            if (volume != null && !dir.equals(volume.dir) && dir.getParentFile() != null) {
                File parent = dir.getParentFile();
                // At the top of a volume the parent is named "0" or a UUID: show
                // the volume's own name instead.
                String parentName = parent.equals(volume.dir) ? volume.label : parent.getName();
                SettingsUi.Row up = ui.categoryRow(group, SettingsUi.Icon.UP,
                        activity.getString(R.string.picker_up), parentName,
                        () -> navigate(parent, dir));
                hideChevron(up);
                first = up.view;
            }
            final int gen = generation;
            for (File d : dirs) {
                SettingsUi.Row row = ui.categoryRow(group, SettingsUi.Icon.FOLDER, d.getName(),
                        " ", () -> navigate(d));
                row.title.setSingleLine(true);
                row.title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                countAsync(d, row, gen);
                if (first == null) {
                    first = row.view;
                }
                if (focusChild != null && focusChild.equals(d)) {
                    focus = row.view;
                }
            }
            for (File f : files) {
                SettingsUi.Row row = ui.categoryRow(group, SettingsUi.Icon.GAME_FILE, f.getName(),
                        android.text.format.Formatter.formatShortFileSize(activity, f.length()),
                        () -> {
                            dialog.dismiss();
                            fileListener.onFile(f);
                        });
                hideChevron(row);
                row.title.setSingleLine(true);
                row.title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                if (first == null) {
                    first = row.view;
                }
            }
            if (dirs.isEmpty() && files.isEmpty()) {
                ui.infoRow(group, activity.getString(fileListener != null
                        ? R.string.picker_no_files : R.string.picker_empty), null);
            }
            View target = focus != null ? focus : first;
            ScrollView scroll = findScroll(content);
            if (scroll != null) {
                scroll.scrollTo(0, 0);
            }
            if (target != null) {
                View t = target;
                boolean scrollToIt = target != first;
                content.post(() -> {
                    t.requestFocus();
                    if (scroll != null && scrollToIt) {
                        scroll.smoothScrollTo(0, Math.max(0, t.getTop() + group.getTop() - ui.dp(120)));
                    }
                });
            }
        }

        private void hideChevron(SettingsUi.Row row) {
            if (row.view instanceof LinearLayout) {
                LinearLayout l = (LinearLayout) row.view;
                if (l.getChildCount() > 0) {
                    l.getChildAt(l.getChildCount() - 1).setVisibility(View.GONE);
                }
            }
        }

        private ScrollView findScroll(View v) {
            View p = v;
            while (p != null && !(p instanceof ScrollView)) {
                p = p.getParent() instanceof View ? (View) p.getParent() : null;
            }
            return (ScrollView) p;
        }

        /**
         * Fills a folder's subtitle off the main thread: how many games it holds
         * directly, otherwise how many folders and files are inside.
         */
        private void countAsync(File dir, SettingsUi.Row row, int gen) {
            counter.execute(() -> {
                File[] inside = dir.listFiles();
                int games = 0;
                int folders = 0;
                int files = 0;
                if (inside != null) {
                    for (File f : inside) {
                        String name = f.getName();
                        if (name.startsWith(".")) {
                            continue;
                        }
                        if (f.isDirectory()) {
                            folders++;
                        } else {
                            files++;
                            if (name.toLowerCase(Locale.ROOT).endsWith(".jam")) {
                                games++;
                            }
                        }
                    }
                }
                final String text;
                final boolean highlight = games > 0;
                if (inside == null) {
                    text = activity.getString(R.string.picker_no_access);
                } else if (games > 0) {
                    text = activity.getString(R.string.picker_games_count, games);
                } else if (folders == 0 && files == 0) {
                    text = activity.getString(R.string.picker_empty_short);
                } else {
                    text = activity.getString(R.string.picker_contents, folders, files);
                }
                main.post(() -> {
                    if (gen != generation) {
                        return;
                    }
                    row.setSubtitle(text);
                    if (highlight) {
                        row.subtitle.setTextColor(SettingsUi.INK);
                        row.subtitle.setTypeface(ui.pixel(true));
                    }
                });
            });
        }

        /** Storage volumes, Downloads and the last folder used, as pills. */
        private View shortcuts() {
            HorizontalScrollView scroll = new HorizontalScrollView(activity);
            scroll.setHorizontalScrollBarEnabled(false);
            FocusHighlight.disable(scroll);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, ui.dp(12), 0, ui.dp(4));
            for (Place v : volumes) {
                row.addView(chip(v.label, v.icon, () -> navigate(v.dir)));
            }
            File downloads = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS);
            if (downloads != null && downloads.isDirectory()) {
                row.addView(chip(activity.getString(R.string.picker_downloads),
                        SettingsUi.Icon.DOWNLOAD, () -> navigate(downloads)));
            }
            String lastImport = prefs().getString("last_import", null);
            if (lastImport != null && new File(lastImport).isDirectory()) {
                row.addView(chip(activity.getString(R.string.picker_recent),
                        SettingsUi.Icon.HISTORY, () -> navigate(new File(lastImport))));
            }
            scroll.addView(row);
            return scroll;
        }

        private View chip(String label, int icon, Runnable onClick) {
            LinearLayout chip = new LinearLayout(activity);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(ui.dp(10), ui.dp(6), ui.dp(14), ui.dp(6));
            chip.setFocusable(true);
            chip.setClickable(true);
            chip.setBackground(pill(false));
            chip.setOnClickListener(v -> onClick.run());
            SettingsUi.Icon glyph = new SettingsUi.Icon(activity, icon, false);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ui.dp(22), ui.dp(22));
            ilp.rightMargin = ui.dp(6);
            chip.addView(glyph, ilp);
            TextView text = new TextView(activity);
            text.setText(label);
            text.setTextColor(SettingsUi.TEXT);
            text.setTextSize(14f);
            text.setSingleLine(true);
            chip.addView(text);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ui.dp(40));
            lp.rightMargin = ui.dp(8);
            chip.setLayoutParams(lp);
            return chip;
        }

        /** Card pill with the app's focus outline. */
        private StateListDrawable pill(boolean filled) {
            StateListDrawable states = new StateListDrawable();
            GradientDrawable focused = new GradientDrawable();
            focused.setCornerRadius(ui.dp(20));
            focused.setColor(SettingsUi.PRESSED);
            focused.setStroke(ui.dp(3), SettingsUi.ACCENT);
            GradientDrawable normal = new GradientDrawable();
            normal.setCornerRadius(ui.dp(20));
            normal.setColor(filled ? SettingsUi.PRESSED : SettingsUi.CARD);
            normal.setStroke(Math.max(1, ui.dp(1)), SettingsUi.OUTLINE);
            states.addState(new int[]{android.R.attr.state_focused}, focused);
            states.addState(new int[]{android.R.attr.state_pressed}, focused);
            states.addState(new int[0], normal);
            return states;
        }

        /** "Internal storage › Games › Keitai", each step tappable. */
        private View breadcrumb(File dir) {
            HorizontalScrollView scroll = new HorizontalScrollView(activity);
            scroll.setHorizontalScrollBarEnabled(false);
            FocusHighlight.disable(scroll);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, ui.dp(4), 0, 0);

            Place volume = volumeOf(dir);
            List<File> steps = new ArrayList<>();
            File step = dir;
            while (step != null) {
                steps.add(0, step);
                if (volume != null && step.equals(volume.dir)) {
                    break;
                }
                step = step.getParentFile();
            }
            for (int i = 0; i < steps.size(); i++) {
                File target = steps.get(i);
                boolean last = i == steps.size() - 1;
                String label = i == 0 && volume != null ? volume.label : target.getName();
                TextView crumb = new TextView(activity);
                crumb.setText(label);
                crumb.setTextSize(14f);
                crumb.setSingleLine(true);
                crumb.setTextColor(last ? SettingsUi.INK : SettingsUi.SUBTEXT);
                if (last) {
                    crumb.setTypeface(ui.pixel(true));
                }
                crumb.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6));
                crumb.setFocusable(!last);
                crumb.setClickable(!last);
                crumb.setBackground(ui.rowBackground(true));
                if (!last) {
                    crumb.setOnClickListener(v -> navigate(target, steps.get(
                            Math.min(steps.size() - 1, steps.indexOf(target) + 1))));
                }
                row.addView(crumb);
                if (!last) {
                    TextView sep = new TextView(activity);
                    sep.setText("›");
                    sep.setTextColor(SettingsUi.SUBTEXT);
                    sep.setTextSize(14f);
                    row.addView(sep);
                }
            }
            scroll.addView(row);
            scroll.post(() -> scroll.fullScroll(View.FOCUS_RIGHT));
            return scroll;
        }

        /** The fixed bottom bar of folder pickers: accept the folder shown. */
        private View acceptBar() {
            LinearLayout bar = new LinearLayout(activity);
            bar.setOrientation(LinearLayout.VERTICAL);
            bar.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(14));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(SettingsUi.CARD);
            bar.setBackground(bg);
            View line = new View(activity);
            line.setBackgroundColor(SettingsUi.OUTLINE);

            TextView button = new TextView(activity);
            button.setText(acceptLabel);
            button.setGravity(Gravity.CENTER);
            button.setTextSize(17f);
            button.setTypeface(ui.pixel(true));
            button.setTextColor(0xFF1A1A1A);
            button.setFocusable(true);
            button.setClickable(true);
            StateListDrawable states = new StateListDrawable();
            GradientDrawable focused = new GradientDrawable();
            focused.setCornerRadius(ui.dp(14));
            focused.setColor(AppStyle.SELECT);
            focused.setStroke(ui.dp(3), SettingsUi.TEXT);
            GradientDrawable normal = new GradientDrawable();
            normal.setCornerRadius(ui.dp(14));
            normal.setColor(AppStyle.SELECT);
            normal.setStroke(Math.max(1, ui.dp(1)), 0x33000000);
            states.addState(new int[]{android.R.attr.state_focused}, focused);
            states.addState(new int[]{android.R.attr.state_pressed}, focused);
            states.addState(new int[0], normal);
            button.setBackground(states);
            button.setOnClickListener(v -> {
                File chosen = current;
                if (chosen == null) {
                    return;
                }
                prefs().edit().putString("last_import", chosen.getAbsolutePath()).apply();
                dialog.dismiss();
                folderListener.onFolder(chosen);
            });
            bar.addView(button, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(52)));
            if (acceptHint != null && !acceptHint.isEmpty()) {
                TextView hint = new TextView(activity);
                hint.setText(acceptHint);
                hint.setTextColor(SettingsUi.SUBTEXT);
                hint.setTextSize(13f);
                hint.setGravity(Gravity.CENTER);
                hint.setPadding(0, ui.dp(6), 0, 0);
                bar.addView(hint, matchWrap());
            }
            LinearLayout wrap = new LinearLayout(activity);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, ui.dp(1))));
            wrap.addView(bar, matchWrap());
            return wrap;
        }

        private static LinearLayout.LayoutParams matchWrap() {
            return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
}
