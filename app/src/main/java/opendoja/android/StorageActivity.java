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
    private SettingsUi ui;
    private LinearLayout root;
    private StorageUsage usage;

    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppStyle.applyTheme(this);
        super.onCreate(savedInstanceState);
        ui = new SettingsUi(this);
        refresh();
    }

    private LinearLayout newPage() {
        SettingsUi.Page page = ui.page(getString(R.string.storage_title), this::finish);
        setContentView(page.root);
        return page.content;
    }

    private void refresh() {
        root = newPage();
        TextView scanning = ui.note(root, getString(R.string.storage_scanning));
        scanning.setPadding(ui.dp(12), ui.dp(24), ui.dp(12), ui.dp(12));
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
        root = newPage();
        ui.headline(root, fmt(usage.totalBytes), getString(R.string.storage_total, fmt(usage.totalBytes)));

        LinearLayout actions = ui.group(root);
        ui.navRow(actions, getString(R.string.storage_clear_cache_all), null, true, () -> {
            List<File> files = new ArrayList<>();
            for (StorageUsage.Game g : usage.games) {
                files.addAll(g.cacheFiles);
            }
            confirmDelete(getString(R.string.storage_cache_note), files);
        });
        ui.navRow(actions, getString(R.string.storage_copy_report), null, false, this::copyReport);

        ui.sectionLabel(root, getString(R.string.storage_section_games));
        LinearLayout games = ui.group(root);
        for (StorageUsage.Game g : usage.games) {
            SettingsUi.Row row = ui.navRow(games, g.name + "  —  " + fmt(g.total()),
                    getString(R.string.storage_game_line,
                            fmt(g.sdBytes), fmt(g.saveBytes), fmt(g.cacheBytes), fmt(g.gameBytes)),
                    false, () -> showGameActions(g));
            row.subtitle.setTextSize(12f);
        }

        if (!usage.unmatchedSd.isEmpty()) {
            ui.sectionLabel(root, getString(R.string.storage_section_unmatched));
            ui.note(root, getString(R.string.storage_unmatched_note));
            LinearLayout unmatched = ui.group(root);
            for (StorageUsage.Entry e : usage.unmatchedSd) {
                ui.navRow(unmatched, e.label + "  —  " + fmt(e.bytes), null, false,
                        () -> confirmDelete(
                                getString(R.string.storage_delete_folder_confirm, e.label, fmt(e.bytes)),
                                java.util.Collections.singletonList(e.file)));
            }
        }

        ui.sectionLabel(root, getString(R.string.storage_section_other));
        LinearLayout other = ui.group(root);
        for (StorageUsage.Entry e : usage.other) {
            ui.infoRow(other, e.label + "  —  " + fmt(e.bytes), null);
        }

        ui.sectionLabel(root, getString(R.string.storage_section_largest));
        LinearLayout largest = ui.group(root);
        for (StorageUsage.Entry e : usage.largest) {
            ui.infoRow(largest, fmt(e.bytes), e.label);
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
        ui.actions(g.name, labels.toArray(new String[0]), which -> actions.get(which).run());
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

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
