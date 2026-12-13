package opendoja.android;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import opendoja.host.HostControlAction;

/**
 * Binds physical hardware keys (volume keys etc.) to the same DoJa actions the
 * Windows host exposes in its keybind dialog. Tap a row, then press a hardware
 * key to bind it; long-press clears the binding. The system back key is always
 * reserved for force-quitting the game back to the title screen.
 */
public class KeyMappingActivity extends Activity {
    static final String PREFS_NAME = "keymap";

    public static String prefsNameForGame(String gameId) {
        if (gameId == null || gameId.isEmpty()) {
            return PREFS_NAME;
        }
        return PREFS_NAME + "_" + gameId;
    }

    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    private SharedPreferences prefs;
    private String prefsName;
    private String gameId;
    private LinearLayout rowsContainer;
    private TextView headerView;
    private HostControlAction capturing;
    private View capturingRow;
    private boolean swallowBackUp;
    private final Map<String, TextView> bindingViews = new LinkedHashMap<>();

    private final Map<String, Integer> pending = new LinkedHashMap<>();
    private final Map<String, Long> lastTapTime = new HashMap<>();
    private SettingsUi ui;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppStyle.applyTheme(this);
        super.onCreate(savedInstanceState);
        gameId = getIntent() != null ? getIntent().getStringExtra("gameId") : null;
        prefsName = (gameId == null || gameId.isEmpty()) ? PREFS_NAME : PREFS_NAME + "_" + gameId;

        SharedPreferences initialPrefs = getSharedPreferences(prefsName, MODE_PRIVATE);
        SharedPreferences fallbackPrefs = null;
        if (gameId != null && !gameId.isEmpty() && initialPrefs.getAll().isEmpty()) {
            fallbackPrefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        }
        prefs = initialPrefs;
        SharedPreferences sourcePrefs = (fallbackPrefs != null) ? fallbackPrefs : prefs;
        for (HostControlAction action : HostControlAction.values()) {
            int keyCode = sourcePrefs.getInt(action.id(), -1);
            if (keyCode >= 0) {
                pending.put(action.id(), keyCode);
            }
        }

        ui = new SettingsUi(this);
        SettingsUi.Page page = ui.page(getString(R.string.key_mapping_title), this::commitAndFinish);
        LinearLayout content = page.content;

        headerView = ui.note(content, "");
        headerView.setPadding(ui.dp(12), ui.dp(16), ui.dp(12), ui.dp(8));
        updateHeader(null);

        rowsContainer = ui.group(content);
        for (HostControlAction action : HostControlAction.values()) {
            buildRow(action);
        }

        LinearLayout actions = ui.group(content);
        ((LinearLayout.LayoutParams) actions.getLayoutParams()).topMargin = ui.dp(16);
        ui.navRow(actions, getString(R.string.reset), null, false, () -> {
            pending.clear();
            refreshBindings();
            updateHeader(null);
        });

        setContentView(page.root);
        rowsContainer.post(() -> {
            if (rowsContainer.getChildCount() > 0) {
                rowsContainer.getChildAt(0).requestFocus();
            }
        });
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private View buildRow(HostControlAction action) {
        SettingsUi.Row r = ui.navRow(rowsContainer, actionLabel(action),
                describeDispatch(this, action), false, null);
        LinearLayout row = (LinearLayout) r.view;

        TextView binding = new TextView(this);
        binding.setText(bindingLabel(action));
        binding.setTextSize(15f);
        binding.setTextColor(SettingsUi.INK);
        binding.setTypeface(ui.pixel(true));
        binding.setGravity(Gravity.END);
        row.addView(binding, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bindingViews.put(action.id(), binding);

        // Not focusable in touch mode, so a single tap clicks the row instead
        // of the first tap only giving it focus.
        row.setFocusableInTouchMode(false);
        FocusHighlight.disable(row);

        row.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            Long last = lastTapTime.get(action.id());
            if (last != null && now - last < 300) {
                pending.remove(action.id());
                refreshBindings();
                updateHeader(null);
                lastTapTime.remove(action.id());
            } else {
                lastTapTime.put(action.id(), now);
                beginCapture(action, row);
            }
        });
        row.setOnLongClickListener(v -> {
            pending.remove(action.id());
            refreshBindings();
            updateHeader(null);
            return true;
        });
        row.setTag(action);
        return row;
    }

    private String actionLabel(HostControlAction action) {
        if (action == HostControlAction.EXIT_GAME) {
            // This action opens the in-game emulator menu instead of quitting.
            return getString(R.string.game_menu);
        }
        return action.displayName();
    }

    private static String describeDispatch(android.content.Context context, HostControlAction action) {
        if (action.dispatchKind() == HostControlAction.DispatchKind.HOST_SOFT_KEY) {
                return "Key";
        }
        if (action.dispatchKind() == HostControlAction.DispatchKind.HOST_ACTION) {
                // Host actions (the emulator menu) are not DoJa keys.
                return context.getString(R.string.host_action);
        }
        return context.getString(R.string.doja_key, action.dispatchCode());
    }

    private String bindingLabel(HostControlAction action) {
        Integer keyCode = pending.get(action.id());
        if (keyCode == null || keyCode < 0) {
            return getString(R.string.unbound);
        }
        return keyLabel(keyCode);
    }

    static String keyLabel(int keyCode) {
        switch (keyCode) {
            case android.view.KeyEvent.KEYCODE_VOLUME_UP:
                return "Key";
            case android.view.KeyEvent.KEYCODE_VOLUME_DOWN:
                return "Key";
            case android.view.KeyEvent.KEYCODE_VOLUME_MUTE:
                return "Key";
            case android.view.KeyEvent.KEYCODE_BACK:
                return "Key";
            case android.view.KeyEvent.KEYCODE_HOME:
                return "Home";
            case android.view.KeyEvent.KEYCODE_ENTER:
                return "Key";
            case android.view.KeyEvent.KEYCODE_SPACE:
                return "Key";
            default:
                break;
        }
        String name = android.view.KeyEvent.keyCodeToString(keyCode);
        return name.startsWith("KEYCODE_") ? name.substring("KEYCODE_".length()) : name;
    }

    private void beginCapture(HostControlAction action, View row) {
        View previous = capturingRow;
        capturing = action;
        capturingRow = row;
        // Clear the previous row after capturingRow has moved off it. Doing
        // this first made updateRowHighlight() see the old row as the active
        // capture row and paint it again, so every tapped row stayed blue.
        if (previous != null) {
            updateRowHighlight(previous, previous.isFocused());
        }
        row.setBackground(ui.captureBackground());
        updateHeader(action);
    }

    private void endCapture() {
        View previous = capturingRow;
        capturing = null;
        capturingRow = null;
        // Same ordering as beginCapture(): clear the capture flag before
        // repainting so the row returns to its focus (or transparent) state.
        if (previous != null) {
            updateRowHighlight(previous, previous.isFocused());
        }
        updateHeader(null);
    }

    private void updateRowHighlight(View row, boolean focused) {
        if (row == null) {
            return;
        }
        row.setBackground(row == capturingRow ? ui.captureBackground() : ui.rowBackground(false));
    }

    private void updateHeader(HostControlAction target) {
        if (target != null) {
            headerView.setText(getString(R.string.binding_capturing, actionLabel(target)));
            headerView.setTextColor(SettingsUi.INK);
        } else {
            headerView.setText(R.string.binding_hint);
            headerView.setTextColor(SettingsUi.SUBTEXT);
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void commitAndFinish() {
        SharedPreferences.Editor editor = prefs.edit();
        editor.clear();
        for (Map.Entry<String, Integer> entry : pending.entrySet()) {
            if (entry.getValue() != null) {
                editor.putInt(entry.getKey(), entry.getValue());
            }
        }
        editor.apply();
        finish();
    }

    private void refreshBindings() {
        for (HostControlAction action : HostControlAction.values()) {
            TextView view = bindingViews.get(action.id());
            if (view != null) {
                view.setText(bindingLabel(action));
            }
        }
    }

    private void bindKey(HostControlAction action, int keyCode) {
        // One physical key drives exactly one action: drop stale duplicates first.
        for (String key : new ArrayList<>(pending.keySet())) {
            if (pending.get(key) != null && pending.get(key) == keyCode) {
                pending.remove(key);
            }
        }
        pending.put(action.id(), keyCode);
        refreshBindings();
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        int keyCode = event.getKeyCode();
        boolean down = event.getAction() == android.view.KeyEvent.ACTION_DOWN;
        if (down && event.getRepeatCount() == 0) {
            if (capturing != null) {
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                    endCapture();
                    swallowBackUp = true;
                } else {
                    bindKey(capturing, keyCode);
                    endCapture();
                }
                return true;
            }
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                // Saved on the way out, like Settings.
                commitAndFinish();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
        if (capturing != null) {
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            if (!down && swallowBackUp) {
                swallowBackUp = false;
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
