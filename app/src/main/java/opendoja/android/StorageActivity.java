package opendoja.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings &gt; Storage Usage: shows how much space each game, its save data,
 * its rebuildable cache and its SD data take, SD folders that belong to no
 * installed game, other emulator files and the largest files, with actions to
 * free space and a copyable report.
 */
public class StorageActivity extends Activity {
    private LinearLayout root;
    private int pad;
    private StorageUsage usage;

    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pad = (int) (16 * getResources().getDisplayMetrics().density);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refresh();
    }

    private void refresh() {
        root.removeAllViews();
        addTitle(getString(R.string.storage_title));
        addText(getString(R.string.storage_scanning), 16f, false);
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            StorageUsage measured = StorageUsage.measure(app);
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    usage = measured;
                    render();
                }
            });
        }, "storage-usage").start();
    }

    private void render() {
        root.removeAllViews();
        addTitle(getString(R.string.storage_title));
        addText(getString(R.string.storage_total, fmt(usage.totalBytes)), 18f, true);

        Button copy = new Button(this);
        copy.setText(R.string.storage_copy_report);
        copy.setOnClickListener(v -> copyReport());
        root.addView(copy, matchWrap());

        Button clearAll = new Button(this);
        clearAll.setText(R.string.storage_clear_cache_all);
        clearAll.setOnClickListener(v -> {
            List<File> files = new ArrayList<>();
            for (StorageUsage.Game g : usage.games) {
                files.addAll(g.cacheFiles);
            }
            confirmDelete(getString(R.string.storage_cache_note), files);
        });
        root.addView(clearAll, matchWrap());

        addSection(getString(R.string.storage_section_games));
        for (StorageUsage.Game g : usage.games) {
            View row = addRow(g.name + "  —  " + fmt(g.total()),
                    getString(R.string.storage_game_line,
                            fmt(g.sdBytes), fmt(g.saveBytes), fmt(g.cacheBytes), fmt(g.gameBytes)));
            row.setOnClickListener(v -> showGameActions(g));
        }

        if (!usage.unmatchedSd.isEmpty()) {
            addSection(getString(R.string.storage_section_unmatched));
            addText(getString(R.string.storage_unmatched_note), 13f, false);
            for (StorageUsage.Entry e : usage.unmatchedSd) {
                View row = addRow(e.label + "  —  " + fmt(e.bytes), null);
                row.setOnClickListener(v -> confirmDelete(
                        getString(R.string.storage_delete_folder_confirm, e.label, fmt(e.bytes)),
                        java.util.Collections.singletonList(e.file)));
            }
        }

        addSection(getString(R.string.storage_section_other));
        for (StorageUsage.Entry e : usage.other) {
            addRow(e.label + "  —  " + fmt(e.bytes), null);
        }

        addSection(getString(R.string.storage_section_largest));
        for (StorageUsage.Entry e : usage.largest) {
            addRow(fmt(e.bytes), e.label);
        }
    }

    private void showGameActions(StorageUsage.Game g) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (!g.cacheFiles.isEmpty()) {
            labels.add(getString(R.string.storage_clear_cache) + " (" + fmt(g.cacheBytes) + ")");
            actions.add(() -> confirmDelete(getString(R.string.storage_cache_note), g.cacheFiles));
        }
        if (!g.sdFolders.isEmpty()) {
            labels.add(getString(R.string.storage_delete_sd) + " (" + fmt(g.sdBytes) + ")");
            actions.add(() -> confirmDelete(getString(R.string.storage_delete_sd_confirm, g.name),
                    g.sdFolders));
        }
        if (labels.isEmpty()) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(g.name)
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(String message, List<File> targets) {
        if (targets.isEmpty()) {
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    final android.content.Context app = getApplicationContext();
                    final List<File> copy = new ArrayList<>(targets);
                    new Thread(() -> {
                        long freed = StorageUsage.delete(copy);
                        runOnUiThread(() -> {
                            Toast.makeText(app, getString(R.string.storage_freed, fmt(freed)),
                                    Toast.LENGTH_SHORT).show();
                            if (!isFinishing() && !isDestroyed()) {
                                refresh();
                            }
                        });
                    }, "storage-delete").start();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void copyReport() {
        if (usage == null) {
            return;
        }
        String text = usage.report(this::fmt);
        android.content.ClipboardManager cm =
                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Pocket DoJa storage", text));
            Toast.makeText(this, R.string.storage_report_copied, Toast.LENGTH_SHORT).show();
        }
    }

    private String fmt(long bytes) {
        return Formatter.formatShortFileSize(this, Math.max(0L, bytes));
    }

    private void addTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(24f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(t, matchWrap());
    }

    private void addSection(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(18f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, pad, 0, pad / 2);
        root.addView(t, matchWrap());
    }

    private void addText(String text, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        t.setPadding(0, pad / 4, 0, pad / 4);
        root.addView(t, matchWrap());
    }

    private View addRow(String title, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, pad / 2, 0, pad / 2);
        row.setClickable(true);
        row.setFocusable(true);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15f);
        row.addView(t);
        if (subtitle != null) {
            TextView s = new TextView(this);
            s.setText(subtitle);
            s.setTextSize(12f);
            s.setTextColor(0xFF9A9A9A);
            row.addView(s);
        }
        root.addView(row, matchWrap());
        return row;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
