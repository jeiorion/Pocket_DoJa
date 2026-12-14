package opendoja.android;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

public class DisplayActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    static final String PREFS_NAME = "display";
    static final String KEY_ORIENTATION = "orientation";
    static final String KEY_DISPLAY_MODE = "displayMode";
    static final String KEY_GAME_DISPLAY = "gameDisplay";
    static final String KEY_FILTER = "filter";
    static final String KEY_NAME_STYLE = "nameStyle";
    static final String KEY_HIDE_KEYPAD = "hideKeypad";
    static final String KEY_SHOW_FPS = "showFps";
    static final String KEY_HIDE_SYSTEM_BARS = "hideSystemBars";
    static final String KEY_DPAD_DIAGONALS = "dpadDiagonals";
    static final String KEY_DPAD_AUTO_HIDE = "dpadAutoHide";
    static final String KEY_TRANSLATE_SOFT_LABELS = "translateSoftLabels";
    static final String KEY_BUTTON_STYLE = "buttonStyle";
    static final String KEY_BUTTON_OPACITY = "buttonOpacity";
    static final String KEY_USE_HARDWARE_RENDERER = "useHardwareRenderer";
    static final String KEY_USE_SYSTEM_KEYBOARD = "useSystemKeyboard";
    static final String KEY_DEBUG = "debugLogging";
    static final String KEY_DEFAULTS_VERSION = "defaultsVersion";
    static final int DEFAULTS_VERSION = 1;
    static final String INHERIT = "inherit";

    static final String ORIENTATION_PORTRAIT = "portrait";
    static final String ORIENTATION_LANDSCAPE = "landscape";
    static final String ORIENTATION_PORTRAIT_REV = "portrait_reverse";
    static final String ORIENTATION_LANDSCAPE_REV = "landscape_reverse";
    /** Follows the device's rotation (and the system rotation lock). */
    static final String ORIENTATION_AUTO = "auto";

    static final String MODE_ORIGINAL = "original";
    static final String MODE_FULLSCREEN = "fullscreen";

    static final String GAME_DISPLAY_FILL = "fill";
    static final String GAME_DISPLAY_FIT = "fit";

    private SharedPreferences prefs;
    private String gameId;
    private String pendingOrientation;
    private String pendingMode;
    private String pendingGameDisplay;
    private String pendingFilter;
    private String pendingDebug;
    private String pendingNameStyle;
    private boolean pendingShowFps;
    private boolean pendingHideSystemBars;
    private boolean pendingDpadDiagonals;
    private boolean pendingDpadAutoHide;
    private boolean pendingTranslateSoftLabels;
    private String pendingButtonStyle;
    private int pendingButtonOpacity;
    private boolean pendingUseHardwareRenderer;
    private boolean pendingUseSystemKeyboard;
    private int pendingHapticIntensity;
    private boolean hapticDragging;
    private boolean pendingUseSystem;
    private String pendingLanguage;

    private static final int PAGE_MAIN = 0;
    private static final int PAGE_DISPLAY = 1;
    private static final int PAGE_CONTROLS = 2;
    private static final int PAGE_SYSTEM = 3;
    private static final int PAGE_SCHEMES = 4;

    private SettingsUi ui;
    private boolean perGame;
    private int currentPage = PAGE_MAIN;

    /**
     * Applies the shipping defaults once. Preference files survive app updates,
     * so changing a default in code has no effect on an existing install
     * without this bump. Users can change the values again afterwards.
     */
    static void applyShippingDefaults(android.content.Context context) {
        if (context == null) {
            return;
        }
        SharedPreferences prefs = context.getSharedPreferences(
                PREFS_NAME, android.content.Context.MODE_PRIVATE);
        if (prefs.getInt(KEY_DEFAULTS_VERSION, 0) >= DEFAULTS_VERSION) {
            return;
        }
        prefs.edit()
                .putBoolean(KEY_USE_HARDWARE_RENDERER, true)   // on by default
                .putString(KEY_DEBUG, "disable")               // debugging off by default
                .putBoolean(KEY_SHOW_FPS, false)               // FPS counter off by default
                .putInt(ButtonHaptics.PREF_KEY, ButtonHaptics.DEFAULT_INTENSITY)
                .putInt(KEY_DEFAULTS_VERSION, DEFAULTS_VERSION)
                .apply();
    }

    /**
     * True when Search/Rename should use the device's installed IME instead of
     * the built-in D-pad keyboard. Defaults to false because system IMEs are not
     * reliably navigable with a remote.
     */
    /**
     * True when the game screen should hide the status and navigation bars
     * (immersive mode; swipe from an edge to show them for a moment). On by default.
     */
    static boolean isHideSystemBarsEnabled(android.content.Context context) {
        if (context == null) {
            return true;
        }
        return context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .getBoolean(KEY_HIDE_SYSTEM_BARS, true);
    }

    static boolean isSystemKeyboardEnabled(android.content.Context context) {
        if (context == null) {
            return false;
        }
        return context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .getBoolean(KEY_USE_SYSTEM_KEYBOARD, false);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppStyle.applyTheme(this);
        super.onCreate(savedInstanceState);
        applyShippingDefaults(this);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        gameId = getIntent() != null ? getIntent().getStringExtra("gameId") : null;
        perGame = gameId != null && !gameId.isEmpty();

        if (perGame) {
            pendingOrientation = prefs.getString(gameId + "_" + KEY_ORIENTATION, INHERIT);
            pendingMode = prefs.getString(gameId + "_" + KEY_DISPLAY_MODE, INHERIT);
            pendingGameDisplay = prefs.getString(gameId + "_" + KEY_GAME_DISPLAY, INHERIT);
            pendingFilter = prefs.getString(gameId + "_" + KEY_FILTER, INHERIT);
        } else {
            if (prefs.contains(KEY_ORIENTATION)) {
                pendingOrientation = prefs.getString(KEY_ORIENTATION, ORIENTATION_PORTRAIT);
            } else {
                int devOri = getResources().getConfiguration().orientation;
                pendingOrientation = (devOri == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                        ? ORIENTATION_LANDSCAPE : ORIENTATION_PORTRAIT;
            }
            pendingMode = prefs.getString(KEY_DISPLAY_MODE, MODE_ORIGINAL);
            pendingGameDisplay = prefs.getString(KEY_GAME_DISPLAY, GAME_DISPLAY_FILL);
            pendingFilter = prefs.getString(KEY_FILTER, GameFilters.ID_NONE);
        }
        pendingDebug = prefs.getString(KEY_DEBUG, "disable");
        pendingNameStyle = prefs.getString(KEY_NAME_STYLE, GameLibrary.NAME_ORIGINAL);
        pendingShowFps = prefs.getBoolean(KEY_SHOW_FPS, false);
        pendingHideSystemBars = prefs.getBoolean(KEY_HIDE_SYSTEM_BARS, true);
        pendingDpadDiagonals = prefs.getBoolean(KEY_DPAD_DIAGONALS, true);
        pendingDpadAutoHide = prefs.getBoolean(KEY_DPAD_AUTO_HIDE, true);
        pendingTranslateSoftLabels = prefs.getBoolean(KEY_TRANSLATE_SOFT_LABELS, true);
        pendingButtonStyle = prefs.getString(KEY_BUTTON_STYLE, KeitaiKeys.STYLE_KEITAI);
        pendingButtonOpacity = prefs.getInt(KEY_BUTTON_OPACITY, 100);
        pendingUseHardwareRenderer = prefs.getBoolean(KEY_USE_HARDWARE_RENDERER, true);
        pendingUseSystemKeyboard = prefs.getBoolean(KEY_USE_SYSTEM_KEYBOARD, false);
        pendingHapticIntensity = prefs.getInt(ButtonHaptics.PREF_KEY,
                ButtonHaptics.DEFAULT_INTENSITY);
        pendingUseSystem = prefs.getBoolean(LocaleHelper.KEY_USE_SYSTEM_LANGUAGE, true);
        pendingLanguage = prefs.getString(LocaleHelper.KEY_LANGUAGE, "en");

        ui = new SettingsUi(this);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(SettingsUi.BG));
        if (perGame) {
            showDisplayPage();
        } else {
            showMainPage();
        }
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    /** Sub-pages return to the category list; leaving the list saves. */
    private void goBack() {
        if (currentPage == PAGE_SCHEMES) {
            showControlsPage();
        } else if (currentPage != PAGE_MAIN && !perGame) {
            showMainPage();
        } else {
            commitAndFinish();
        }
    }

    // ---- pages ----

    private void showMainPage() {
        int returningFrom = currentPage;
        currentPage = PAGE_MAIN;
        SettingsUi.Page page = ui.page(getString(R.string.menu_settings), this::goBack);
        LinearLayout group = ui.group(page.content);
        SettingsUi.Row display = ui.categoryRow(group, SettingsUi.Icon.DISPLAY,
                getString(R.string.settings_display), getString(R.string.settings_display_sub),
                this::showDisplayPage);
        SettingsUi.Row controls = ui.categoryRow(group, SettingsUi.Icon.CONTROLS,
                getString(R.string.settings_controls), getString(R.string.settings_controls_sub),
                this::showControlsPage);
        ui.categoryRow(group, SettingsUi.Icon.APPEARANCE,
                getString(R.string.menu_theme), getString(R.string.settings_appearance_sub),
                () -> startActivity(new android.content.Intent(this, ThemeActivity.class)));
        SettingsUi.Row system = ui.categoryRow(group, SettingsUi.Icon.SYSTEM,
                getString(R.string.settings_system), getString(R.string.settings_system_sub),
                this::showSystemPage);
        ui.categoryRow(group, SettingsUi.Icon.STORAGE,
                getString(R.string.storage_open), getString(R.string.settings_storage_sub),
                () -> startActivity(new android.content.Intent(this, StorageActivity.class)));
        View focus = returningFrom == PAGE_DISPLAY ? display.view
                : returningFrom == PAGE_CONTROLS ? controls.view
                : returningFrom == PAGE_SYSTEM ? system.view
                : display.view;
        show(page, focus);
    }

    private void showDisplayPage() {
        currentPage = PAGE_DISPLAY;
        String title = perGame
                ? getString(R.string.menu_settings) + ": " + gameId
                : getString(R.string.settings_display);
        SettingsUi.Page page = ui.page(title, this::goBack);
        LinearLayout content = page.content;

        ui.sectionLabel(content, getString(R.string.settings_section_picture));
        LinearLayout picture = ui.group(content);
        List<Runnable> refreshers = new ArrayList<>();
        refreshers.add(choiceRow(picture, getString(R.string.orientation),
                withInherit(getString(R.string.portrait), getString(R.string.landscape),
                        getString(R.string.portrait_reverse), getString(R.string.landscape_reverse),
                        getString(R.string.orientation_auto)),
                withInheritValue(ORIENTATION_PORTRAIT, ORIENTATION_LANDSCAPE,
                        ORIENTATION_PORTRAIT_REV, ORIENTATION_LANDSCAPE_REV, ORIENTATION_AUTO),
                () -> pendingOrientation, v -> pendingOrientation = v));
        refreshers.add(choiceRow(picture, getString(R.string.game_screen),
                withInherit(getString(R.string.original), getString(R.string.full_screen)),
                withInheritValue(MODE_ORIGINAL, MODE_FULLSCREEN),
                () -> pendingMode, v -> pendingMode = v));
        refreshers.add(choiceRow(picture, getString(R.string.game_display),
                withInherit(getString(R.string.fill_screen), getString(R.string.scale_to_fit)),
                withInheritValue(GAME_DISPLAY_FILL, GAME_DISPLAY_FIT),
                () -> pendingGameDisplay, v -> pendingGameDisplay = v));
        refreshers.add(choiceRow(picture, getString(R.string.filter),
                withInherit(getString(R.string.filter_none), getString(R.string.filter_scanlines),
                        getString(R.string.filter_lcd_grid), getString(R.string.filter_crt),
                        getString(R.string.filter_dot_matrix), getString(R.string.filter_gameboy),
                        getString(R.string.filter_sepia), getString(R.string.filter_grayscale),
                        getString(R.string.filter_handset_lcd)),
                withInheritValue(GameFilters.IDS),
                () -> pendingFilter, v -> pendingFilter = v));

        if (perGame) {
            LinearLayout reset = ui.group(content);
            ui.navRow(reset, getString(R.string.reset_to_global), null, false, () -> {
                pendingOrientation = INHERIT;
                pendingMode = INHERIT;
                pendingGameDisplay = INHERIT;
                pendingFilter = INHERIT;
                for (Runnable r : refreshers) {
                    r.run();
                }
            });
        } else {
            ui.sectionLabel(content, getString(R.string.settings_section_in_game));
            LinearLayout inGame = ui.group(content);
            ui.switchRow(inGame, getString(R.string.hide_system_bars),
                    getString(R.string.hide_system_bars_desc), pendingHideSystemBars,
                    v -> pendingHideSystemBars = v);
            ui.switchRow(inGame, getString(R.string.show_fps), null, pendingShowFps,
                    v -> pendingShowFps = v);
        }
        show(page, null);
    }

    private void showControlsPage() {
        currentPage = PAGE_CONTROLS;
        SettingsUi.Page page = ui.page(getString(R.string.settings_controls), this::goBack);
        LinearLayout content = page.content;

        ui.sectionLabel(content, getString(R.string.touch_controls));
        LinearLayout touch = ui.group(content);
        choiceRow(touch, getString(R.string.button_style),
                new String[]{getString(R.string.button_style_keitai),
                        getString(R.string.button_style_keitai_glass),
                        getString(R.string.button_style_original)},
                new String[]{KeitaiKeys.STYLE_KEITAI, KeitaiKeys.STYLE_KEITAI_GLASS,
                        KeitaiKeys.STYLE_ORIGINAL},
                () -> pendingButtonStyle, v -> pendingButtonStyle = v);
        ui.switchRow(touch, getString(R.string.dpad_diagonals),
                getString(R.string.dpad_diagonals_desc), pendingDpadDiagonals,
                v -> pendingDpadDiagonals = v);
        ui.switchRow(touch, getString(R.string.dpad_auto_hide), null, pendingDpadAutoHide,
                v -> pendingDpadAutoHide = v);
        ui.switchRow(touch, getString(R.string.translate_soft_labels),
                getString(R.string.translate_soft_labels_desc), pendingTranslateSoftLabels,
                v -> pendingTranslateSoftLabels = v);

        // 20-100 %: fully invisible buttons would be impossible to find again.
        SettingsUi.Slider opacity = ui.sliderRow(touch,
                getString(R.string.button_opacity_value, pendingButtonOpacity));
        opacity.bar.setMax(80);
        opacity.bar.setProgress(Math.max(0, Math.min(80, pendingButtonOpacity - 20)));
        opacity.bar.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress,
                                          boolean fromUser) {
                pendingButtonOpacity = progress + 20;
                opacity.label.setText(getString(R.string.button_opacity_value,
                        pendingButtonOpacity));
            }
        });

        // Touch haptics for the on-screen controls: 0 = off.
        SettingsUi.Slider haptic = ui.sliderRow(touch,
                getString(R.string.haptic_feedback_value, pendingHapticIntensity));
        haptic.bar.setMax(100);
        haptic.bar.setProgress(pendingHapticIntensity);
        haptic.bar.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress,
                                          boolean fromUser) {
                pendingHapticIntensity = progress;
                haptic.label.setText(getString(R.string.haptic_feedback_value, progress));
                // Do not vibrate while the finger is dragging: each tick would
                // restart the motor before it can spin down, so the whole
                // slider feels like one strong, unchanging buzz. Preview after
                // release instead (or on each D-pad step).
                if (fromUser && !hapticDragging) {
                    ButtonHaptics.tick(DisplayActivity.this, progress);
                }
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
                hapticDragging = true;
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
                hapticDragging = false;
                ButtonHaptics.tick(DisplayActivity.this, pendingHapticIntensity);
            }
        });

        ui.sectionLabel(content, getString(R.string.control_scheme));
        LinearLayout schemes = ui.group(content);
        java.util.List<ControlSchemes.Scheme> all = ControlSchemes.all(this);
        String[] schemeNames = new String[all.size()];
        String[] schemeIds = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            schemeNames[i] = all.get(i).name;
            schemeIds[i] = all.get(i).id;
        }
        choiceRow(schemes, getString(R.string.scheme_default), schemeNames, schemeIds,
                () -> ControlSchemes.defaultId(this), id -> ControlSchemes.setDefault(this, id));
        ui.navRow(schemes, getString(R.string.scheme_manage),
                getString(R.string.scheme_manage_sub), true, this::showSchemesPage);

        ui.sectionLabel(content, getString(R.string.settings_section_buttons));
        LinearLayout keys = ui.group(content);
        ui.navRow(keys, getString(R.string.menu_key_mapping),
                getString(R.string.settings_key_mapping_sub), true,
                () -> startActivity(new android.content.Intent(this, KeyMappingActivity.class)));
        show(page, null);
    }

    /** The user's own schemes, each of which can be renamed or deleted. */
    private void showSchemesPage() {
        currentPage = PAGE_SCHEMES;
        SettingsUi.Page page = ui.page(getString(R.string.scheme_manage), this::goBack);
        LinearLayout content = page.content;
        java.util.List<ControlSchemes.Scheme> custom = new ArrayList<>();
        for (ControlSchemes.Scheme scheme : ControlSchemes.all(this)) {
            if (!scheme.builtIn) {
                custom.add(scheme);
            }
        }
        if (custom.isEmpty()) {
            android.widget.TextView empty = new android.widget.TextView(this);
            empty.setText(R.string.scheme_none_custom);
            empty.setTextColor(SettingsUi.SUBTEXT);
            empty.setTextSize(15f);
            empty.setPadding(dp(12), dp(24), dp(12), dp(12));
            content.addView(empty);
        } else {
            LinearLayout group = ui.group(content);
            for (ControlSchemes.Scheme scheme : custom) {
                ui.navRow(group, scheme.name, null, true, () -> showSchemeActions(scheme));
            }
        }
        show(page, null);
    }

    private void showSchemeActions(ControlSchemes.Scheme scheme) {
        String[] actions = {getString(R.string.scheme_rename), getString(R.string.scheme_delete)};
        ui.choose(scheme.name, actions, -1, which -> {
            if (which == 0) {
                android.widget.EditText input = new android.widget.EditText(this);
                input.setText(scheme.name);
                input.setSingleLine(true);
                input.setSelectAllOnFocus(true);
                new android.app.AlertDialog.Builder(this)
                        .setTitle(R.string.scheme_rename)
                        .setView(input)
                        .setPositiveButton(android.R.string.ok, (d, w) -> {
                            ControlSchemes.rename(this, scheme.id, input.getText().toString());
                            showSchemesPage();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            } else {
                new android.app.AlertDialog.Builder(this)
                        .setMessage(getString(R.string.scheme_delete_confirm, scheme.name))
                        .setPositiveButton(R.string.scheme_delete, (d, w) -> {
                            ControlSchemes.delete(this, scheme.id);
                            showSchemesPage();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
    }

    private void showSystemPage() {
        currentPage = PAGE_SYSTEM;
        SettingsUi.Page page = ui.page(getString(R.string.settings_system), this::goBack);
        LinearLayout content = page.content;

        ui.sectionLabel(content, getString(R.string.settings_section_general));
        LinearLayout general = ui.group(content);
        ui.switchRow(general, getString(R.string.use_hardware_rendering),
                getString(R.string.use_hardware_rendering_desc), pendingUseHardwareRenderer,
                v -> pendingUseHardwareRenderer = v);
        ui.switchRow(general, getString(R.string.use_system_keyboard),
                getString(R.string.use_system_keyboard_desc), pendingUseSystemKeyboard,
                v -> pendingUseSystemKeyboard = v);

        ui.sectionLabel(content, getString(R.string.settings_section_library));
        LinearLayout library = ui.group(content);
        choiceRow(library, getString(R.string.name_style),
                new String[] {getString(R.string.name_style_original), getString(R.string.name_style_romaji),
                        getString(R.string.name_style_both)},
                new String[] {GameLibrary.NAME_ORIGINAL, GameLibrary.NAME_ROMAJI, GameLibrary.NAME_BOTH},
                () -> pendingNameStyle, v -> pendingNameStyle = v);

        ui.sectionLabel(content, getString(R.string.language));
        LinearLayout language = ui.group(content);
        SettingsUi.Row[] langRow = new SettingsUi.Row[1];
        ui.switchRow(language, getString(R.string.use_system_language), null, pendingUseSystem,
                v -> {
                    pendingUseSystem = v;
                    langRow[0].setEnabled(!v);
                });
        langRow[0] = ui.navRow(language, getString(R.string.language),
                languageName(pendingLanguage), true, () -> {
                    int selected = 0;
                    for (int i = 0; i < LocaleHelper.LANGUAGE_TAGS.length; i++) {
                        if (LocaleHelper.LANGUAGE_TAGS[i].equals(pendingLanguage)) {
                            selected = i;
                        }
                    }
                    ui.choose(getString(R.string.language), LocaleHelper.LANGUAGE_NAMES,
                            selected, which -> {
                                pendingLanguage = LocaleHelper.LANGUAGE_TAGS[which];
                                langRow[0].setSubtitle(languageName(pendingLanguage));
                            });
                });
        langRow[0].setEnabled(!pendingUseSystem);

        ui.sectionLabel(content, getString(R.string.debugging));
        LinearLayout debug = ui.group(content);
        ui.switchRow(debug, getString(R.string.settings_debug_log),
                getString(R.string.debugging_desc), "enable".equals(pendingDebug),
                v -> pendingDebug = v ? "enable" : "disable");
        show(page, null);
    }

    // ---- helpers ----

    private void show(SettingsUi.Page page, View focus) {
        setContentView(page.root);
        // Only D-pad and keyboard users need an initial focus; in touch mode
        // the rows do not take focus, so nothing is highlighted.
        View target = focus != null ? focus : firstFocusable(page.content);
        if (target != null) {
            target.requestFocus();
        }
    }

    private static View firstFocusable(View view) {
        if (view.isFocusable() && !(view instanceof android.widget.ScrollView)) {
            return view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = firstFocusable(group.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /**
     * A row that shows the current choice and opens a bottom-sheet picker.
     * Returns a refresher that redraws the value after an outside change.
     */
    private Runnable choiceRow(LinearLayout group, String title, String[] labels,
                               String[] values, java.util.function.Supplier<String> current,
                               java.util.function.Consumer<String> setter) {
        SettingsUi.Row[] row = new SettingsUi.Row[1];
        Runnable refresh = () -> row[0].setSubtitle(labelFor(labels, values, current.get()));
        row[0] = ui.navRow(group, title, null, true, () -> {
            int selected = indexOf(values, current.get());
            ui.choose(title, labels, selected, which -> {
                setter.accept(values[which]);
                refresh.run();
            });
        });
        refresh.run();
        return refresh;
    }

    private String[] withInherit(String... labels) {
        if (!perGame) {
            return labels;
        }
        String[] out = new String[labels.length + 1];
        out[0] = getString(R.string.inherit_global);
        System.arraycopy(labels, 0, out, 1, labels.length);
        return out;
    }

    private String[] withInheritValue(String... values) {
        if (!perGame) {
            return values;
        }
        String[] out = new String[values.length + 1];
        out[0] = INHERIT;
        System.arraycopy(values, 0, out, 1, values.length);
        return out;
    }

    private static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private static String labelFor(String[] labels, String[] values, String value) {
        int i = indexOf(values, value);
        return i >= 0 ? labels[i] : value;
    }

    private static String languageName(String tag) {
        for (int i = 0; i < LocaleHelper.LANGUAGE_TAGS.length; i++) {
            if (LocaleHelper.LANGUAGE_TAGS[i].equals(tag)) {
                return LocaleHelper.LANGUAGE_NAMES[i];
            }
        }
        return tag;
    }

    private abstract static class SimpleSeekListener
            implements android.widget.SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
        }
    }

    private void commitAndFinish() {
        opendoja.host.OpenDoJaLog.info(DisplayActivity.class, "commitAndFinish: gameId=" + gameId + " orientation=" + pendingOrientation + " mode=" + pendingMode + " gameDisplay=" + pendingGameDisplay + " filter=" + pendingFilter);
        SharedPreferences.Editor editor = prefs.edit();
        String gameId = this.gameId;
        if (gameId != null && !gameId.isEmpty()) {
            if (pendingOrientation.equals(INHERIT)) {
                editor.remove(gameId + "_" + KEY_ORIENTATION);
            } else {
                editor.putString(gameId + "_" + KEY_ORIENTATION, pendingOrientation);
            }
            if (pendingMode.equals(INHERIT)) {
                editor.remove(gameId + "_" + KEY_DISPLAY_MODE);
            } else {
                editor.putString(gameId + "_" + KEY_DISPLAY_MODE, pendingMode);
            }
            if (pendingGameDisplay.equals(INHERIT)) {
                editor.remove(gameId + "_" + KEY_GAME_DISPLAY);
            } else {
                editor.putString(gameId + "_" + KEY_GAME_DISPLAY, pendingGameDisplay);
            }
            if (pendingFilter.equals(INHERIT)) {
                editor.remove(gameId + "_" + KEY_FILTER);
            } else {
                editor.putString(gameId + "_" + KEY_FILTER, pendingFilter);
            }
        } else {
            editor.putString(KEY_ORIENTATION, pendingOrientation);
            editor.putString(KEY_DISPLAY_MODE, pendingMode);
            editor.putString(KEY_GAME_DISPLAY, pendingGameDisplay);
            editor.putString(KEY_FILTER, pendingFilter);
        }
         if (gameId == null || gameId.isEmpty()) {
             editor.putString(KEY_DEBUG, pendingDebug);
             editor.putString(KEY_NAME_STYLE, pendingNameStyle);
             editor.putBoolean(KEY_SHOW_FPS, pendingShowFps);
             editor.putBoolean(KEY_HIDE_SYSTEM_BARS, pendingHideSystemBars);
             editor.putBoolean(KEY_DPAD_DIAGONALS, pendingDpadDiagonals);
             editor.putBoolean(KEY_DPAD_AUTO_HIDE, pendingDpadAutoHide);
             editor.putBoolean(KEY_TRANSLATE_SOFT_LABELS, pendingTranslateSoftLabels);
             editor.putString(KEY_BUTTON_STYLE, pendingButtonStyle);
             editor.putInt(KEY_BUTTON_OPACITY, pendingButtonOpacity);
             editor.putBoolean(KEY_USE_HARDWARE_RENDERER, pendingUseHardwareRenderer);
             editor.putBoolean(KEY_USE_SYSTEM_KEYBOARD, pendingUseSystemKeyboard);
             editor.putInt(ButtonHaptics.PREF_KEY, pendingHapticIntensity);
             editor.putBoolean(LocaleHelper.KEY_USE_SYSTEM_LANGUAGE, pendingUseSystem);
             editor.putString(LocaleHelper.KEY_LANGUAGE, pendingLanguage);
         }
         editor.commit();
        HomeActivity.applyDisplayOrientation(this, gameId);
        if (HomeActivity.instance != null) {
            HomeActivity.applyDisplayOrientation(HomeActivity.instance, gameId);
            HomeActivity.instance.recreate();
        }
        finish();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
