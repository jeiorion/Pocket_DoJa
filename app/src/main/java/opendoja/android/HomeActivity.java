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
 * Launcher: title bar with an options menu (load JAM / key mapping / delete
 * game) plus a PPI-scaled grid of every installed i-mode game. Tapping a tile
 * launches it; icons come from the JAM AppIcon entry inside the game jar.
 */
public class HomeActivity extends Activity {
    private static final String TAG = "OpenDoJa";
    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    private static final int REQUEST_CHANGE_ICON = 2;
    private static final int REQUEST_IMPORT_FOLDER = 1;
    static final int REQUEST_EXPORT_SAVE = 3;
    static final int REQUEST_IMPORT_SAVE = 4;
    static final int REQUEST_IMPORT_SD_DATA = 5;
    private static final int REQUEST_STORAGE_PERMISSION = 9001;
    File pendingSdDataGame;
    // Shared by every built-in picker. If the user has to grant storage
    // access first, the action is held here and replayed when they return.
    private Runnable pendingStorageAction;
    private Runnable pendingSafAction;
    private boolean pendingStorageWrite;
    private boolean waitingForStorageSettings;
    // Shown in diagnostics so we can confirm which build is actually installed.
    static final String DIAG_BUILD = "2026-11-11 15:55 led-blink";
    // Save Diagnostics - Dev use only!! Enable/Disable
    // false hides the menu item entirely; diagnostics.captureDiagnostics() stays in the code.
    private static final boolean SAVE_DIAGNOSTICS_ENABLED = false;
    private static final int MENU_INDEX_SAVE_DIAGNOSTICS = 6;
    /** Added after the resource array; shown right after Import .JAM. */
    private static final int MENU_INDEX_SORT = 7;
    private static final int[] MENU_DISPLAY_ORDER = {0, MENU_INDEX_SORT, 1, 2, 3, 4, 5, 6};
    private GameEntry pendingIconGame;
    GameEntry pendingSaveGame;
    private String[] menuItems;
    private String[] gameOptions;

    /** Prepared icons kept in memory, bounded so big libraries do not eat RAM. */
    static final android.util.LruCache<String, Bitmap> iconCache =
            new android.util.LruCache<String, Bitmap>(24 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
    /** Loads icons in the background as their games scroll into view. */
    private final ExecutorService iconWorker = Executors.newSingleThreadExecutor();
    /** Jam metadata reused between library scans while the .jam is unchanged. */
    static final Map<String, JamMeta> jamMetaCache = new ConcurrentHashMap<>();
    /**
     * Each game as last read, reused while its .jam, .stats and custom name
     * files keep the same modification time, so returning to the library only
     * checks dates instead of reading thousands of files. Static: the home
     * screen is recreated when returning from some screens (Settings), and
     * the library must not be read again from scratch each time.
     */
    static final Map<String, CachedGame> gameCache = new ConcurrentHashMap<>();
    /** What the library currently shows; an identical rescan is not redrawn. */
    private volatile long shownSignature;
    /**
     * The library is built from light, fixed-size boxes; their icon and texts
     * are only created while they are near the screen. One unit is a list row
     * or a grid row, in on-screen order.
     */
    private final List<BindUnit> bindUnits = new ArrayList<>();
    final List<BindUnit> boundUnits = new ArrayList<>();
    /** Games whose box currently shows the selection or drop highlight. */
    private final java.util.Set<String> decoratedPaths = new java.util.HashSet<>();

    // Library tabs, "continue playing" row and the jump index.
    static final String KEY_TAB = "libraryTab";
    static final String TAB_RECENT = "recent";
    static final String TAB_FAVORITES = "favorites";
    static final String TAB_ALL = "all";
    static final String TAB_PHONE = "phone";
    static final String[] TABS = {TAB_RECENT, TAB_FAVORITES, TAB_ALL, TAB_PHONE};
    private static final int TAB_BAR_DP = 44;
    private static final int INDEX_BAR_DP = 28;
    static final int RECENT_ROW_SIZE = 10;
    private LinearLayout tabBar;
    private final TextView[] tabViews = new TextView[TABS.length];
    private LinearLayout continueSection;
    private LinearLayout continueRow;
    private IndexBar indexBar;
    private TextView indexBubble;
    /** Most recently played games of the whole library, newest first. */
    volatile List<GameEntry> recentGames = new ArrayList<>();
    volatile int libraryCount;
    private boolean selectFirstOnNextPopulate;
    private final List<String> indexLabels = new ArrayList<>();
    private final List<Integer> indexStarts = new ArrayList<>();
    private ExecutorService worker = Executors.newFixedThreadPool(2);
    EditText searchBox;
    private TextView titleView;
    String searchQuery = "";
    LinearLayout gridContainer;
    private TextView emptyView;
    private PopupWindow menuPopup;
    int columns = 4;
    int iconSizePx;
    private View fixedTopBar;
    private ImageView wifiIcon;
    private ImageView batteryIcon;
    private ImageView mascotIcon;
    private TextView searchButton;
    private TextView viewToggleButton;
    private TextView editButton;
    private TextView menuButton;
    // In-app D-pad keyboard used by Search and Rename instead of the system IME.
    FrameLayout rootView;
    private DpadKeyboardView searchKeyboard;
    private FrameLayout renameOverlay;
    private DpadKeyboardView renameKeyboard;
    private TextView renameDisplay;
    private GameEntry renameTarget;
    private String renameText = "";
    // -1 = game grid has D-pad focus; 0/1/2/3 = Search / view toggle / edit / menu.
    int topBarFocusIndex = -1;
    private TextView timeView;
    private float topBarScale = 1f;
    private BroadcastReceiver wifiReceiver;
    private BroadcastReceiver batteryReceiver;
    private java.util.Timer timeTimer;
    private android.os.Handler mascotHandler;
    private Runnable mascotRunnable;

    static final String HOME_PREFS = "home";
    private static final String KEY_LAST_GAME = "lastGamePath";
    static final String KEY_GAME_ORDER = "gameOrder";
    private static final long NAV_DUPLICATE_DOWN_MS = 60L;
    // Slightly shorter than the platform timeout so a remote's key-up never
    // beats the long-press handler.
    private static final long NAV_LONG_PRESS_MS = 400L;

    // The pixel font is loaded once per process. createFromAsset parses the
    // TTF on every call, so caching avoids re-parsing per game-list row.

    private static android.graphics.Typeface pixelifyTypeface(android.content.Context context, boolean bold) {
        return AppStyle.pixel(context, bold);
    }

    ScrollView gameScrollView;
    final List<GameEntry> currentGames = new ArrayList<>();
    final Map<String, View> gameItemViews = new LinkedHashMap<>();
    /** Section header shown above a game that starts a phone group. */
    private final Map<String, View> groupHeaders = new HashMap<>();
    /** Grid rows as indexes into currentGames, for D-pad moves across groups. */
    private final List<List<Integer>> gridRows = new ArrayList<>();
    String selectedGamePath;
    private long lastNavDownTime = 0L;
    private int lastNavDownKey = 0;
    // Remote/gamepad confirm key: short press opens the selected game, holding
    // it opens the game options menu (same as long-pressing a game tile).
    private android.os.Handler navKeyHandler;
    private Runnable navSelectLongPressRunnable;
    boolean navSelectPressed;
    boolean navSelectLongPressed;
    private SoundPool navSoundPool;
    private int navSoundId = 0;
    private boolean navSoundReady = false;

    // ---- Layout edit mode ----
    // While editMode is on, tiles wobble and long-press / Select picks one up.
    // The new order stays in memory until the user confirms Save; Discard
    // simply rescans, which reapplies the previously persisted order.
    boolean editMode = false;
    final Diagnostics diagnostics = new Diagnostics(this);
    final HomeBgm bgm = new HomeBgm(this);
    final GameIcons icons = new GameIcons(this);
    final GameImporter importer = new GameImporter(this);
    final GameDataTransfer dataTransfer = new GameDataTransfer(this);
    final GameLibrary gameLibrary = new GameLibrary(this);
    final LayoutEditor layoutEditor = new LayoutEditor(this);
    public static HomeActivity instance;
    public static volatile boolean bgmSuppressed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppStyle.applyTheme(this);
        super.onCreate(savedInstanceState);
        diagnostics.trimOversizedLogs();
        // Tapping the launcher icon while the app's task already exists makes
        // Android push another HomeActivity on top of the current screen (for
        // example a hibernating game) with LAUNCH_MULTIPLE. Reopening from
        // Recents instead brings the task forward. Return to the screen that
        // was already showing so the game stays alive and resumes with its
        // paused overlay.
        if (!isTaskRoot()) {
            opendoja.host.OpenDoJaLog.info(HomeActivity.class,
                    "HomeActivity.onCreate: stacked launch on task " + getTaskId()
                            + "; returning to existing screen");
            finish();
            return;
        }
        DisplayActivity.applyShippingDefaults(this);
        instance = this;
        // Cancel any stale restart alarm from the previous process-restart implementation
        try {
            Intent restart = new Intent(this, HomeActivity.class);
            restart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                    this, 0, restart, android.app.PendingIntent.FLAG_ONE_SHOT | android.app.PendingIntent.FLAG_IMMUTABLE);
            android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null) {
                am.cancel(pi);
            }
            pi.cancel();
        } catch (Exception ignored) {
        }
        opendoja.host.OpenDoJaLog.info(HomeActivity.class, "HomeActivity.onCreate pid=" + android.os.Process.myPid() + " taskId=" + getTaskId());
        applyDisplayOrientation(this);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(themeSurfaceColor()));
        computeGridMetrics();

        String[] baseMenu = getResources().getStringArray(R.array.home_menu_items);
        menuItems = java.util.Arrays.copyOf(baseMenu, baseMenu.length + 1);
        menuItems[MENU_INDEX_SORT] = getString(R.string.menu_sort);
        gameOptions = getResources().getStringArray(R.array.game_options);

        FrameLayout root = new FrameLayout(this);

        GLSurfaceView glView = new GLSurfaceView(this);
        glView.setClickable(false);
        glView.setFocusable(false);
        glView.setEGLContextClientVersion(2);
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        glView.getHolder().setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        glView.setZOrderOnTop(false);
        ThemeRenderer renderer = new ThemeRenderer(this);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        SharedPreferences themePrefs = getSharedPreferences(ThemeActivity.PREFS_NAME, MODE_PRIVATE);
        String theme = themePrefs.getString(ThemeActivity.KEY_THEME, "flow");
        renderer.setTheme(theme);
        appliedGlTheme = theme;
        FrameLayout.LayoutParams glParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(glView, glParams);

        this.glView = glView;
        this.themeRenderer = renderer;

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        // Add top padding to account for fixed top bar
        // The right padding leaves room for the jump index.
        content.setPadding(dp(12), topChromePx() + dp(12), dp(INDEX_BAR_DP + 2), dp(12));

        emptyView = new TextView(this);
        // Shown until the first read of the library finishes, which takes a few
        // seconds for a big library right after the app starts.
        emptyView.setText(R.string.library_loading);
        emptyView.setTextColor(themeTextColor());
        emptyView.setTextSize(15f);
        emptyView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams emptyParams = matchWrap();
        emptyParams.topMargin = dp(96);
        content.addView(emptyView, emptyParams);

        continueSection = buildContinueSection();
        content.addView(continueSection, matchWrap());

        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setPadding(0, dp(8), 0, 0);
        gridContainer.setFocusable(true);
        gridContainer.setFocusableInTouchMode(true);
        gridContainer.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        FocusHighlight.disable(gridContainer);
        content.addView(gridContainer, matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        // Keep the ScrollView out of the focus chain so DPad events are handled
        // by the activity instead of being consumed as scrolling.
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        gameScrollView = scroll;
        scroll.getViewTreeObserver().addOnScrollChangedListener(this::bindVisibleGames);
        scroll.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Build fixed top bar (stays at top, doesn't scroll) - add LAST so it's on top
        fixedTopBar = buildFixedTopBar();
        FrameLayout.LayoutParams topBarParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(56));
        topBarParams.gravity = Gravity.TOP;
        root.addView(fixedTopBar, topBarParams);

        tabBar = buildTabBar();
        FrameLayout.LayoutParams tabParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(TAB_BAR_DP));
        tabParams.gravity = Gravity.TOP;
        tabParams.topMargin = dp(56);
        root.addView(tabBar, tabParams);

        indexBar = new IndexBar(this);
        indexBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams indexParams = new FrameLayout.LayoutParams(
                dp(INDEX_BAR_DP), FrameLayout.LayoutParams.MATCH_PARENT);
        indexParams.gravity = Gravity.END | Gravity.TOP;
        indexParams.topMargin = topChromePx() + dp(6);
        indexParams.bottomMargin = dp(6);
        root.addView(indexBar, indexParams);

        indexBubble = new TextView(this);
        indexBubble.setTextSize(34f);
        indexBubble.setGravity(Gravity.CENTER);
        indexBubble.setTypeface(pixelifyTypeface(this, true));
        indexBubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams bubbleParams = new FrameLayout.LayoutParams(dp(96), dp(96));
        bubbleParams.gravity = Gravity.CENTER;
        root.addView(indexBubble, bubbleParams);

        rootView = root;
        searchKeyboard = buildSearchKeyboard();
        FrameLayout.LayoutParams keyboardParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, keyboardHeightPx());
        keyboardParams.gravity = Gravity.BOTTOM;
        searchKeyboard.setVisibility(View.GONE);
        root.addView(searchKeyboard, keyboardParams);

        // All import/icon pickers use the built-in CustomFilePicker.
        setContentView(root);
        initNavSound();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A stacked launcher launch finishes in onCreate() before the UI is
        // built; if the framework still delivers onResume, do not touch the
        // uninitialized views.
        if (isFinishing()) {
            return;
        }
        ThemeRenderer.logEvent("Home.onResume glView=" + (glView != null)
                + " themeRenderer=" + (themeRenderer != null));
        applyDisplayOrientation(this);
        computeGridMetrics();
        applyTopBarScale();
        refreshGames(false, true);
        consumeShortcutLaunch();
        if (glView != null) {
            SharedPreferences themePrefs = getSharedPreferences(ThemeActivity.PREFS_NAME, MODE_PRIVATE);
            String theme = themePrefs.getString(ThemeActivity.KEY_THEME, "flow");
            // Rebuild the GL surface on resume. Reusing it meant onSurfaceCreated() was
            // sometimes never called after returning from a game (the surface was not
            // recreated), leaving the theme black. A fresh view always gets a new surface and
            // context. The old view is detached (its GL thread exits) and the new one uses
            // RENDERMODE_WHEN_DIRTY at ~20 fps, so this does not cause continuous rendering.
            android.view.ViewGroup parent = (android.view.ViewGroup) glView.getParent();
            if (parent != null) {
                parent.removeView(glView);
            }
            glView.onPause();
            glView = new GLSurfaceView(this);
            glView.setEGLContextClientVersion(2);
            glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
            glView.getHolder().setFormat(android.graphics.PixelFormat.TRANSLUCENT);
            glView.setZOrderOnTop(false);
            glView.setClickable(false);
            glView.setFocusable(false);
            ThemeRenderer newRenderer = new ThemeRenderer(this);
            glView.setRenderer(newRenderer);
            glView.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
            newRenderer.setTheme(theme);
            FrameLayout.LayoutParams glParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
            if (parent != null) {
                parent.addView(glView, 0, glParams);
            }
            this.glView = glView;
            this.themeRenderer = newRenderer;
            appliedGlTheme = theme;
            glView.onResume();
            glView.requestRender();
            startGlFrameLoop();
            android.util.Log.i("OpenDoJa", "HomeActivity.onResume: GLSurfaceView rebuilt theme=" + theme);
        }
        // Ensure fixed top bar stays on top and clickable
        if (fixedTopBar != null) {
            fixedTopBar.bringToFront();
            updateFixedTopBarTheme();
        }
        if (pendingStorageAction != null) {
            if (hasDirectStorageAccess(pendingStorageWrite)) {
                Runnable action = pendingStorageAction;
                clearPendingStorageAction();
                action.run();
            } else if (waitingForStorageSettings) {
                waitingForStorageSettings = false;
                clearPendingStorageAction();
                Toast.makeText(this, "Storage access was not granted", Toast.LENGTH_LONG).show();
            }
        }
        if (!gameRunning) bgm.playBgm();
    }

    @Override
    protected void onPause() {
        super.onPause();
        cancelNavSelectLongPress();
        navSelectPressed = false;
        navSelectLongPressed = false;
        // Do not leave a floating tile or an endless wobble running behind
        // another activity. The order itself stays in memory for Save.
        if (layoutEditor.dragOverlay != null) {
            layoutEditor.finishTouchDrag(null);
        }
        if (layoutEditor.controllerDragging) {
            layoutEditor.endControllerDrag();
        }
        layoutEditor.stopWobbleAnimations();
        ThemeRenderer.logEvent("Home.onPause");
        stopGlFrameLoop();
        if (glView != null) {
            glView.onPause();
            opendoja.host.OpenDoJaLog.info(HomeActivity.class, "HomeActivity.onPause: glView.onPause() called");
        }
        bgm.stopBgm();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // If the window regains focus without a full resume (e.g. notification shade, lock
        // screen overlay) make sure the animated theme resumes drawing instead of staying black.
        if (hasFocus && glView != null) {
            glView.requestRender();
            startGlFrameLoop();
        }
    }

    /** Drives the animated home background at ~30 fps while the screen is visible. */
    private void startGlFrameLoop() {
        if (glView == null) {
            return;
        }
        if (glFrameHandler == null) {
            glFrameHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        }
        if (glFrameTick == null) {
            glFrameTick = new Runnable() {
                @Override
                public void run() {
                    try {
                        GLSurfaceView view = glView;
                        if (view != null) {
                            view.requestRender();
                        }
                    } catch (Throwable ignored) {
                        // A transient GL error must never kill the repeating frame loop,
                        // otherwise the animated background freezes/stays black.
                    } finally {
                        android.os.Handler handler = glFrameHandler;
                        if (handler != null) {
                            handler.postDelayed(this, GL_FRAME_INTERVAL_MS);
                        }
                    }
                }
            };
        }
        glFrameLoopActive = true;
        glFrameHandler.removeCallbacks(glFrameTick);
        glFrameHandler.postDelayed(glFrameTick, GL_FRAME_INTERVAL_MS);
    }

    private void stopGlFrameLoop() {
        glFrameLoopActive = false;
        if (glFrameHandler != null && glFrameTick != null) {
            glFrameHandler.removeCallbacks(glFrameTick);
        }
    }

    @Override
    protected void onDestroy() {
        layoutEditor.removeDragOverlayNow();
        layoutEditor.cancelWobbleAnimations();
        worker.shutdownNow();
        if (wifiReceiver != null) {
            try { unregisterReceiver(wifiReceiver); } catch (Exception ignored) {}
        }
        if (batteryReceiver != null) {
            try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        }
        if (timeTimer != null) {
            timeTimer.cancel();
            timeTimer = null;
        }
        releaseNavSound();
        super.onDestroy();
    }

    private View buildFixedTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, 0, dp(4), 0);
        applyTopBarGradient(bar);

        titleView = new TextView(this);
        titleView.setText("Pocket DoJa");
        titleView.setTextColor(themeTextColor());
        titleView.setTextSize(24f);
        titleView.setTypeface(pixelifyTypeface(this, true));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setGravity(Gravity.CENTER_VERTICAL);
        titleView.setPadding(dp(16), 0, dp(8), 0);
        bar.addView(titleView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        int indicatorSize = dp(33);
        int mascotSize = dp(48);

        // Mascot icon immediately after the title, before the flexible spacer.
        mascotIcon = new ImageView(this);
        mascotIcon.setLayoutParams(new LinearLayout.LayoutParams(mascotSize, mascotSize));
        mascotIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascotIcon.setPadding(dp(8), 0, dp(8), 0);
        bar.addView(mascotIcon);

        // Push the clock and status indicators to the right edge.
        View titleSpacer = new View(this);
        bar.addView(titleSpacer, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        // Digital time before WiFi
        timeView = new TextView(this);
        timeView.setTextColor(themeTextColor());
        timeView.setTextSize(16f);
        timeView.setTypeface(pixelifyTypeface(this, false));
        timeView.setGravity(Gravity.CENTER_VERTICAL);
        timeView.setPadding(dp(4), 0, dp(8), 0);
        timeView.setSingleLine(true);
        bar.addView(timeView);

        // WiFi indicator (early Android 3D style) - with custom icon pack support
        wifiIcon = new ImageView(this);
        wifiIcon.setLayoutParams(new LinearLayout.LayoutParams(indicatorSize, indicatorSize));
        wifiIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        wifiIcon.setPadding(dp(8), 0, dp(4), 0);
        bar.addView(wifiIcon);

        // Battery indicator (early Android 3D style) - with custom icon pack support
        batteryIcon = new ImageView(this);
        batteryIcon.setLayoutParams(new LinearLayout.LayoutParams(indicatorSize, indicatorSize));
        batteryIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        batteryIcon.setPadding(dp(8), 0, dp(8), 0);
        bar.addView(batteryIcon);

        // Initialize and register receivers
        initStatusIndicators();
        // Start time updater
        startTimeUpdater();

        searchButton = new TextView(this);
        searchButton.setText("\uD83D\uDD0D");
        searchButton.setTextSize(20f);
        searchButton.setTextColor(themeTextColor());
        searchButton.setGravity(Gravity.CENTER);
        searchButton.setPadding(dp(8), 0, dp(8), 0);
        searchButton.setClickable(true);
        // Focus is tracked by the custom D-pad navigation, not the platform.
        // Keeping these buttons non-focusable prevents the system focus ring
        // (and focus getting stuck on the view toggle) on controller input.
        searchButton.setFocusable(false);
        FocusHighlight.disable(searchButton);
        searchButton.setOnClickListener(v -> toggleSearch());
        
        // Try to load custom search icon
        updateSearchIcon();

        searchBox = new EditText(this);
        searchBox.setHint("Search games");
        searchBox.setTextColor(themeTextColor());
        searchBox.setHintTextColor(0x80FFFFFF);
        searchBox.setSingleLine(true);
        FocusHighlight.disable(searchBox);
        // The built-in D-pad keyboard is the default; the Display setting can
        // hand text entry over to the device's installed IME instead.
        searchBox.setShowSoftInputOnFocus(DisplayActivity.isSystemKeyboardEnabled(this));
        searchBox.setVisibility(View.GONE);
        searchBox.setOnClickListener(v -> {
            if (useSystemKeyboard()) {
                searchBox.setShowSoftInputOnFocus(true);
                showSystemKeyboard(searchBox);
            } else {
                searchBox.setShowSoftInputOnFocus(false);
                showSearchKeyboard();
            }
        });
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim();
                refreshGames();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        searchBox.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
                }
                return true;
            }
            return false;
        });

        bar.addView(searchButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        bar.addView(searchBox, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        viewToggleButton = new TextView(this);
        viewToggleButton.setText("");
        viewToggleButton.setTextSize(22f);
        viewToggleButton.setTextColor(themeTextColor());
        viewToggleButton.setGravity(Gravity.CENTER);
        viewToggleButton.setPadding(dp(8), 0, dp(8), 0);
        viewToggleButton.setClickable(true);
        viewToggleButton.setFocusable(false);
        FocusHighlight.disable(viewToggleButton);
        viewToggleButton.setOnClickListener(v -> {
            setGridView(!isGridView());
            updateViewToggleIcon();
            refreshGames();
        });
        bar.addView(viewToggleButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        updateViewToggleIcon();

        editButton = new TextView(this);
        editButton.setText("");
        editButton.setTextSize(22f);
        editButton.setTextColor(themeTextColor());
        editButton.setGravity(Gravity.CENTER);
        editButton.setPadding(dp(8), 0, dp(8), 0);
        editButton.setClickable(true);
        editButton.setFocusable(false);
        editButton.setContentDescription(getString(R.string.edit_layout));
        FocusHighlight.disable(editButton);
        editButton.setOnClickListener(v -> layoutEditor.onEditButtonClicked());
        bar.addView(editButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        updateEditButtonAppearance();

        menuButton = new TextView(this);
        menuButton.setText("...");
        menuButton.setTextSize(26f);
        menuButton.setTextColor(themeTextColor());
        menuButton.setGravity(Gravity.CENTER);
        menuButton.setPadding(dp(16), 0, dp(16), 0);
        menuButton.setClickable(true);
        menuButton.setFocusable(false);
        FocusHighlight.disable(menuButton);
        menuButton.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33FFFFFF), null, new ColorDrawable(0x1FFFFFFF)));
        menuButton.setOnClickListener(this::showOptionsMenu);
        bar.addView(menuButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        // Add a subtle bottom divider line for retro phone feel
        View divider = new View(this);
        divider.setBackgroundColor(0xFF3A3D45);
        FrameLayout.LayoutParams dividerParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(1));
        dividerParams.gravity = Gravity.BOTTOM;
        FrameLayout container = new FrameLayout(this);
        container.setClickable(true);
        container.setFocusable(false);
        FocusHighlight.disable(container);
        container.addView(bar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(56)));
        container.addView(divider, dividerParams);
        applyTopBarScale();
        return container;
    }

    /**
     * Recomputes the proportional scale from the live window width and applies
     * it to every top bar element so the bar always fits the current
     * orientation. The width is read from the window display rather than
     * Resources.getDisplayMetrics(), which can stay frozen to the metrics
     * captured when the LocaleHelper configuration context was created and
     * therefore report stale values after an orientation change.
     */
    private void applyTopBarScale() {
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(dm);
        float widthDp = dm.widthPixels / dm.density;
        topBarScale = Math.min(1f, Math.max(0.55f, widthDp / 600f));
        if (titleView != null) {
            titleView.setTextSize(24f * topBarScale);
            titleView.setPadding(scaledDp(16, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        int indicatorSize = scaledDp(33, topBarScale);
        int mascotSize = scaledDp(48, topBarScale);
        if (mascotIcon != null) {
            mascotIcon.setLayoutParams(new LinearLayout.LayoutParams(mascotSize, mascotSize));
            mascotIcon.setPadding(scaledDp(8, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        if (timeView != null) {
            timeView.setTextSize(16f * topBarScale);
            timeView.setPadding(scaledDp(4, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        if (wifiIcon != null) {
            wifiIcon.setLayoutParams(new LinearLayout.LayoutParams(indicatorSize, indicatorSize));
            wifiIcon.setPadding(scaledDp(8, topBarScale), 0, scaledDp(4, topBarScale), 0);
        }
        if (batteryIcon != null) {
            batteryIcon.setLayoutParams(new LinearLayout.LayoutParams(indicatorSize, indicatorSize));
            batteryIcon.setPadding(scaledDp(8, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        if (searchButton != null) {
            searchButton.setTextSize(20f * topBarScale);
            searchButton.setPadding(scaledDp(8, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        if (viewToggleButton != null) {
            viewToggleButton.setTextSize(22f * topBarScale);
            viewToggleButton.setPadding(scaledDp(8, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        if (editButton != null) {
            editButton.setTextSize(22f * topBarScale);
            editButton.setPadding(scaledDp(8, topBarScale), 0, scaledDp(8, topBarScale), 0);
        }
        if (menuButton != null) {
            menuButton.setTextSize(26f * topBarScale);
            menuButton.setPadding(scaledDp(16, topBarScale), 0, scaledDp(16, topBarScale), 0);
        }
        if (fixedTopBar instanceof FrameLayout) {
            FrameLayout container = (FrameLayout) fixedTopBar;
            if (container.getChildCount() > 0 && container.getChildAt(0) instanceof LinearLayout) {
                LinearLayout bar = (LinearLayout) container.getChildAt(0);
                bar.setPadding(0, 0, scaledDp(4, topBarScale), 0);
            }
        }
        if (fixedTopBar != null) {
            fixedTopBar.requestLayout();
        }
    }

    private void applyTopBarGradient(View bar) {
        SharedPreferences prefs = getSharedPreferences(ThemeActivity.PREFS_NAME, MODE_PRIVATE);
        String theme = prefs.getString(ThemeActivity.KEY_THEME, "flow");
        android.graphics.drawable.GradientDrawable gradient = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                getTopBarGradientColors(theme));
        gradient.setCornerRadius(0);
        bar.setBackground(gradient);
    }

    private int[] getTopBarGradientColors(String theme) {
        return AppStyle.barColors(theme);
    }

    private void initStatusIndicators() {
        // WiFi receiver
        wifiReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                Log.d("PocketDoJa_WiFi", "WiFi broadcast received: " + intent.getAction());
                updateWifiIcon();
            }
        };
        IntentFilter wifiFilter = new IntentFilter();
        wifiFilter.addAction(WifiManager.RSSI_CHANGED_ACTION);
        wifiFilter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        wifiFilter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        registerInternalReceiver(wifiReceiver, wifiFilter);
        Log.d("PocketDoJa_WiFi", "WiFi receiver registered");

        // Battery receiver
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                Log.d("PocketDoJa_Battery", "Battery broadcast received: " + intent.getAction());
                updateBatteryIcon();
            }
        };
        IntentFilter batteryFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerInternalReceiver(batteryReceiver, batteryFilter);
        Log.d("PocketDoJa_Battery", "Battery receiver registered");

        // Initial update
        updateWifiIcon();
        updateBatteryIcon();
    }

    /**
     * Registers process-local receivers. RECEIVER_NOT_EXPORTED and the
     * three-argument overload are only available from API 33; Android 7.x uses
     * the two-argument form. These filters only carry protected system
     * broadcasts, so the older overload is sufficient there.
     */
    private void registerInternalReceiver(BroadcastReceiver receiver, IntentFilter filter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private void updateMascotIcon(int percent, boolean charging, boolean present) {
        if (mascotIcon == null) return;
        
        String webpName;
        String gifName;
        String pngName;
        if (!present || charging || percent >= 70) {
            webpName = "icons/happy.webp";
            gifName = "icons/happy.gif";
            pngName = "icons/happy.png";
        } else if (percent >= 40) {
            webpName = "icons/neutral.webp";
            gifName = "icons/neutral.gif";
            pngName = "icons/neutral.png";
        } else {
            webpName = "icons/sad.webp";
            gifName = "icons/sad.gif";
            pngName = "icons/sad.png";
        }
        
        // Try animated WebP on API 28+
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            try (InputStream is = getAssets().open(webpName)) {
                android.graphics.drawable.Drawable drawable = 
                    android.graphics.drawable.AnimatedImageDrawable.createFromStream(is, webpName);
                if (drawable instanceof android.graphics.drawable.AnimatedImageDrawable) {
                    android.graphics.drawable.AnimatedImageDrawable animated = (android.graphics.drawable.AnimatedImageDrawable) drawable;
                    mascotIcon.setImageDrawable(animated);
                    animated.start();
                    Log.d("PocketDoJa_Mascot", "Started animated WebP: " + webpName);
                    return;
                }
            } catch (Exception e) {
                Log.w("PocketDoJa_Mascot", "Failed to load animated WebP: " + webpName, e);
            }
        }
        
        // Try GIF on API 24-27 (using Movie class for animation)
        if (android.os.Build.VERSION.SDK_INT < 28 && android.os.Build.VERSION.SDK_INT >= 24) {
            try {
                // Use a custom GIFView for animation on older APIs
                playGifAnimation(gifName);
                return;
            } catch (Exception e) {
                Log.w("PocketDoJa_Mascot", "Failed to load GIF: " + gifName, e);
            }
        }
        
        // Fallback to static PNG
        Bitmap icon = loadCustomIcon(pngName);
        if (icon != null) {
            mascotIcon.setImageBitmap(icon);
            Log.d("PocketDoJa_Mascot", "Using static PNG: " + pngName);
        } else {
            Log.w("PocketDoJa_Mascot", "No mascot icon found for: " + pngName);
        }
    }

    private void playGifAnimation(String gifName) {
        try (InputStream is = getAssets().open(gifName)) {
            byte[] bytes = icons.readAllBytes(is);
            android.graphics.Movie movie = android.graphics.Movie.decodeByteArray(bytes, 0, bytes.length);
            if (movie != null) {
                // Create custom ImageView that animates the GIF
                mascotIcon.setTag(movie);
                mascotIcon.setImageDrawable(new android.graphics.drawable.Drawable() {
                    private long startTime = android.os.SystemClock.uptimeMillis();
                    
                    @Override
                    public void draw(Canvas canvas) {
                        long now = android.os.SystemClock.uptimeMillis();
                        int relTime = (int) ((now - startTime) % movie.duration());
                        movie.setTime(relTime);
                        canvas.drawBitmap(
                            android.graphics.Bitmap.createBitmap(movie.width(), movie.height(), android.graphics.Bitmap.Config.ARGB_8888),
                            0, 0, null
                        );
                        movie.draw(canvas, 0, 0);
                        invalidateSelf();
                    }
                    
                    @Override
                    public void setAlpha(int alpha) {}
                    
                    @Override
                    public void setColorFilter(ColorFilter colorFilter) {}
                    
                    @Override
                    public int getOpacity() {
                        return android.graphics.PixelFormat.TRANSLUCENT;
                    }
                });
                Log.d("PocketDoJa_Mascot", "Started GIF animation: " + gifName);
            }
        } catch (Exception e) {
            Log.w("PocketDoJa_Mascot", "GIF animation failed: " + gifName, e);
        }
    }

    private void updateWifiIcon() {
        if (wifiIcon == null) return;
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null || !wifiManager.isWifiEnabled()) {
            Log.d("PocketDoJa_WiFi", "WiFi disabled or null manager");
            wifiIcon.setImageBitmap(loadCustomIcon("icons/wifi_no.png"));
            return;
        }
        int rssi = wifiManager.getConnectionInfo().getRssi();
        int level = WifiManager.calculateSignalLevel(rssi, 4);
        Log.d("PocketDoJa_WiFi", "WiFi RSSI: " + rssi + ", level: " + level);
        String iconName = "icons/wifi_" + level + ".png";
        Bitmap icon = loadCustomIcon(iconName);
        if (icon == null) {
            Log.d("PocketDoJa_WiFi", "Custom icon not found, using drawn: " + iconName);
            icon = drawWifiIcon(level, true);
        }
        wifiIcon.setImageBitmap(icon);
    }

    private void updateBatteryIcon() {
        if (batteryIcon == null) return;
        Intent batteryIntent = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (batteryIntent == null) {
            // No battery info (e.g., TV device) - show full battery
            Log.d("PocketDoJa_Battery", "No battery intent, using batt_full");
            batteryIcon.setImageBitmap(loadCustomIcon("icons/batt_full.png"));
            return;
        }
        int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int percent = (level * 100) / scale;
        boolean charging = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN) == BatteryManager.BATTERY_STATUS_CHARGING;
        boolean present = batteryIntent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true);
        
        Log.d("PocketDoJa_Battery", "Battery: level=" + level + ", scale=" + scale + ", percent=" + percent + ", charging=" + charging + ", present=" + present);
        
        String iconName;
        if (!present) {
            iconName = "icons/batt_full.png";
        } else if (charging) {
            iconName = "icons/batt_charge.png";
        } else if (percent >= 100) {
            iconName = "icons/batt_full.png";
        } else if (percent >= 70) {
            iconName = "icons/batt_75.png";
        } else if (percent >= 45) {
            iconName = "icons/batt_50.png";
        } else if (percent >= 15) {
            iconName = "icons/batt_25.png";
        } else {
            iconName = "icons/batt_5.png";
        }
        
        Log.d("PocketDoJa_Battery", "Battery icon: " + iconName);
        Bitmap icon = loadCustomIcon(iconName);
        if (icon == null) {
            Log.d("PocketDoJa_Battery", "Custom icon not found, using drawn");
            icon = drawBatteryIcon(percent, charging, !present);
        }
        batteryIcon.setImageBitmap(icon);
        
        // Update mascot based on battery
        updateMascotIcon(percent, charging, present);
    }

    private void updateSearchIcon() {
        if (searchButton != null) {
            Bitmap icon = loadCustomIcon("icons/search.png");
            if (icon != null) {
                searchButton.setText("");
                searchButton.setCompoundDrawablesWithIntrinsicBounds(null, null, new BitmapDrawable(getResources(), icon), null);
            }
        }
    }

    /** Grid/list toggle artwork. Dimmed in list mode so the current mode reads at a glance. */
    private void updateViewToggleIcon() {
        if (viewToggleButton == null) {
            return;
        }
        Drawable icon = getResources().getDrawable(R.drawable.ic_grid, getTheme()).mutate();
        icon.setTint(themeTextColor());
        icon.setAlpha(isGridView() ? 255 : 140);
        viewToggleButton.setCompoundDrawablesWithIntrinsicBounds(null, null, icon, null);
    }

    /** Edit toggle artwork. Accent tint while the layout is being edited. */
    void updateEditButtonAppearance() {
        if (editButton == null) {
            return;
        }
        Drawable icon = getResources().getDrawable(R.drawable.ic_edit, getTheme()).mutate();
        icon.setTint(editMode ? 0xFF3080FF : themeTextColor());
        editButton.setCompoundDrawablesWithIntrinsicBounds(null, null, icon, null);
    }

    private void startTimeUpdater() {
        if (timeTimer != null) {
            timeTimer.cancel();
        }
        timeTimer = new java.util.Timer();
        timeTimer.scheduleAtFixedRate(new java.util.TimerTask() {
            @Override
            public void run() {
                runOnUiThread(() -> {
                    if (timeView != null) {
                        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
                        timeView.setText(sdf.format(new java.util.Date()));
                    }
                });
            }
        }, 0, 1000);
    }

    private Bitmap loadCustomIcon(String assetPath) {
        try {
            InputStream is = getAssets().open(assetPath);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            is.close();
            if (bitmap != null) {
                int targetSize = dp(28);
                if (bitmap.getWidth() != targetSize || bitmap.getHeight() != targetSize) {
                    bitmap = Bitmap.createScaledBitmap(bitmap, targetSize, targetSize, true);
                }
                return bitmap;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    // Early Android 3D-style WiFi icon (4 arcs with highlight/shadow for 3D effect)
    private Bitmap drawWifiIcon(int level, boolean enabled) {
        int size = dp(28);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2));
        paint.setStrokeCap(Paint.Cap.ROUND);

        int color = enabled ? themeTextColor() : 0xFF888888;
        int highlightColor = enabled ? lightenColor(themeTextColor(), 0.4f) : 0xFFAAAAAA;
        int shadowColor = enabled ? darkenColor(themeTextColor(), 0.4f) : 0xFF666666;

        int centerX = size / 2;
        int centerY = size / 2 + dp(2);

        // Draw 4 arcs for signal levels (back to front for 3D look)
        for (int i = 3; i >= 0; i--) {
            float radius = dp(3) + i * dp(4);
            float sweepAngle = 80;
            float startAngle = 130;

            // Shadow (bottom-right)
            paint.setColor(shadowColor);
            canvas.drawArc(centerX - radius + dp(0.5f), centerY - radius + dp(0.5f),
                    centerX + radius + dp(0.5f), centerY + radius + dp(0.5f),
                    startAngle, sweepAngle, false, paint);

            // Main arc
            if (enabled && i < level) {
                paint.setColor(color);
            } else {
                paint.setColor(0xFF444444);
            }
            canvas.drawArc(centerX - radius, centerY - radius,
                    centerX + radius, centerY + radius,
                    startAngle, sweepAngle, false, paint);

            // Highlight (top-left)
            if (enabled && i < level) {
                paint.setColor(highlightColor);
                canvas.drawArc(centerX - radius - dp(0.5f), centerY - radius - dp(0.5f),
                        centerX + radius - dp(0.5f), centerY + radius - dp(0.5f),
                        startAngle, sweepAngle, false, paint);
            }
        }

        // Center dot
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(enabled ? color : 0xFF888888);
        canvas.drawCircle(centerX, centerY + dp(4), dp(1.5f), paint);

        return bitmap;
    }

    // Early Android 3D-style battery icon (rounded rect with 3D bevel)
    private Bitmap drawBatteryIcon(int percent, boolean charging, boolean noBattery) {
        int size = dp(28);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int bodyColor = themeTextColor();
        int highlightColor = lightenColor(bodyColor, 0.3f);
        int shadowColor = darkenColor(bodyColor, 0.4f);
        int fillColor;
        if (percent <= 15) fillColor = 0xFFFF4444;
        else if (percent <= 40) fillColor = 0xFFFFAA00;
        else fillColor = 0xFF44CC44;

        int bodyW = dp(16);
        int bodyH = dp(12);
        int tipW = dp(2);
        int tipH = dp(4);
        int x = (size - bodyW - tipW) / 2;
        int y = (size - bodyH) / 2;
        int radius = dp(2);

        // Battery body - shadow (bottom-right)
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(shadowColor);
        canvas.drawRoundRect(x + dp(1), y + dp(1), x + bodyW + dp(1), y + bodyH + dp(1), radius, radius, paint);
        // Battery tip shadow
        canvas.drawRect(x + bodyW + dp(1), y + (bodyH - tipH) / 2 + dp(1), x + bodyW + tipW + dp(1), y + (bodyH + tipH) / 2 + dp(1), paint);

        // Battery body - main
        paint.setColor(bodyColor);
        canvas.drawRoundRect(x, y, x + bodyW, y + bodyH, radius, radius, paint);
        // Battery tip
        canvas.drawRect(x + bodyW, y + (bodyH - tipH) / 2, x + bodyW + tipW, y + (bodyH + tipH) / 2, paint);

        // Battery body - highlight (top-left)
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(highlightColor);
        canvas.drawRoundRect(x + dp(0.5f), y + dp(0.5f), x + bodyW - dp(0.5f), y + bodyH - dp(0.5f), radius - dp(0.5f), radius - dp(0.5f), paint);

        // Fill level
        if (percent > 0 || noBattery) {
            int fillW = noBattery ? bodyW - dp(4) : Math.max(dp(2), (int) ((bodyW - dp(4)) * percent / 100f));
            int fillX = x + dp(2);
            int fillY = y + dp(2);
            int fillH = bodyH - dp(4);
            int fillRadius = dp(1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fillColor);
            canvas.drawRoundRect(fillX, fillY, fillX + fillW, fillY + fillH, fillRadius, fillRadius, paint);
            // Fill highlight
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(0.5f));
            paint.setColor(lightenColor(fillColor, 0.3f));
            canvas.drawRoundRect(fillX + dp(0.5f), fillY + dp(0.5f), fillX + fillW - dp(0.5f), fillY + fillH - dp(0.5f), fillRadius - dp(0.5f), fillRadius - dp(0.5f), paint);
        }

        // Charging bolt
        if (charging && !noBattery) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFF00);
            float boltX = x + bodyW / 2f;
            float boltY = y + bodyH / 2f;
            float boltSize = dp(3);
            Path boltPath = new Path();
            boltPath.moveTo(boltX, boltY - boltSize);
            boltPath.lineTo(boltX - boltSize / 2, boltY);
            boltPath.lineTo(boltX, boltY);
            boltPath.lineTo(boltX - boltSize / 2, boltY + boltSize);
            boltPath.lineTo(boltX + boltSize, boltY - boltSize / 2);
            boltPath.lineTo(boltX, boltY - boltSize / 2);
            boltPath.close();
            canvas.drawPath(boltPath, paint);
        }

        return bitmap;
    }

    private int lightenColor(int color, float factor) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        r = Math.min(255, (int) (r + (255 - r) * factor));
        g = Math.min(255, (int) (g + (255 - g) * factor));
        b = Math.min(255, (int) (b + (255 - b) * factor));
        return Color.rgb(r, g, b);
    }

    private int darkenColor(int color, float factor) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        r = (int) (r * (1 - factor));
        g = (int) (g * (1 - factor));
        b = (int) (b * (1 - factor));
        return Color.rgb(r, g, b);
    }

    private void updateFixedTopBarTheme() {
        if (fixedTopBar == null) return;
        // The fixedTopBar is a FrameLayout containing the bar and divider
        // Find the LinearLayout (bar) inside the FrameLayout
        if (fixedTopBar instanceof FrameLayout) {
            FrameLayout container = (FrameLayout) fixedTopBar;
            if (container.getChildCount() > 0) {
                View bar = container.getChildAt(0);
                if (bar instanceof LinearLayout) {
                    applyTopBarGradient(bar);
                    // Update text colors
                    updateTopBarTextColors((LinearLayout) bar);
                }
            }
        }
        // Update search icon for new theme
        updateSearchIcon();
        updateViewToggleIcon();
        updateEditButtonAppearance();
        // Update time text color
        if (timeView != null) {
            timeView.setTextColor(themeTextColor());
        }
    }

    private void updateTopBarTextColors(LinearLayout bar) {
        int textColor = themeTextColor();
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child instanceof TextView) {
                ((TextView) child).setTextColor(textColor);
            } else if (child instanceof EditText) {
                ((EditText) child).setTextColor(textColor);
                ((EditText) child).setHintTextColor(0x80FFFFFF);
            }
        }
    }

    private int keyboardHeightPx() {
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        return Math.max(dp(140), Math.round(screenHeight * 0.46f));
    }

    private DpadKeyboardView buildSearchKeyboard() {
        DpadKeyboardView keyboard = new DpadKeyboardView(this);
        keyboard.setListener(new DpadKeyboardView.Listener() {
            @Override
            public void onText(String text) {
                if (searchBox == null || searchBox.getVisibility() != View.VISIBLE) {
                    return;
                }
                searchBox.getText().append(text);
            }

            @Override
            public void onDelete() {
                if (searchBox == null) {
                    return;
                }
                Editable editable = searchBox.getText();
                if (editable.length() > 0) {
                    editable.delete(editable.length() - 1, editable.length());
                }
            }

            @Override
            public void onSubmit() {
                // Keep the current query and let the D-pad move around the
                // filtered grid; Back still closes/clears the search.
                hideSearchKeyboard();
                if (searchBox != null) {
                    searchBox.clearFocus();
                }
                if (gridContainer != null) {
                    gridContainer.requestFocus();
                }
            }

            @Override
            public void onCancel() {
                toggleSearch();
            }
        });
        return keyboard;
    }

    private boolean isSearchKeyboardVisible() {
        return searchKeyboard != null && searchKeyboard.getVisibility() == View.VISIBLE;
    }

    private boolean showSearchKeyboard() {
        if (searchKeyboard == null || searchBox == null
                || searchBox.getVisibility() != View.VISIBLE) {
            return false;
        }
        searchKeyboard.setVisibility(View.VISIBLE);
        searchKeyboard.bringToFront();
        if (searchBox.hasFocus()) {
            searchBox.setCursorVisible(true);
        }
        searchKeyboard.invalidate();
        return true;
    }

    private void hideSearchKeyboard() {
        if (searchKeyboard != null) {
            searchKeyboard.setVisibility(View.GONE);
        }
    }

    private boolean useSystemKeyboard() {
        return DisplayActivity.isSystemKeyboardEnabled(this);
    }

    private void showSystemKeyboard(android.view.View target) {
        if (target == null) {
            return;
        }
        target.requestFocus();
        target.post(() -> {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(target,
                        android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    void toggleSearch() {
        if (searchBox == null) {
            return;
        }
        if (editMode) {
            // Reordering a filtered subset would make the saved layout
            // surprising, so search waits until edits are saved or discarded.
            Toast.makeText(this, getString(R.string.edit_hint), Toast.LENGTH_SHORT).show();
            return;
        }
        if (searchBox.getVisibility() == View.VISIBLE) {
            searchBox.setText("");
            searchBox.setVisibility(View.GONE);
            hideSearchKeyboard();
            if (titleView != null) {
                titleView.setVisibility(View.VISIBLE);
            }
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
            }
            if (gridContainer != null) {
                gridContainer.post(() -> {
                    if (searchBox.getVisibility() != View.VISIBLE) {
                        gridContainer.requestFocus();
                    }
                });
            }
        } else {
            searchBox.setVisibility(View.VISIBLE);
            if (titleView != null) {
                titleView.setVisibility(View.GONE);
            }
            if (useSystemKeyboard()) {
                hideSearchKeyboard();
                searchBox.setShowSoftInputOnFocus(true);
                showSystemKeyboard(searchBox);
            } else {
                searchBox.setShowSoftInputOnFocus(false);
                showSearchKeyboard();
                searchBox.requestFocus();
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
                }
            }
        }
    }

    private View buildDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(0xFF3A3D45);
        return divider;
    }

    private void showOptionsMenu(View anchor) {
        if (menuPopup != null && menuPopup.isShowing()) {
            menuPopup.dismiss();
            menuPopup = null;
            return;
        }
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setMinimumWidth(dp(180));
        menu.setPadding(dp(4), dp(4), dp(4), dp(4));
        AppStyle.Palette pal = AppStyle.palette(this);
        menu.setBackground(AppStyle.card(pal, dp(10), Math.max(1, dp(1))));

        for (int i : MENU_DISPLAY_ORDER) {
            if (i >= menuItems.length) {
                continue;
            }
            // Save Diagnostics - Dev use only!! Enable/Disable
            if (!SAVE_DIAGNOSTICS_ENABLED && i == MENU_INDEX_SAVE_DIAGNOSTICS) {
                continue;
            }
            final int menuIndex = i;
            String label = menuItems[i];
            TextView item = new TextView(this);
            item.setText(label);
            item.setTextColor(pal.text);
            item.setTypeface(AppStyle.pixel(this, false));
            item.setTextSize(17f);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(18), dp(14), dp(18), dp(14));
            item.setClickable(true);
            item.setFocusable(true);
            // The focused fill below is the only indicator; don't let the
            // platform draw its outline around the same item.
            FocusHighlight.disable(item);
            item.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    GradientDrawable focused = new GradientDrawable();
                    focused.setColor(0x33FFD600);
                    focused.setStroke(dp(3), AppStyle.SELECT);
                    focused.setCornerRadius(dp(6));
                    v.setBackground(focused);
                } else {
                    v.setBackground(null);
                }
            });
            item.setForeground(new RippleDrawable(
                    ColorStateList.valueOf(pal.pressed), null, null));
            item.setOnClickListener(v -> {
                if (menuPopup != null) {
                    menuPopup.dismiss();
                    menuPopup = null;
                }
                onMenuAction(menuIndex);
            });
            menu.addView(item, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        menu.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        PopupWindow popup = new PopupWindow(menu,
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setFocusable(true);
        popup.setElevation(dp(8));
        popup.showAsDropDown(anchor, -(menu.getMeasuredWidth() - anchor.getWidth()), 0);
        menu.post(() -> {
            if (menu.getChildCount() > 0) {
                menu.getChildAt(0).requestFocus();
            }
        });
        menuPopup = popup;
    }

    private void onMenuAction(int index) {
        switch (index) {
            case 0:
                pickImportFolder();
                break;
            case 1:
                startActivity(new Intent(this, KeyMappingActivity.class));
                break;
            case 2:
                startActivity(new Intent(this, DisplayActivity.class));
                break;
            case 3:
                startActivity(new Intent(this, ThemeActivity.class));
                break;
            case 4:
                showAboutDialog();
                break;
            case MENU_INDEX_SORT:
                showSortDialog();
                break;
            case 5:
                bgm.releaseBgm();
                try {
                    opendoja.audio.mld.MLDPCMPlayer.releaseAll();
                    opendoja.audio.mld.MLDPCMPlayer.releaseGenerationsUpTo(Long.MAX_VALUE);
                } catch (Throwable ignored) {
                }
                try {
                    com.nttdocomo.ui.AudioPresenter.releaseAllSessions();
                    com.nttdocomo.ui.AudioPresenter.releaseAll();
                } catch (Throwable ignored) {
                }
                opendoja.host.OpenDoJaLog.info(HomeActivity.class, "Exit pressed: class=" + getClass().getName()
                        + " taskId=" + getTaskId() + " isTaskRoot=" + isTaskRoot());
                android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
                if (am != null) {
                    for (android.app.ActivityManager.AppTask task : am.getAppTasks()) {
                        try {
                            task.finishAndRemoveTask();
                        } catch (Exception ignored) {
                        }
                    }
                }
                finishAndRemoveTask();
                finishAffinity();
                System.exit(0);
                break;
            case 6:
                // Save Diagnostics - Dev use only!! Enable/Disable
                if (SAVE_DIAGNOSTICS_ENABLED) {
                    diagnostics.captureDiagnostics();
                }
                break;
            default:
                break;
        }
    }

    /** Internal value: landscape, used by the landscape control scheme. */
    private static final String ORIENTATION_SENSOR_LANDSCAPE = "sensor_landscape";

    static void applyDisplayOrientation(Activity activity) {
        applyDisplayOrientation(activity, null);
    }

    static void applyDisplayOrientation(Activity activity, String gameId) {
        SharedPreferences prefs = activity.getSharedPreferences(DisplayActivity.PREFS_NAME, MODE_PRIVATE);
        String orientation;
        if (gameId != null && !gameId.isEmpty()) {
            String override = prefs.getString(gameId + "_" + DisplayActivity.KEY_ORIENTATION, DisplayActivity.INHERIT);
            opendoja.host.OpenDoJaLog.info(HomeActivity.class, "applyDisplayOrientation: gameId=" + gameId + " override=" + override);
            if (!override.equals(DisplayActivity.INHERIT)) {
                orientation = override;
            } else if (ControlSchemes.landscapeControls(activity, gameId)) {
                // Landscape controls turn the phone sideways unless the game fixes its own orientation.
                orientation = ORIENTATION_SENSOR_LANDSCAPE;
            } else {
                orientation = prefs.getString(DisplayActivity.KEY_ORIENTATION, DisplayActivity.ORIENTATION_PORTRAIT);
            }
        } else {
            orientation = prefs.getString(DisplayActivity.KEY_ORIENTATION, DisplayActivity.ORIENTATION_PORTRAIT);
        }
        opendoja.host.OpenDoJaLog.info(HomeActivity.class, "applyDisplayOrientation: effective=" + orientation);
        int requested = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        if (DisplayActivity.ORIENTATION_LANDSCAPE.equals(orientation)) {
            requested = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        } else if (DisplayActivity.ORIENTATION_PORTRAIT_REV.equals(orientation)) {
            requested = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT;
        } else if (DisplayActivity.ORIENTATION_LANDSCAPE_REV.equals(orientation)) {
            requested = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE;
        } else if (ORIENTATION_SENSOR_LANDSCAPE.equals(orientation)) {
            // Fixed landscape: the sensor variants stay upright on some phones while the sensor reads portrait.
            requested = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        } else if (DisplayActivity.ORIENTATION_AUTO.equals(orientation)) {
            // All four directions, but the system rotation lock is respected.
            requested = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
        }
opendoja.host.OpenDoJaLog.info(HomeActivity.class, "applyDisplayOrientation: requested=" + requested);
        activity.setRequestedOrientation(requested);
    }
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyDisplayOrientation(this);
        computeGridMetrics();
        applyTopBarScale();
        iconCache.evictAll();
        if (gridContainer != null) {
            refreshGames();
        }
    }

    private void showAboutDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        android.graphics.Typeface regular = pixelifyTypeface(this, false);
        AppStyle.Palette pal = AppStyle.palette(this);

        TextView title = new TextView(this);
        String versionName = "1.2.0"; // this one doesn't matter, it uses PackageManager versionName.
        try {
            versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        title.setText("About Pocket DoJa (" + versionName + ")");
        title.setTypeface(regular);
        title.setTextSize(18f);
        title.setTextColor(pal.text);
        content.addView(title);
    // About section for Pocket Doja
        TextView body = new TextView(this);
        body.setText("Pocket DoJa is an Android-based emulator project based on OpenDoJa, dedicated to exploring and preserving the experience of classic NTT DoCoMo i-mode Java games.\n\n" +
                "The project aims to make these nostalgic mobile games more accessible on modern Android devices, with features including game library management, customizable animated themes, and background music support.\n\n" +
                "Compatibility may vary depending on the game, DoJa version, and device. Some games or features may not work as expected.\n\n" +
                "Disclaimer:\n" +
                "Pocket DoJa does not provide or distribute game files. Users are responsible for obtaining their own files and ensuring their use complies with applicable laws and copyright. Pocket DoJa is not affiliated with or endorsed by NTT DOCOMO, game developers, or publishers. All trademarks belong to their respective owners.\n\n" +
                "Credits:\n" +
                "OpenDoJa - For the original project that made Pocket DoJa possible.\n" +
                "Wandering Hunter (\u6d41\u6d6a\u7684\u730e\u4eba) - For creating the original Android port.\n" +
                "Shibesan (aka DominicTei) - The main developer of Pocket DoJa.\n" +
                "Keitai Archive (keitaiarchive.org) - English and romanized game titles, from its Fully-Working i-Appli collection.\n\n" +
                "Support the Project\n\n" +
                "If you enjoy Pocket DoJa and would like to support its continued development, you can make a voluntary donation using one of the options below.\n\n");
        body.setTypeface(regular);
        body.setTextSize(15f);
        body.setTextColor(pal.text);
        content.addView(body);

        // PayPal row
        LinearLayout paypalRow = new LinearLayout(this);
        paypalRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView paypalLabel = new TextView(this);
        paypalLabel.setText("PayPal: ");
        paypalLabel.setTypeface(regular);
        paypalLabel.setTextColor(pal.text);
        paypalLabel.setTextSize(15f);
        TextView paypalLink = new TextView(this);
        paypalLink.setText("https://www.paypal.com/ncp/payment/CCLQWPK38LFB4");
        paypalLink.setTypeface(regular);
        paypalLink.setTextColor(pal.ink);
        paypalLink.setTextSize(15f);
        paypalLink.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("PayPal", "https://www.paypal.com/ncp/payment/CCLQWPK38LFB4"));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        });
        paypalRow.addView(paypalLabel);
        paypalRow.addView(paypalLink);
        content.addView(paypalRow);

        // Crypto info
        TextView cryptoInfo = new TextView(this);
        cryptoInfo.setText("\nCryptocurrency:\nNetwork: ETH, BSC(BEP-20), and POLYGON based networks are supported!\nCurrency: USDT, BNB, ETH, and POLYGON accepted\n");
        cryptoInfo.setTypeface(regular);
        cryptoInfo.setTextSize(15f);
        cryptoInfo.setTextColor(pal.text);
        content.addView(cryptoInfo);

        // Wallet address row
        LinearLayout walletRow = new LinearLayout(this);
        walletRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView walletLabel = new TextView(this);
        walletLabel.setText("Wallet address: ");
        walletLabel.setTypeface(regular);
        walletLabel.setTextColor(pal.text);
        walletLabel.setTextSize(15f);
        TextView walletAddr = new TextView(this);
        walletAddr.setText("0xB3Edf36f3654779ACdE275744a8cC31C37BE9d6c");
        walletAddr.setTypeface(regular);
        walletAddr.setTextColor(pal.ink);
        walletAddr.setTextSize(15f);
        walletAddr.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Wallet", "0xB3Edf36f3654779ACdE275744a8cC31C37BE9d6c"));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        });
        walletRow.addView(walletLabel);
        walletRow.addView(walletAddr);
        content.addView(walletRow);

        // QR image right under wallet address
        try {
            android.graphics.Bitmap qr = android.graphics.BitmapFactory.decodeStream(getAssets().open("donation/QR.PNG"));
            if (qr != null) {
                ImageView qrView = new ImageView(this);
                qrView.setImageBitmap(qr);
                qrView.setAdjustViewBounds(true);
                qrView.setMaxWidth(dp(200));
                qrView.setMaxHeight(dp(200));
                LinearLayout.LayoutParams qrParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                qrParams.topMargin = dp(8);
                content.addView(qrView, qrParams);
            }
        } catch (Exception ignored) {
        }

        TextView footer = new TextView(this);
        footer.setText("\nDonations are entirely optional and help support ongoing development and preservation efforts.\n\nThank you for your interest in Pocket DoJa!\n\n" +
                "\u00a9 2026 Pocket DoJa. Original themes, artwork, and branding are owned by the Pocket DoJa developer, except where otherwise stated.\n\n" +
                "Pocket DoJa is based on OpenDoJa and distributed under GNU GPLv3. Third-party components remain subject to their respective licenses.\n\n" +
                "Unofficial forks are not necessarily affiliated with or endorsed by the original Pocket DoJa project.");
        footer.setTypeface(regular);
        footer.setTextSize(15f);
        footer.setTextColor(pal.text);
        content.addView(footer);

        scroll.addView(content);
        new AlertDialog.Builder(this)
                .setTitle("About")
                .setView(scroll)
                .setPositiveButton("OK", null)
                .show();
    }
    /** Icon size derives from physical PPI; the grid is a fixed 5 columns per row. */
    boolean isGridView() {
        SharedPreferences prefs = getSharedPreferences("home", MODE_PRIVATE);
        return prefs.getString("viewMode", "grid").equals("grid");
    }

    private void setGridView(boolean grid) {
        SharedPreferences prefs = getSharedPreferences("home", MODE_PRIVATE);
        prefs.edit().putString("viewMode", grid ? "grid" : "list").apply();
    }
    public static volatile boolean gameRunning = false;

    private GLSurfaceView glView;
    ThemeRenderer themeRenderer;
    // The themed home background is decorative and animated; drive it at ~30 fps on demand
    // instead of RENDERMODE_CONTINUOUSLY (which repaints at the display refresh rate, e.g.
    // 60/120 Hz, forever and keeps the device hot even while idle on the game list).
    private static final long GL_FRAME_INTERVAL_MS = 50L; // ~20 fps ambient background
    private android.os.Handler glFrameHandler;
    private Runnable glFrameTick;
    volatile boolean glFrameLoopActive;
    private String appliedGlTheme;

    private int themeTextColor() {
        SharedPreferences prefs = getSharedPreferences(ThemeActivity.PREFS_NAME, MODE_PRIVATE);
        String theme = prefs.getString(ThemeActivity.KEY_THEME, "flow");
        if (theme.equals("flow-midnight")) return 0xFFFFFFFF;
        return 0xFF1A1A1A;
    }

    private int themeSurfaceColor() {
        SharedPreferences prefs = getSharedPreferences(ThemeActivity.PREFS_NAME, MODE_PRIVATE);
        String theme = prefs.getString(ThemeActivity.KEY_THEME, "flow");
        switch (theme) {
            case "flow-azure": return 0x99B3E5FC;
            case "flow-green": return 0x99DCEDC8;
            case "flow-midnight": return 0x99B0BEC5;
            case "flow-dream": return 0x99F8BBD0;
            default: return 0x99FFFFFF;
        }
    }
    private void computeGridMetrics() {
        // Read metrics from the live window display instead of Resources:
        // the LocaleHelper configuration context can freeze Resources to the
        // metrics captured at attach time, which reports stale width values
        // after an orientation change and breaks grid reflow.
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(dm);
        float xdpi = dm.xdpi > 1f ? dm.xdpi : dm.densityDpi;
        columns = 5;
        float usable = dm.widthPixels - 24f * dm.density;
        int cellPx = (int) (usable / columns);
        int icon = Math.min(Math.round(15f * xdpi / 25.4f), (int) (cellPx * 0.78f));
        iconSizePx = Math.max(icon, dp(48));
    }

    void refreshGames() {
        refreshGames(false);
    }

    /**
     * @param forceScan true when edit mode has just been entered and the
     *                  filtered list must be replaced by the full library.
     *                  Otherwise, while editing, the in-memory order wins over
     *                  the persisted order so an activity pause/resume (for
     *                  example opening Theme) cannot silently discard the
     *                  rearrangement the user has not saved yet.
     */
    void refreshGames(boolean forceScan) {
        refreshGames(forceScan, false);
    }

    /**
     * @param keepIfUnchanged true on return to the screen: when the rescan
     *                        finds exactly what is shown, nothing is redrawn.
     */
    void refreshGames(boolean forceScan, boolean keepIfUnchanged) {
        if (!forceScan && editMode && !currentGames.isEmpty()) {
            populateGrid(new ArrayList<>(currentGames));
            return;
        }
        worker.execute(() -> {
            List<GameEntry> games = gameLibrary.scanGames();
            long signature = gameLibrary.librarySignature(games);
            if (isFinishing() || isDestroyed()) {
                return;
            }
            runOnUiThread(() -> {
                // Coming back from Settings or a game usually changes nothing:
                // keep the list on screen instead of rebuilding it.
                if (keepIfUnchanged && signature == shownSignature && !gameItemViews.isEmpty()
                        && currentGames.size() == games.size()) {
                    updateContinueRow();
                    return;
                }
                populateGrid(games);
                shownSignature = signature;
            });
        });
    }

    /** Fingerprint of everything the list shows; equal means nothing to redraw. */
    private void showSortDialog() {
        String current = gameLibrary.sortMode();
        int checked = 0;
        for (int i = 0; i < GameLibrary.SORT_MODES.length; i++) {
            if (GameLibrary.SORT_MODES[i].equals(current)) {
                checked = i;
            }
        }
        String[] labels = {
                getString(R.string.sort_custom),
                getString(R.string.sort_name),
                getString(R.string.sort_recent),
                getString(R.string.sort_play_time),
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.menu_sort)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    // The order belongs to the "All" tab: show it there.
                    getSharedPreferences(HOME_PREFS, MODE_PRIVATE).edit()
                            .putString(GameLibrary.KEY_SORT_MODE, GameLibrary.SORT_MODES[which])
                            .putString(KEY_TAB, TAB_ALL).apply();
                    dialog.dismiss();
                    updateTabViews();
                    refreshGames();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** "2h 05m · 3 days ago" for the list view; empty when never played. */
    private String playInfo(LibraryStats stats) {
        if (stats.lastPlayed <= 0L) {
            return getString(R.string.never_played);
        }
        long minutes = stats.playMillis / 60_000L;
        String time = getString(R.string.play_time_format, minutes / 60L, minutes % 60L);
        CharSequence when = android.text.format.DateUtils.getRelativeTimeSpanString(
                stats.lastPlayed, System.currentTimeMillis(),
                android.text.format.DateUtils.MINUTE_IN_MILLIS);
        return time + " · " + when;
    }

    private String favoriteLabel(GameEntry game) {
        String name = gameLibrary.shownName(game);
        return game.stats.favorite ? "★ " + name : name;
    }

    private void toggleFavorite(GameEntry game) {
        LibraryStats.setFavorite(game.jam, !game.stats.favorite);
        refreshGames();
    }

    /** Pins a home-screen shortcut that opens this game directly (Android 8+). */
    private void addHomeScreenShortcut(GameEntry game) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, R.string.shortcut_unsupported, Toast.LENGTH_LONG).show();
            return;
        }
        android.content.pm.ShortcutManager sm = getSystemService(android.content.pm.ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) {
            Toast.makeText(this, R.string.shortcut_unsupported, Toast.LENGTH_LONG).show();
            return;
        }
        Intent launch = new Intent(this, HomeActivity.class);
        launch.setAction(ACTION_LAUNCH_GAME);
        launch.putExtra(EXTRA_GAME_FILE, game.jam.getName());
        String label = game.displayName == null || game.displayName.isEmpty()
                ? stripExtension(game.jam.getName()) : game.displayName;
        android.content.pm.ShortcutInfo.Builder info = new android.content.pm.ShortcutInfo.Builder(
                this, "game:" + game.jam.getName())
                .setShortLabel(label)
                .setLongLabel(label)
                .setIntent(launch);
        Bitmap shortcutIcon = icons.loadGameIcon(game.jam);
        if (shortcutIcon != null && !shortcutIcon.isRecycled()) {
            info.setIcon(android.graphics.drawable.Icon.createWithBitmap(shortcutIcon));
        } else {
            info.setIcon(android.graphics.drawable.Icon.createWithResource(this, getApplicationInfo().icon));
        }
        try {
            sm.requestPinShortcut(info.build(), null);
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.shortcut_unsupported, Toast.LENGTH_LONG).show();
        }
    }

    static final String ACTION_LAUNCH_GAME = "opendoja.android.LAUNCH_GAME";
    static final String EXTRA_GAME_FILE = "gameFile";

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    /**
     * Starts the game named by a home-screen shortcut. The extra carries only the
     * file name, resolved inside the games folder, so the intent cannot point the
     * emulator at an arbitrary path.
     */
    private void consumeShortcutLaunch() {
        Intent intent = getIntent();
        if (intent == null || !ACTION_LAUNCH_GAME.equals(intent.getAction())) {
            return;
        }
        String fileName = intent.getStringExtra(EXTRA_GAME_FILE);
        setIntent(new Intent(this, HomeActivity.class));
        if (fileName == null || fileName.isEmpty() || fileName.contains("/") || fileName.contains("\\")) {
            return;
        }
        File jam = new File(JamAssets.gamesDir(this), fileName);
        if (!jam.isFile()) {
            Toast.makeText(this, R.string.shortcut_game_missing, Toast.LENGTH_LONG).show();
            return;
        }
        launchJam(jam);
    }

    void persistGameOrder() {
        StringBuilder value = new StringBuilder();
        for (GameEntry game : currentGames) {
            if (value.length() > 0) {
                value.append('\n');
            }
            value.append(game.jam.getName());
        }
        // Saving a hand-made order means the user wants to see it: switch the
        // library back to the custom sort so it is not hidden by another sort.
        getSharedPreferences(HOME_PREFS, MODE_PRIVATE)
                .edit().putString(KEY_GAME_ORDER, value.toString())
                .putString(GameLibrary.KEY_SORT_MODE, GameLibrary.SORT_CUSTOM).apply();
    }

    void populateGrid(List<GameEntry> games) {
        // Any rebuild outside refreshGames makes the remembered fingerprint stale.
        shownSignature = 0L;
        String previousSelection = selectedGamePath;
        updateTabViews();
        // Stops the batches of a build still in progress.
        buildGeneration++;
        gridContainer.removeAllViews();
        currentGames.clear();
        gameItemViews.clear();
        groupHeaders.clear();
        gridRows.clear();
        bindUnits.clear();
        boundUnits.clear();
        decoratedPaths.clear();
        updateContinueRow();
        if (games.isEmpty()) {
            selectedGamePath = null;
            String tab = gameLibrary.effectiveTab();
            if (libraryCount > 0 && TAB_RECENT.equals(tab)) {
                emptyView.setText(R.string.empty_recent);
            } else if (libraryCount > 0 && TAB_FAVORITES.equals(tab)) {
                emptyView.setText(R.string.empty_favorites);
            } else if (libraryCount > 0 && !searchQuery.isEmpty()) {
                emptyView.setText(R.string.empty_search);
            } else {
                emptyView.setText(R.string.no_installed_games);
            }
            buildIndex(games);
            emptyView.setVisibility(View.VISIBLE);
            gridContainer.setVisibility(View.GONE);
            return;
        }
        emptyView.setVisibility(View.GONE);
        gridContainer.setVisibility(View.VISIBLE);
        currentGames.addAll(games);

        BuildState st = new BuildState(games, isGridView(), showsSections(games));
        if (st.grid) {
            st.marginPx = dp(5);
            // Live display width; see computeGridMetrics for why Resources is avoided.
            DisplayMetrics dm = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getMetrics(dm);
            int contentWidth = dm.widthPixels - dp(36 + INDEX_BAR_DP + 2);
            st.cellSize = Math.max(dp(48), (contentWidth - (columns + 1) * st.marginPx) / columns);
            st.inRow = columns;
        }
        if (selectFirstOnNextPopulate) {
            // A new tab starts at its top.
            selectFirstOnNextPopulate = false;
            previousSelection = games.get(0).jam.getAbsolutePath();
            gameScrollView.scrollTo(0, 0);
        }
        // Restore by path (never by list index/object identity): the previous
        // selection, then the last launched game, then the first game.
        int restoreIndex = indexOfPath(games, previousSelection);
        if (restoreIndex < 0) {
            restoreIndex = indexOfPath(games, getSharedPreferences(HOME_PREFS, MODE_PRIVATE)
                    .getString(KEY_LAST_GAME, null));
        }
        if (restoreIndex < 0) {
            restoreIndex = 0;
        }
        // Build what the first screen needs now (up to the selected game) and
        // the rest in small batches, so a big library appears at once.
        int now = editMode ? games.size()
                : Math.min(games.size(), Math.max(FIRST_BATCH, restoreIndex + 4 * columns));
        appendGameItems(st, now);
        final int generation = ++buildGeneration;
        if (now < games.size()) {
            gridContainer.post(new Runnable() {
                @Override
                public void run() {
                    if (generation != buildGeneration) {
                        return;
                    }
                    appendGameItems(st, Math.min(games.size(), st.next + LATER_BATCH));
                    if (st.next < games.size()) {
                        gridContainer.post(this);
                    } else {
                        bindVisibleGames();
                    }
                }
            });
        }

        layoutEditor.applyEditModePresentation(games);
        buildIndex(games);
        selectedGamePath = games.get(restoreIndex).jam.getAbsolutePath();
        updateGameHighlight();
        gridContainer.post(() -> {
            if (searchBox == null || searchBox.getVisibility() != View.VISIBLE) {
                gridContainer.requestFocus();
            }
            ensureSelectedGameVisible();
            bindVisibleGames();
        });
    }

    private static final int FIRST_BATCH = 120;
    private static final int LATER_BATCH = 400;
    /** Bumped on every rebuild so batches of an older build stop. */
    private int buildGeneration;

    private static int indexOfPath(List<GameEntry> games, String path) {
        if (path == null) {
            return -1;
        }
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).jam.getAbsolutePath().equals(path)) {
                return i;
            }
        }
        return -1;
    }

    /** Progress of a library build that may span several frames. */
    private static final class BuildState {
        final List<GameEntry> games;
        final boolean grid;
        final boolean grouped;
        int marginPx;
        int cellSize;
        int next;
        int inRow;
        String group;
        LinearLayout row;

        BuildState(List<GameEntry> games, boolean grid, boolean grouped) {
            this.games = games;
            this.grid = grid;
            this.grouped = grouped;
        }
    }

    /** Adds the boxes (and section headers) of games [st.next, to). */
    private void appendGameItems(BuildState st, int to) {
        List<GameEntry> games = st.games;
        for (int i = st.next; i < to; i++) {
            GameEntry game = games.get(i);
            if (st.grouped && !sectionKey(game).equals(st.group)) {
                st.group = sectionKey(game);
                View header = groupHeader(st.group, games, i);
                gridContainer.addView(header);
                groupHeaders.put(game.jam.getAbsolutePath(), header);
                st.inRow = columns;
            }
            if (st.grid) {
                if (st.inRow >= columns) {
                    st.row = new LinearLayout(this);
                    st.row.setOrientation(LinearLayout.HORIZONTAL);
                    st.row.setGravity(Gravity.START);
                    gridContainer.addView(st.row, matchWrap());
                    gridRows.add(new ArrayList<>());
                    bindUnits.add(new BindUnit(st.row, true));
                    st.inRow = 0;
                }
                st.inRow++;
                gridRows.get(gridRows.size() - 1).add(i);
                LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(
                        st.cellSize, iconSizePx + dp(56));
                cellParams.setMargins(st.marginPx, st.marginPx, st.marginPx, st.marginPx);
                LinearLayout cell = createGameCell(game);
                cell.setLayoutParams(cellParams);
                st.row.addView(cell);
                gameItemViews.put(game.jam.getAbsolutePath(), cell);
                BindUnit unit = bindUnits.get(bindUnits.size() - 1);
                unit.shells.add(cell);
                unit.games.add(game);
                unit.indices.add(i);
            } else {
                LinearLayout row = createGameListRow(game, i + 1);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, listRowHeightPx());
                lp.setMargins(0, 0, 0, dp(8));
                row.setLayoutParams(lp);
                gridContainer.addView(row);
                gameItemViews.put(game.jam.getAbsolutePath(), row);
                BindUnit unit = new BindUnit(row, false);
                unit.shells.add(row);
                unit.games.add(game);
                unit.indices.add(i);
                bindUnits.add(unit);
            }
        }
        st.next = Math.max(st.next, to);
    }

    /** Height of the fixed top bar plus the tab bar. */
    int topChromePx() {
        return dp(56) + dp(TAB_BAR_DP);
    }

    private LinearLayout buildTabBar() {
        AppStyle.Palette pal = AppStyle.palette(this);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.background);
        bar.setBackground(bg);
        bar.setElevation(dp(2));
        int[] labels = {R.string.tab_recent, R.string.tab_favorites, R.string.tab_all, R.string.tab_phone};
        for (int i = 0; i < TABS.length; i++) {
            final String key = TABS[i];
            TextView tab = new TextView(this);
            tab.setText(labels[i]);
            tab.setGravity(Gravity.CENTER);
            tab.setTextSize(14f);
            tab.setSingleLine(true);
            tab.setEllipsize(TextUtils.TruncateAt.END);
            tab.setTypeface(pixelifyTypeface(this, true));
            tab.setPadding(dp(4), 0, dp(4), 0);
            tab.setClickable(true);
            tab.setFocusable(false);
            tab.setOnClickListener(v -> selectTab(key));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            bar.addView(tab, lp);
            tabViews[i] = tab;
        }
        return bar;
    }

    private void updateTabViews() {
        if (tabBar == null) {
            return;
        }
        AppStyle.Palette pal = AppStyle.palette(this);
        String current = gameLibrary.effectiveTab();
        for (int i = 0; i < TABS.length; i++) {
            TextView tab = tabViews[i];
            boolean on = TABS[i].equals(current);
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(dp(18));
            pill.setColor(on ? AppStyle.SELECT : 0x00000000);
            tab.setBackground(pill);
            tab.setTextColor(on ? 0xFF222222 : pal.text);
        }
        // The custom order is edited on the full list, not on a tab.
        float alpha = editMode || !searchQuery.isEmpty() ? 0.4f : 1f;
        for (TextView tab : tabViews) {
            tab.setAlpha(alpha);
        }
    }

    private void selectTab(String key) {
        if (editMode || !searchQuery.isEmpty() || key.equals(gameLibrary.currentTab())) {
            return;
        }
        getSharedPreferences(HOME_PREFS, MODE_PRIVATE).edit().putString(KEY_TAB, key).apply();
        selectFirstOnNextPopulate = true;
        updateTabViews();
        playNavSound();
        List<GameEntry> library = GameLibrary.lastLibrary;
        if (library == null) {
            refreshGames();
            return;
        }
        // Changing tab changes nothing on disk: re-sort the games in memory.
        worker.execute(() -> {
            List<GameEntry> games = gameLibrary.arrangeLibrary(new ArrayList<>(library));
            long signature = gameLibrary.librarySignature(games);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                populateGrid(games);
                shownSignature = signature;
            });
        });
    }

    /** L1/R1 on a controller: previous / next tab. */
    private void cycleTab(int direction) {
        String current = gameLibrary.currentTab();
        int at = 0;
        for (int i = 0; i < TABS.length; i++) {
            if (TABS[i].equals(current)) {
                at = i;
            }
        }
        int next = Math.max(0, Math.min(TABS.length - 1, at + direction));
        selectTab(TABS[next]);
    }

    private LinearLayout buildContinueSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setVisibility(View.GONE);
        TextView title = new TextView(this);
        title.setText(R.string.continue_playing);
        title.setTextColor(AppStyle.palette(this).ink);
        title.setTextSize(15f);
        title.setTypeface(AppStyle.pixel(this, true));
        title.setPadding(dp(8), dp(4), dp(8), dp(4));
        section.addView(title);
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFocusable(false);
        continueRow = new LinearLayout(this);
        continueRow.setOrientation(LinearLayout.HORIZONTAL);
        scroller.addView(continueRow);
        section.addView(scroller, matchWrap());
        return section;
    }

    /** The "Continue playing" row: only on the All tab, outside search and editing. */
    private void updateContinueRow() {
        if (continueSection == null) {
            return;
        }
        List<GameEntry> recent = recentGames;
        boolean show = !editMode && searchQuery.isEmpty() && TAB_ALL.equals(gameLibrary.currentTab())
                && !recent.isEmpty();
        continueSection.setVisibility(show ? View.VISIBLE : View.GONE);
        continueRow.removeAllViews();
        if (!show) {
            return;
        }
        AppStyle.Palette pal = AppStyle.palette(this);
        for (GameEntry game : recent) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(dp(6), dp(8), dp(6), dp(8));
            GradientDrawable tile = new GradientDrawable();
            tile.setColor(themeSurfaceColor());
            tile.setCornerRadius(dp(10));
            tile.setStroke(dp(1), 0xFF2A2E36);
            item.setBackground(tile);
            ImageView icon = new ImageView(this);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            bindIcon(icon, game);
            item.addView(icon, new LinearLayout.LayoutParams(dp(56), dp(56)));
            TextView name = new TextView(this);
            name.setText(gameLibrary.shownName(game));
            name.setTextColor(pal.text);
            name.setTextSize(11f);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nameLp = matchWrap();
            nameLp.topMargin = dp(4);
            item.addView(name, nameLp);
            item.setClickable(true);
            item.setOnClickListener(v -> launchJam(game.jam));
            item.setOnLongClickListener(v -> {
                showGameOptions(game);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(84),
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(4), dp(4), dp(4), dp(8));
            continueRow.addView(item, lp);
        }
    }

    /**
     * Builds the jump index for lists in a meaningful order: names (A-Z,
     * kana rows) or phone groups. Hidden for other orders.
     */
    private void buildIndex(List<GameEntry> games) {
        indexLabels.clear();
        indexStarts.clear();
        String tab = gameLibrary.effectiveTab();
        boolean byPhone = gameLibrary.groupedByPhone();
        boolean byName = !editMode && searchQuery.isEmpty()
                && (TAB_FAVORITES.equals(tab) || (TAB_ALL.equals(tab) && GameLibrary.SORT_NAME.equals(gameLibrary.sortMode())));
        if (byPhone || byName) {
            boolean allTab = TAB_ALL.equals(tab);
            for (int i = 0; i < games.size(); i++) {
                GameEntry g = games.get(i);
                String label = byPhone ? phoneIndexLabel(g.phone)
                        : (allTab && g.stats.favorite ? "\u2605" : nameIndexLabel(gameLibrary.shownName(g)));
                if (!indexLabels.contains(label)) {
                    indexLabels.add(label);
                    indexStarts.add(i);
                }
            }
        }
        if (indexBar != null) {
            boolean show = indexLabels.size() >= 2;
            indexBar.setLabels(show ? indexLabels : new ArrayList<>());
            indexBar.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    private String phoneIndexLabel(String key) {
        if (PhoneSeries.STAR.equals(key)) {
            return "\u2606";
        }
        if (!PhoneSeries.isKnownKey(key) || PhoneSeries.UNKNOWN.equals(key)) {
            return "?";
        }
        String label = PhoneSeries.label(this, key);
        int dot = label.indexOf('\u00B7');
        if (dot >= 0) {
            String after = label.substring(dot + 1).trim();
            int space = after.indexOf(' ');
            return space > 0 ? after.substring(0, space) : after;
        }
        return label;
    }

    /** "A".."Z", a kana row, "#" or a kanji mark for other scripts. */
    private static String nameIndexLabel(String name) {
        if (name == null || name.isEmpty()) {
            return "#";
        }
        String first = java.text.Normalizer.normalize(name.substring(0, Math.min(2, name.length())),
                java.text.Normalizer.Form.NFKC);
        char c = first.isEmpty() ? '#' : first.charAt(0);
        if (c >= 'a' && c <= 'z') {
            c = (char) (c - 'a' + 'A');
        }
        if (c >= 'A' && c <= 'Z') {
            return String.valueOf(c);
        }
        if (c >= 0x30A1 && c <= 0x30F6) {
            c = (char) (c - 0x60);
        }
        if (c == 0x3094) {
            c = 0x3046; // vu sorts with u
        } else if (c == 0x3095 || c == 0x3096) {
            c = 0x304B; // small ka / ke
        }
        if (c >= 0x3041 && c <= 0x3096) {
            int[] starts = {0x3041, 0x304B, 0x3055, 0x305F, 0x306A, 0x306F, 0x307E, 0x3083, 0x3089, 0x308E};
            String rows = "\u3042\u304B\u3055\u305F\u306A\u306F\u307E\u3084\u3089\u308F";
            for (int i = starts.length - 1; i >= 0; i--) {
                if (c >= starts[i]) {
                    return String.valueOf(rows.charAt(i));
                }
            }
        }
        // ASCII symbols, CJK punctuation (brackets...) and other signs: "#".
        if (c < 0x80 || (c >= 0x3000 && c <= 0x303F) || (c >= 0xFF00 && c <= 0xFFEF)
                || !Character.isLetter(c)) {
            return "#";
        }
        return "\u6F22";
    }

    /** Scrolls to the first game of index entry {@code i} and selects it. */
    private void jumpToIndexEntry(int i) {
        if (i < 0 || i >= indexStarts.size() || gameScrollView == null) {
            return;
        }
        int start = indexStarts.get(i);
        if (start >= currentGames.size()) {
            return;
        }
        String path = currentGames.get(start).jam.getAbsolutePath();
        selectedGamePath = path;
        topBarFocusIndex = -1;
        updateTopBarFocus();
        updateGameHighlight();
        View target = groupHeaders.get(path);
        if (target == null) {
            target = gameItemViews.get(path);
        }
        if (target != null) {
            Rect rect = new Rect();
            target.getDrawingRect(rect);
            gameScrollView.offsetDescendantRectToMyCoords(target, rect);
            gameScrollView.scrollTo(0, Math.max(0, rect.top - topChromePx() - dp(6)));
        }
        if (gridContainer != null) {
            gridContainer.requestFocus();
        }
    }

    /** L2/R2: start of the previous / next index entry. */
    private void jumpSection(int direction) {
        if (indexStarts.isEmpty() || selectedGamePath == null) {
            return;
        }
        int pos = 0;
        for (int i = 0; i < currentGames.size(); i++) {
            if (currentGames.get(i).jam.getAbsolutePath().equals(selectedGamePath)) {
                pos = i;
                break;
            }
        }
        int entry = 0;
        for (int i = 0; i < indexStarts.size(); i++) {
            if (indexStarts.get(i) <= pos) {
                entry = i;
            }
        }
        int target;
        if (direction < 0) {
            target = pos > indexStarts.get(entry) ? entry : entry - 1;
        } else {
            target = entry + 1;
        }
        if (target >= 0 && target < indexStarts.size()) {
            jumpToIndexEntry(target);
            showIndexBubble(indexLabels.get(target));
            indexBubble.removeCallbacks(hideIndexBubble);
            indexBubble.postDelayed(hideIndexBubble, 600L);
            playNavSound();
        }
    }

    private final Runnable hideIndexBubble = () -> {
        if (indexBubble != null) {
            indexBubble.setVisibility(View.GONE);
        }
    };

    private void showIndexBubble(String label) {
        if (indexBubble == null) {
            return;
        }
        AppStyle.Palette pal = AppStyle.palette(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.card);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(3), AppStyle.SELECT);
        indexBubble.setBackground(bg);
        indexBubble.setTextColor(pal.ink);
        indexBubble.setText(label);
        indexBubble.setVisibility(View.VISIBLE);
    }

    /** The A-Z / phone strip on the right edge: drag it to jump. */
    private static final class IndexBar extends View {
        private final HomeActivity home;
        private final List<String> labels = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastPicked = -1;
        private boolean touching;

        IndexBar(HomeActivity home) {
            super(home);
            this.home = home;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(pixelifyTypeface(home, true));
        }

        void setLabels(List<String> values) {
            labels.clear();
            labels.addAll(values);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (labels.isEmpty()) {
                return;
            }
            AppStyle.Palette pal = AppStyle.palette(home);
            float w = getWidth();
            float h = getHeight();
            if (touching) {
                paint.setColor(pal.card);
                canvas.drawRoundRect(new RectF(0, 0, w, h), w / 2f, w / 2f, paint);
            }
            float slot = h / labels.size();
            float size = Math.min(slot * 0.72f, home.dp(13));
            paint.setTextSize(size);
            paint.setColor(pal.ink);
            for (int i = 0; i < labels.size(); i++) {
                float y = slot * i + slot / 2f + size / 3f;
                canvas.drawText(labels.get(i), w / 2f, y, paint);
            }
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent event) {
            if (labels.isEmpty()) {
                return false;
            }
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                case android.view.MotionEvent.ACTION_MOVE: {
                    if (!touching) {
                        touching = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        invalidate();
                    }
                    int i = (int) (event.getY() / getHeight() * labels.size());
                    i = Math.max(0, Math.min(labels.size() - 1, i));
                    if (i != lastPicked) {
                        lastPicked = i;
                        home.showIndexBubble(labels.get(i));
                        home.jumpToIndexEntry(i);
                    }
                    return true;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    touching = false;
                    lastPicked = -1;
                    invalidate();
                    home.indexBubble.removeCallbacks(home.hideIndexBubble);
                    home.indexBubble.postDelayed(home.hideIndexBubble, 300L);
                    return true;
                default:
                    return true;
            }
        }
    }

    private int listRowHeightPx() {
        return dp(58);
    }

    /**
     * Fills in the boxes near the visible part of the library and empties the
     * ones far from it. Called after layout and on every scroll.
     */
    void bindVisibleGames() {
        if (gameScrollView == null || gridContainer == null || bindUnits.isEmpty()) {
            return;
        }
        int screen = Math.max(gameScrollView.getHeight(), dp(400));
        int scrollY = gameScrollView.getScrollY();
        int base = gridContainer.getTop();
        int from = scrollY - screen;
        int to = scrollY + 2 * screen;
        // Units are in vertical order: binary search the first one in range.
        int lo = 0;
        int hi = bindUnits.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (base + bindUnits.get(mid).container.getBottom() < from) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        for (int i = lo; i < bindUnits.size(); i++) {
            BindUnit unit = bindUnits.get(i);
            if (base + unit.container.getTop() > to) {
                break;
            }
            bindUnit(unit);
        }
        int keepFrom = scrollY - 4 * screen;
        int keepTo = scrollY + 5 * screen;
        for (int i = boundUnits.size() - 1; i >= 0; i--) {
            BindUnit unit = boundUnits.get(i);
            int top = base + unit.container.getTop();
            if (top > keepTo || base + unit.container.getBottom() < keepFrom) {
                unbindUnit(unit);
                boundUnits.remove(i);
            }
        }
    }

    private void bindUnit(BindUnit unit) {
        if (unit.bound) {
            return;
        }
        unit.bound = true;
        boundUnits.add(unit);
        for (int k = 0; k < unit.shells.size(); k++) {
            if (unit.grid) {
                fillGameCell(unit.shells.get(k), unit.games.get(k));
            } else {
                fillGameListRow(unit.shells.get(k), unit.games.get(k), unit.indices.get(k) + 1);
            }
            if (editMode) {
                // Only boxes on or near the screen wobble; thousands of endless
                // animations made edit mode crawl.
                layoutEditor.wobble(unit.games.get(k).jam.getAbsolutePath(), unit.shells.get(k), unit.indices.get(k));
            }
        }
    }

    private void unbindUnit(BindUnit unit) {
        unit.bound = false;
        for (int k = 0; k < unit.shells.size(); k++) {
            Animator animator = layoutEditor.wobbleAnimators.remove(unit.games.get(k).jam.getAbsolutePath());
            if (animator != null) {
                animator.cancel();
            }
            unit.shells.get(k).removeAllViews();
        }
    }

    /** Shows the game's icon, loading it in the background when not cached. */
    private void bindIcon(ImageView view, GameEntry game) {
        String path = game.jam.getAbsolutePath();
        view.setTag(path);
        Bitmap cached = cachedIcon(game.jam);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        iconWorker.execute(() -> {
            if (!path.equals(view.getTag())) {
                return;
            }
            Bitmap icon = icons.loadGameIcon(game.jam);
            runOnUiThread(() -> {
                if (path.equals(view.getTag())) {
                    view.setImageBitmap(icon);
                }
            });
        });
    }

    /** The icon from the memory cache, or null when it still has to be loaded. */
    private Bitmap cachedIcon(File jam) {
        File custom = new File(jam.getParentFile(), stripExtension(jam.getName()) + ".icon.png");
        if (custom.exists()) {
            return null;
        }
        File jar = siblingFile(jam, ".jar");
        String key = jam.getAbsolutePath() + ":" + jam.lastModified()
                + ":" + (jar != null && jar.exists() ? jar.lastModified() : 0);
        return iconCache.get(key);
    }

    private static final String SECTION_FAVORITES = "#favorites";
    private static final String SECTION_ALL = "#all";

    /**
     * Headers split the library when it has favourites (a "Favorites" section
     * on top) or is ordered by phone. Never while editing the custom order.
     */
    private boolean showsSections(List<GameEntry> games) {
        if (editMode) {
            return false;
        }
        if (gameLibrary.groupedByPhone()) {
            return true;
        }
        if (!TAB_ALL.equals(gameLibrary.effectiveTab())) {
            return false;
        }
        for (GameEntry game : games) {
            if (game.stats.favorite) {
                return true;
            }
        }
        return false;
    }

    private String sectionKey(GameEntry game) {
        if (gameLibrary.groupedByPhone()) {
            return game.phone;
        }
        return game.stats.favorite ? SECTION_FAVORITES : SECTION_ALL;
    }

    private String sectionLabel(String key) {
        if (SECTION_FAVORITES.equals(key)) {
            return getString(R.string.section_favorites);
        }
        if (SECTION_ALL.equals(key)) {
            return getString(R.string.section_all);
        }
        return PhoneSeries.label(this, key);
    }

    /** "DoJa 5.1 · 905i / 906i   12" above the first game of a section. */
    private View groupHeader(String key, List<GameEntry> games, int start) {
        int count = 0;
        for (int i = start; i < games.size() && sectionKey(games.get(i)).equals(key); i++) {
            count++;
        }
        AppStyle.Palette pal = AppStyle.palette(this);
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), dp(start == 0 ? 4 : 14), dp(8), dp(4));
        TextView title = new TextView(this);
        title.setText(sectionLabel(key));
        title.setTextColor(pal.ink);
        title.setTextSize(15f);
        title.setTypeface(AppStyle.pixel(this, true));
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = new TextView(this);
        badge.setText(String.valueOf(count));
        badge.setTextColor(pal.text);
        badge.setTextSize(12f);
        badge.setPadding(dp(8), dp(2), dp(8), dp(2));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(pal.card);
        pill.setCornerRadius(dp(10));
        pill.setStroke(Math.max(1, dp(1)), pal.outline);
        badge.setBackground(pill);
        header.addView(badge);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        header.setLayoutParams(lp);
        return header;
    }

    private LinearLayout createGameListRow(GameEntry game, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable tile = new GradientDrawable();
        tile.setColor(themeSurfaceColor());
        tile.setCornerRadius(dp(8));
        tile.setStroke(dp(1), 0xFF2A2E36);
        row.setBackground(tile);
        row.setTag(game.jam.getAbsolutePath());
        row.setClickable(true);
        row.setFocusable(false);
        row.setOnClickListener(v -> onGameTapped(game));
        row.setOnLongClickListener(v -> {
            // Move the selection to the pressed game first so the highlight
            // matches the item whose options are about to open.
            selectedGamePath = game.jam.getAbsolutePath();
            updateGameHighlight();
            ensureSelectedGameVisible();
            showGameOptions(game);
            return true;
        });
        return row;
    }

    /** Creates the contents of a list row made by {@link #createGameListRow}. */
    private void fillGameListRow(LinearLayout row, GameEntry game, int index) {
        TextView number = new TextView(this);
        number.setText(index + ".");
        number.setTextColor(0xFF888888);
        number.setTextSize(14f);
        number.setPadding(0, 0, dp(8), 0);
        row.addView(number);

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bindIcon(icon, game);
        row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(8), 0, dp(8), 0);
        TextView name = new TextView(this);
        name.setText(favoriteLabel(game));
        name.setTextColor(themeTextColor());
        name.setTypeface(pixelifyTypeface(this, false));
        name.setTextSize(14f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(name);
        TextView info = new TextView(this);
        // "Both" keeps the original title and adds the romaji in front of the play info.
        info.setText(game.romaji != null && GameLibrary.NAME_BOTH.equals(gameLibrary.nameStyle())
                ? game.romaji + " \u00B7 " + playInfo(game.stats) : playInfo(game.stats));
        info.setTextColor(0xFF888888);
        info.setTextSize(11f);
        info.setSingleLine(true);
        info.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(info);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(texts, nameParams);

        File jar = siblingFile(game.jam, ".jar");
        String sizeText = (jar != null && jar.exists()) ? (jar.length() / 1024) + " KB" : "";
        TextView size = new TextView(this);
        size.setText(sizeText);
        size.setTextColor(0xFF888888);
        size.setTextSize(12f);
        row.addView(size);
    }

    private void confirmResetGameData(GameEntry game) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.reset_data_title))
                .setMessage(getString(R.string.reset_data_message))
                .setPositiveButton(android.R.string.ok, (dialog, which) -> resetGameData(game))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void resetGameData(GameEntry game) {
        File jam = game.jam;
        String base = stripExtension(jam.getName());
        File dir = jam.getParentFile();
        File sp = new File(dir, base + ".sp");
        // Prefer the pristine import-time snapshot; fall back to the bundled sp/ copy.
        File bundled = new File(new File(dir, "sp"), base + ".sp");
        if (!SaveBaseline.exists(dir, base) && !bundled.exists()) {
            Toast.makeText(this, getString(R.string.reset_data_unavailable), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (!SaveBaseline.restore(dir, base, sp)) {
                java.nio.file.Files.copy(bundled.toPath(), sp.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                java.nio.file.Files.deleteIfExists(new File(sp.getAbsolutePath() + ".undo").toPath());
            } catch (IOException ignored) {
            }
            Toast.makeText(this, getString(R.string.reset_data_done), Toast.LENGTH_SHORT).show();
        } catch (IOException exception) {
            Toast.makeText(this, getString(R.string.reset_data_failed) + " " + exception.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
        refreshGames();
    }

    private void showRenameDialog(GameEntry game) {
        if (game == null) {
            return;
        }
        if (DisplayActivity.isSystemKeyboardEnabled(this)) {
            showRenameDialogWithSystemKeyboard(game);
        } else {
            showRenameDialogWithDpadKeyboard(game);
        }
    }

    private void showRenameDialogWithDpadKeyboard(GameEntry game) {
        if (rootView == null) {
            return;
        }
        closeRenameOverlay();
        renameTarget = game;
        renameText = game.displayName == null ? "" : game.displayName;

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xB3000000);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        FocusHighlight.disable(overlay);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(16), dp(20), dp(16));
        AppStyle.Palette pal = AppStyle.palette(this);
        panel.setBackground(AppStyle.card(pal, dp(14), Math.max(1, dp(1))));

        TextView title = new TextView(this);
        title.setText(R.string.rename_title);
        title.setTextColor(pal.text);
        title.setTextSize(20f);
        title.setTypeface(AppStyle.pixel(this, true));
        panel.addView(title, matchWrap());

        renameDisplay = new TextView(this);
        renameDisplay.setText(renameText);
        renameDisplay.setTextColor(pal.text);
        renameDisplay.setTextSize(18f);
        renameDisplay.setSingleLine(true);
        renameDisplay.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams displayParams = matchWrap();
        displayParams.topMargin = dp(10);
        panel.addView(renameDisplay, displayParams);

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        panelParams.gravity = Gravity.TOP;
        panelParams.setMargins(dp(16), dp(64), dp(16), 0);
        overlay.addView(panel, panelParams);

        DpadKeyboardView keyboard = new DpadKeyboardView(this);
        keyboard.setListener(new DpadKeyboardView.Listener() {
            @Override
            public void onText(String text) {
                renameText = renameText + text;
                updateRenameDisplay();
            }

            @Override
            public void onDelete() {
                if (!renameText.isEmpty()) {
                    renameText = renameText.substring(0, renameText.length() - 1);
                    updateRenameDisplay();
                }
            }

            @Override
            public void onSubmit() {
                commitRename();
            }

            @Override
            public void onCancel() {
                closeRenameOverlay();
            }
        });
        FrameLayout.LayoutParams keyboardParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, keyboardHeightPx());
        keyboardParams.gravity = Gravity.BOTTOM;
        overlay.addView(keyboard, keyboardParams);

        renameKeyboard = keyboard;
        renameOverlay = overlay;
        rootView.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        overlay.requestFocus();
    }

    private void showRenameDialogWithSystemKeyboard(GameEntry game) {
        final EditText input = new EditText(this);
        input.setText(game.displayName == null ? "" : game.displayName);
        input.setSingleLine(true);
        input.setSelection(input.getText().length());
        input.setShowSoftInputOnFocus(true);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.rename_title)
                .setView(input)
                .setPositiveButton(R.string.edit_buttons_ok, (d, which) ->
                        saveRename(game, input.getText().toString()))
                .setNegativeButton(R.string.edit_buttons_cancel, null)
                .create();
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                saveRename(game, input.getText().toString());
                dialog.dismiss();
                return true;
            }
            return false;
        });
        dialog.setOnShowListener(d -> {
            input.requestFocus();
            input.setSelection(input.getText().length());
            input.postDelayed(() ->
                    showSystemKeyboard(input), 150);
        });
        dialog.show();
    }

    private void updateRenameDisplay() {
        if (renameDisplay != null) {
            renameDisplay.setText(renameText);
        }
    }

    private void commitRename() {
        GameEntry target = renameTarget;
        String newName = renameText;
        closeRenameOverlay();
        saveRename(target, newName);
    }

    private void saveRename(GameEntry target, String rawName) {
        String newName = rawName == null ? "" : rawName.trim();
        if (target == null || newName.isEmpty()) {
            return;
        }
        File nameFile = new File(target.jam.getParentFile(),
                stripExtension(target.jam.getName()) + ".name.txt");
        try (FileOutputStream fos = new FileOutputStream(nameFile)) {
            fos.write(newName.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
        refreshGames();
    }

    private void closeRenameOverlay() {
        if (renameOverlay != null && rootView != null) {
            rootView.removeView(renameOverlay);
        }
        renameOverlay = null;
        renameKeyboard = null;
        renameDisplay = null;
        renameTarget = null;
        renameText = "";
        if (gridContainer != null) {
            gridContainer.requestFocus();
        }
    }
    private void showGameOptions(GameEntry game) {
        if (editMode) {
            return;
        }
        // Library extras come first; the rest keep their original indices.
        String[] items = new String[gameOptions.length + 3];
        items[0] = getString(game.stats.favorite ? R.string.opt_unfavorite : R.string.opt_favorite);
        items[1] = getString(R.string.opt_add_shortcut);
        items[2] = getString(R.string.opt_phone, PhoneSeries.label(this, game.phone));
        System.arraycopy(gameOptions, 0, items, 3, gameOptions.length);
        new AlertDialog.Builder(this)
                .setItems(items, (dialog, item) -> {
                    if (item == 0) {
                        toggleFavorite(game);
                        return;
                    }
                    if (item == 1) {
                        addHomeScreenShortcut(game);
                        return;
                    }
                    if (item == 2) {
                        showPhonePicker(game);
                        return;
                    }
                    int which = item - 3;
                    if (which == 0) {
                        // Always use the built-in picker so the flow is identical
                        // on devices with and without DocumentsUI.
                        pickImageFileCustom(game);
                    } else if (which == 1) {
                        File customIcon = new File(game.jam.getParentFile(), stripExtension(game.jam.getName()) + ".icon.png");
                        if (customIcon.exists()) customIcon.delete();
                        refreshGames();
                    } else if (which == 2) {
                        showRenameDialog(game);
                    } else if (which == 3) {
                        Intent intent = new Intent(this, DisplayActivity.class);
                        intent.putExtra("gameId", game.jam.getName());
                        startActivity(intent);
                    } else if (which == 4) {
                        dataTransfer.startExportSave(game);
                    } else if (which == 5) {
                        dataTransfer.startImportSave(game);
                    } else if (which == 6) {
                        Intent kmIntent = new Intent(this, KeyMappingActivity.class);
                        kmIntent.putExtra("gameId", game.jam.getName());
                        startActivity(kmIntent);
                    } else if (which == 7) {
                        confirmResetGameData(game);
                    } else if (which == 8) {
                        dataTransfer.pickSdDataFolder(game);
                    } else {
                        confirmRemoveGame(game);
                    }
                })
                .show();
    }
    /**
     * Lets the user put a game in a phone group by hand, or return it to the
     * group found automatically.
     */
    private void showPhonePicker(GameEntry game) {
        boolean manual = PhoneSeries.isKnownKey(game.stats.phone);
        String[] labels = new String[PhoneSeries.ORDER.length + 1];
        labels[0] = getString(R.string.phone_auto, PhoneSeries.label(this, game.phoneAuto));
        int selected = 0;
        for (int i = 0; i < PhoneSeries.ORDER.length; i++) {
            labels[i + 1] = PhoneSeries.label(this, PhoneSeries.ORDER[i]);
            if (manual && PhoneSeries.ORDER[i].equals(game.stats.phone)) {
                selected = i + 1;
            }
        }
        new SettingsUi(this).choose(getString(R.string.phone_pick_title), labels, selected,
                which -> {
                    LibraryStats.setPhone(game.jam, which == 0 ? null : PhoneSeries.ORDER[which - 1]);
                    refreshGames();
                });
    }

    /**
     * Asks before removing a game. Its conversion cache is always removed with
     * it; the save and SD data are kept unless the box is ticked, so a game
     * re-imported later picks up where it left off.
     */
    private void confirmRemoveGame(GameEntry game) {
        File jam = game.jam;
        java.util.List<File> sdFolders = StorageUsage.sdFoldersOnlyFor(this, jam);
        long dataBytes = StorageUsage.saveBytesFor(jam);
        for (File folder : sdFolders) {
            dataBytes += StorageUsage.sizeOf(folder);
        }
        android.widget.CheckBox alsoData = new android.widget.CheckBox(this);
        alsoData.setText(getString(R.string.remove_game_data,
                android.text.format.Formatter.formatShortFileSize(this, dataBytes)));
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(alsoData);
        new AlertDialog.Builder(this)
                .setTitle(game.displayName)
                .setMessage(R.string.remove_game_message)
                .setView(box)
                .setPositiveButton(R.string.remove_game_confirm, (d, w) -> {
                    removeGame(jam, alsoData.isChecked() ? sdFolders : null);
                    refreshGames();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Removes a game, its cache and, when {@code sdFolders} is non-null, its data. */
    private void removeGame(File jam, java.util.List<File> sdFolders) {
        File dir = jam.getParentFile();
        String base = stripExtension(jam.getName());
        String[] always = {".jam", ".jar", ".icon.png", ".name.txt", ".dex", ".jar.dex.ok",
                ".jar.sjisfix.jar"};
        String[] data = {".sp", ".sp.undo", SaveBaseline.LEGACY_SUFFIX, SaveBaseline.SUFFIX};
        for (String suffix : always) {
            File f = new File(dir, base + suffix);
            if (f.exists()) f.delete();
        }
        deleteMatchingRecursive(new File(getCodeCacheDir(), "jam-dex"),
                base.toLowerCase(java.util.Locale.ROOT));
        LibraryStats.delete(jam);
        if (sdFolders != null) {
            for (String suffix : data) {
                File f = new File(dir, base + suffix);
                if (f.exists()) f.delete();
            }
            for (File folder : sdFolders) {
                deleteRecursively(folder);
            }
        }
    }

    private LinearLayout createGameCell(GameEntry game) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(6), dp(10), dp(6), dp(10));
        cell.setClickable(true);
        cell.setFocusable(false);

        GradientDrawable tile = new GradientDrawable();
        tile.setColor(themeSurfaceColor());
        tile.setCornerRadius(dp(10));
        tile.setStroke(dp(1), 0xFF2A2E36);
        cell.setBackground(tile);

        cell.setTag(game.jam.getAbsolutePath());
        cell.setOnClickListener(v -> onGameTapped(game));
        cell.setOnLongClickListener(v -> {
            // Move the selection to the pressed game first so the highlight
            // matches the item whose options are about to open.
            selectedGamePath = game.jam.getAbsolutePath();
            updateGameHighlight();
            ensureSelectedGameVisible();
            showGameOptions(game);
            return true;
        });
        LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(iconSizePx + dp(40), iconSizePx + dp(56));
        cellLp.setMargins(dp(5), dp(5), dp(5), dp(5));
        cell.setLayoutParams(cellLp);
        return cell;
    }

    /** Creates the contents of a grid cell made by {@link #createGameCell}. */
    private void fillGameCell(LinearLayout cell, GameEntry game) {
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bindIcon(icon, game);
        cell.addView(icon, new LinearLayout.LayoutParams(iconSizePx, iconSizePx));

        TextView name = new TextView(this);
        name.setText(favoriteLabel(game));
        name.setTextColor(themeTextColor());
        name.setTypeface(pixelifyTypeface(this, false));
        name.setTextSize(13f);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(1);
        name.setSingleLine(true);
        name.setHorizontallyScrolling(true);
        name.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        // Scroll long names once instead of forever: an infinite marquee on
        // every grid cell keeps the whole grid redrawing constantly, which
        // burns CPU and heats up the device.
        name.setMarqueeRepeatLimit(1);
        name.setSelected(true);
        LinearLayout.LayoutParams nameParams = matchWrap();
        nameParams.topMargin = dp(6);
        cell.addView(name, nameParams);
    }

    // ------------------------------------------------------------------
    // Home-screen game navigation (touch + DPad/controller)
    // ------------------------------------------------------------------
    private void onGameTapped(GameEntry game) {
        String path = game.jam.getAbsolutePath();
        if (editMode) {
            // Selecting is still useful for the controller, but launching and
            // the game options menu stay disabled until editing finishes.
            selectedGamePath = path;
            updateGameHighlight();
            ensureSelectedGameVisible();
            if (gridContainer != null) {
                gridContainer.requestFocus();
            }
            return;
        }
        if (path.equals(selectedGamePath)) {
            launchJam(game.jam);
            return;
        }
        selectedGamePath = path;
        updateGameHighlight();
        ensureSelectedGameVisible();
        if (gridContainer != null) {
            gridContainer.requestFocus();
        }
    }

    void updateGameHighlight() {
        // Only the boxes whose state changes are repainted: repainting every
        // game on each D-pad step made big libraries crawl.
        boolean gridFocused = topBarFocusIndex < 0;
        java.util.Set<String> wanted = new java.util.HashSet<>();
        if (gridFocused && selectedGamePath != null) {
            wanted.add(selectedGamePath);
        }
        if (editMode && layoutEditor.dragHoverPath != null && !layoutEditor.dragHoverPath.equals(layoutEditor.dragGamePath)) {
            wanted.add(layoutEditor.dragHoverPath);
        }
        java.util.Set<String> touched = new java.util.HashSet<>(decoratedPaths);
        touched.addAll(wanted);
        for (String path : touched) {
            boolean selected = gridFocused && path.equals(selectedGamePath);
            boolean dropTarget = editMode && path.equals(layoutEditor.dragHoverPath) && !path.equals(layoutEditor.dragGamePath);
            applyGameItemBackground(gameItemViews.get(path), selected, dropTarget);
        }
        decoratedPaths.clear();
        decoratedPaths.addAll(wanted);
    }

    private void applyGameItemBackground(View item, boolean selected, boolean dropTarget) {
        if (item == null) {
            return;
        }
        // List rows are direct children of the grid container; grid cells are
        // children of a per-row LinearLayout.
        boolean listStyle = item.getParent() == gridContainer;
        GradientDrawable tile = new GradientDrawable();
        tile.setColor(themeSurfaceColor());
        tile.setCornerRadius(dp(listStyle ? 8 : 10));
        int strokeColor = selected ? 0xFFFFD600 : (dropTarget ? 0xFF4FC3F7 : 0xFF2A2E36);
        int strokeWidth = (selected || dropTarget) ? 4 : 1;
        tile.setStroke(dp(strokeWidth), strokeColor);
        item.setBackground(tile);
    }

    void ensureSelectedGameVisible() {
        if (gameScrollView == null || selectedGamePath == null) {
            return;
        }
        View target = gameItemViews.get(selectedGamePath);
        if (target == null || target.getWidth() == 0) {
            return;
        }
        // offsetDescendantRectToMyCoords returns the item's bounds in the
        // ScrollView's CONTENT coordinates (the ScrollView's own scroll is not
        // subtracted), so the visible bounds must include getScrollY().
        Rect rect = new Rect();
        target.getDrawingRect(rect);
        gameScrollView.offsetDescendantRectToMyCoords(target, rect);
        View header = groupHeaders.get(selectedGamePath);
        if (header != null && header.getHeight() > 0) {
            // The first game of a group brings its header into view too.
            Rect headerRect = new Rect();
            header.getDrawingRect(headerRect);
            gameScrollView.offsetDescendantRectToMyCoords(header, headerRect);
            rect.top = Math.min(rect.top, headerRect.top);
        }
        int topBound = gameScrollView.getScrollY() + topChromePx() + dp(8);
        int bottomBound = gameScrollView.getScrollY() + gameScrollView.getHeight() - dp(8);
        int delta = 0;
        if (rect.top < topBound) {
            delta = rect.top - topBound;
        } else if (rect.bottom > bottomBound) {
            delta = rect.bottom - bottomBound;
        }
        if (delta != 0) {
            // Scroll to an absolute target position so rapid key presses stay
            // accurate even while the smooth scroll from a previous press is
            // still animating (recomputed deltas never compound).
            gameScrollView.smoothScrollTo(0, gameScrollView.getScrollY() + delta);
        }
    }

    private void moveSelection(int dx, int dy) {
        if (currentGames.isEmpty()) {
            return;
        }
        int index = indexOfGame(selectedGamePath);
        if (index < 0) {
            index = 0;
        }
        int count = currentGames.size();
        int next = index;
        if (isGridView() && !gridRows.isEmpty()) {
            // Rows can be short (the end of a phone group), so move by the
            // rows actually laid out rather than by index arithmetic.
            int r = 0;
            int c = 0;
            for (int i = 0; i < gridRows.size(); i++) {
                int at = gridRows.get(i).indexOf(index);
                if (at >= 0) {
                    r = i;
                    c = at;
                    break;
                }
            }
            List<Integer> rowItems = gridRows.get(r);
            if (dx < 0 && c > 0) {
                next = rowItems.get(c - 1);
            } else if (dx > 0 && c < rowItems.size() - 1) {
                next = rowItems.get(c + 1);
            }
            if (dy < 0 && r > 0) {
                List<Integer> above = gridRows.get(r - 1);
                next = above.get(Math.min(c, above.size() - 1));
            } else if (dy > 0 && r < gridRows.size() - 1) {
                List<Integer> below = gridRows.get(r + 1);
                next = below.get(Math.min(c, below.size() - 1));
            }
        } else if (dy != 0) {
            next = Math.max(0, Math.min(count - 1, index + dy));
        }
        if (next == index) {
            ensureSelectedGameVisible();
            return;
        }
        selectedGamePath = currentGames.get(next).jam.getAbsolutePath();
        updateGameHighlight();
        ensureSelectedGameVisible();
        playNavSound();
    }

    int indexOfGame(String path) {
        if (path == null) {
            return -1;
        }
        for (int i = 0; i < currentGames.size(); i++) {
            if (path.equals(currentGames.get(i).jam.getAbsolutePath())) {
                return i;
            }
        }
        return -1;
    }

    private void launchSelectedGame() {
        if (editMode || selectedGamePath == null) {
            return;
        }
        for (GameEntry game : currentGames) {
            if (selectedGamePath.equals(game.jam.getAbsolutePath())) {
                launchJam(game.jam);
                return;
            }
        }
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        if (event != null) {
            int action = event.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) {
                layoutEditor.lastTouchRawX = event.getRawX();
                layoutEditor.lastTouchRawY = event.getRawY();
            }
            // Once a tile has been picked up, the rest of the gesture belongs
            // to the drag overlay rather than to the tile underneath.
            if (layoutEditor.dragOverlay != null) {
                return layoutEditor.handleTouchDragEvent(event);
            }
            // Any touch takes focus away from the remote-only top bar highlight.
            if (action == android.view.MotionEvent.ACTION_DOWN && topBarFocusIndex >= 0) {
                setTopBarFocus(-1, false);
            }
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event == null) {
            return super.dispatchKeyEvent(event);
        }
        int keyCode = event.getKeyCode();
        int action = event.getAction();
        // Rename uses a full-screen in-app keyboard overlay. It consumes the
        // whole input until the user submits or cancels.
        if (renameOverlay != null) {
            if (renameKeyboard != null && renameKeyboard.handleKeyEvent(event)) {
                return true;
            }
            if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_BACK) {
                closeRenameOverlay();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                return super.dispatchKeyEvent(event);
            }
            return true;
        }
        // While the in-app search keyboard is visible, D-pad navigation and
        // typing belong to it.
        if (isSearchKeyboardVisible()) {
            if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_BACK) {
                toggleSearch();
                return true;
            }
            if (searchKeyboard.handleKeyEvent(event)) {
                return true;
            }
        }
        // Back closes the search bar instead of leaving the app.
        if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_BACK
                && searchBox != null && searchBox.getVisibility() == View.VISIBLE) {
            toggleSearch();
            return true;
        }
        // Back from the top bar returns focus to the game grid.
        if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_BACK
                && topBarFocusIndex >= 0) {
            setTopBarFocus(-1, true);
            return true;
        }
        // Back also leaves layout editing, with the save/discard prompt.
        if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_BACK && editMode) {
            layoutEditor.requestExitEditMode();
            return true;
        }
        // Shoulder buttons: L1/R1 change tab, L2/R2 jump between sections.
        if (keyCode == KeyEvent.KEYCODE_BUTTON_L1 || keyCode == KeyEvent.KEYCODE_BUTTON_R1
                || keyCode == KeyEvent.KEYCODE_BUTTON_L2 || keyCode == KeyEvent.KEYCODE_BUTTON_R2) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                    && (menuPopup == null || !menuPopup.isShowing())) {
                switch (keyCode) {
                    case KeyEvent.KEYCODE_BUTTON_L1:
                        cycleTab(-1);
                        break;
                    case KeyEvent.KEYCODE_BUTTON_R1:
                        cycleTab(1);
                        break;
                    case KeyEvent.KEYCODE_BUTTON_L2:
                        jumpSection(-1);
                        break;
                    default:
                        jumpSection(1);
                        break;
                }
            }
            return true;
        }
        if (!isGameNavigationKey(keyCode)) {
            return super.dispatchKeyEvent(event);
        }
        // Let the search field keep typing/cursor movement while it is open.
        if (searchBox != null && searchBox.getVisibility() == View.VISIBLE && searchBox.hasFocus()) {
            return super.dispatchKeyEvent(event);
        }
        if (menuPopup != null && menuPopup.isShowing()) {
            return super.dispatchKeyEvent(event);
        }
        if (topBarFocusIndex >= 0) {
            return handleTopBarKeyEvent(event, keyCode, action);
        }
        if (action == KeyEvent.ACTION_DOWN) {
            boolean repeating = event.getRepeatCount() > 0;
            long eventTime = event.getEventTime();
            if (!repeating) {
                if (keyCode == lastNavDownKey && eventTime - lastNavDownTime < NAV_DUPLICATE_DOWN_MS) {
                    return true;
                }
                lastNavDownKey = keyCode;
                lastNavDownTime = eventTime;
            }
            if (isGameMovementKey(keyCode)) {
                if (editMode && layoutEditor.controllerDragging) {
                    // The held game travels with the D-pad instead of moving
                    // the highlight onto a different tile.
                    layoutEditor.moveControllerDrag(keyCode);
                } else {
                    switch (keyCode) {
                        case KeyEvent.KEYCODE_DPAD_UP:
                            // Up from the first row moves focus to the top bar
                            // (Search / view toggle / edit / menu) instead of stopping.
                            if (currentGames.isEmpty() || isSelectionInFirstRow()) {
                                setTopBarFocus(0, true);
                            } else {
                                moveSelection(0, -1);
                            }
                            break;
                        case KeyEvent.KEYCODE_DPAD_DOWN:
                            moveSelection(0, 1);
                            break;
                        case KeyEvent.KEYCODE_DPAD_LEFT:
                            moveSelection(-1, 0);
                            break;
                        case KeyEvent.KEYCODE_DPAD_RIGHT:
                            moveSelection(1, 0);
                            break;
                        default:
                            break;
                    }
                }
            } else if (!repeating) {
                if (editMode) {
                    // Press and hold Select to pick the highlighted game up.
                    layoutEditor.beginControllerDrag();
                } else {
                    // Confirm/Select (D-pad center, OK, Enter): launch on release
                    // so a long press can open the game options menu instead.
                    navSelectLongPressed = false;
                    navSelectPressed = true;
                    armNavSelectLongPress();
                }
            } else if (editMode && layoutEditor.controllerDragging) {
                // Repeats belong to the held tile; ignore them.
            } else if (navSelectPressed && !navSelectLongPressed) {
                // Fallback: a repeat means the key is being held even if the
                // Handler above has not fired yet.
                navSelectLongPressed = true;
                cancelNavSelectLongPress();
                showSelectedGameOptions();
            }
            return true;
        }
        if (action == KeyEvent.ACTION_UP) {
            if (isGameMovementKey(keyCode)) {
                return true;
            }
            boolean wasPressed = navSelectPressed;
            boolean longPressed = navSelectLongPressed;
            navSelectPressed = false;
            navSelectLongPressed = false;
            cancelNavSelectLongPress();
            if (editMode) {
                // Releasing Select settles the held game in its new slot.
                layoutEditor.endControllerDrag();
                return true;
            }
            if (wasPressed && !longPressed) {
                launchSelectedGame();
            }
            return true;
        }
        // Consume both DOWN and UP so neither the ScrollView nor a focused
        // view can act on the same key press.
        return true;
    }

    private void armNavSelectLongPress() {
        if (navKeyHandler == null) {
            navKeyHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        }
        if (navSelectLongPressRunnable == null) {
            navSelectLongPressRunnable = () -> {
                if (!navSelectPressed) {
                    return;
                }
                navSelectLongPressed = true;
                showSelectedGameOptions();
            };
        }
        navKeyHandler.removeCallbacks(navSelectLongPressRunnable);
        navKeyHandler.postDelayed(navSelectLongPressRunnable, NAV_LONG_PRESS_MS);
    }

    private void cancelNavSelectLongPress() {
        if (navKeyHandler != null && navSelectLongPressRunnable != null) {
            navKeyHandler.removeCallbacks(navSelectLongPressRunnable);
        }
    }

    /** Opens the options for the D-pad-highlighted game (remote long press). */
    private void showSelectedGameOptions() {
        if (editMode || selectedGamePath == null) {
            return;
        }
        for (GameEntry game : currentGames) {
            if (selectedGamePath.equals(game.jam.getAbsolutePath())) {
                showGameOptions(game);
                return;
            }
        }
    }

    // ---- D-pad focus for the fixed top bar ----

    private boolean handleTopBarKeyEvent(KeyEvent event, int keyCode, int action) {
        if (action == KeyEvent.ACTION_DOWN) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    moveTopBarFocus(-1);
                    break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    moveTopBarFocus(1);
                    break;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    setTopBarFocus(-1, true);
                    break;
                case KeyEvent.KEYCODE_DPAD_UP:
                    break;
                default:
                    if (isGameSelectKey(keyCode) && event.getRepeatCount() == 0) {
                        navSelectPressed = true;
                    }
                    break;
            }
            return true;
        }
        if (action == KeyEvent.ACTION_UP) {
            if (isGameSelectKey(keyCode)) {
                boolean wasPressed = navSelectPressed;
                navSelectPressed = false;
                if (wasPressed) {
                    activateTopBarFocus();
                }
            }
            return true;
        }
        return true;
    }

    private void moveTopBarFocus(int delta) {
        int next = Math.max(0, Math.min(3, topBarFocusIndex + delta));
        if (next == topBarFocusIndex) {
            return;
        }
        setTopBarFocus(next, true);
    }

    private void setTopBarFocus(int index, boolean playSound) {
        if (index < 0) {
            if (topBarFocusIndex < 0) {
                return;
            }
            topBarFocusIndex = -1;
        } else {
            int clamped = Math.min(3, index);
            if (clamped == topBarFocusIndex) {
                return;
            }
            topBarFocusIndex = clamped;
        }
        updateTopBarFocus();
        updateGameHighlight();
        if (topBarFocusIndex < 0) {
            ensureSelectedGameVisible();
        }
        if (playSound) {
            playNavSound();
        }
    }

    void updateTopBarFocus() {
        setTopBarButtonFocused(searchButton, topBarFocusIndex == 0);
        setTopBarButtonFocused(viewToggleButton, topBarFocusIndex == 1);
        setTopBarButtonFocused(editButton, topBarFocusIndex == 2);
        setTopBarButtonFocused(menuButton, topBarFocusIndex == 3);
    }

    private void setTopBarButtonFocused(TextView button, boolean focused) {
        if (button == null) {
            return;
        }
        if (focused) {
            GradientDrawable highlight = new GradientDrawable();
            highlight.setColor(0x33FFD600);
            highlight.setStroke(dp(3), AppStyle.SELECT);
            highlight.setCornerRadius(dp(8));
            button.setForeground(highlight);
        } else {
            button.setForeground(null);
        }
    }

    private void activateTopBarFocus() {
        int index = topBarFocusIndex;
        if (index < 0) {
            return;
        }
        if (index == 0) {
            // toggleSearch() explains why search is unavailable while editing;
            // keep the top-bar focus in that case so Edit stays reachable.
            if (!editMode) {
                setTopBarFocus(-1, false);
            }
            toggleSearch();
        } else if (index == 1) {
            if (viewToggleButton != null) {
                viewToggleButton.performClick();
            }
        } else if (index == 2) {
            setTopBarFocus(-1, false);
            layoutEditor.onEditButtonClicked();
        } else if (menuButton != null) {
            setTopBarFocus(-1, false);
            showOptionsMenu(menuButton);
        }
    }

    private boolean isSelectionInFirstRow() {
        if (currentGames.isEmpty()) {
            return true;
        }
        int index = indexOfGame(selectedGamePath);
        if (index < 0) {
            index = 0;
        }
        return isGridView() ? index < columns : index == 0;
    }

    private static boolean isGameSelectKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                || keyCode == KeyEvent.KEYCODE_BUTTON_A;
    }

    private static boolean isGameMovementKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
    }

    private static boolean isGameNavigationKey(int keyCode) {
        return isGameMovementKey(keyCode) || isGameSelectKey(keyCode);
    }

    private void initNavSound() {
        if (navSoundPool != null) {
            return;
        }
        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            navSoundPool = new SoundPool.Builder()
                    .setMaxStreams(2)
                    .setAudioAttributes(attributes)
                    .build();
            navSoundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
                navSoundId = sampleId;
                navSoundReady = status == 0;
            });
            AssetFileDescriptor descriptor = getAssets().openFd("nav.mp3");
            try {
                navSoundPool.load(descriptor, 1);
            } finally {
                descriptor.close();
            }
        } catch (Exception exception) {
            opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "navigation sound unavailable", exception);
            releaseNavSound();
        }
    }

    void playNavSound() {
        if (!navSoundReady || navSoundPool == null || navSoundId == 0) {
            return;
        }
        try {
            navSoundPool.play(navSoundId, 0.5f, 0.5f, 1, 0, 1f);
        } catch (RuntimeException ignored) {
        }
    }

    private void releaseNavSound() {
        navSoundReady = false;
        navSoundId = 0;
        if (navSoundPool != null) {
            try {
                navSoundPool.release();
            } catch (RuntimeException ignored) {
            }
            navSoundPool = null;
        }
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** dp value multiplied by the top bar's proportional scale factor. */
    private int scaledDp(float value, float scale) {
        return Math.round(value * scale * getResources().getDisplayMetrics().density);
    }

    float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private void onLoadJamClicked() {
        showJamPicker();
    }

    private void showJamPicker() {
        File gamesDir = JamAssets.gamesDir(this);
        File[] jams = gamesDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".jam"));
        if (jams == null) {
            jams = new File[0];
        }
        Arrays.sort(jams, Comparator.comparing(File::getName));
        List<File> jamList = Arrays.asList(jams);

        String[] labels = new String[jamList.size() + 1];
        for (int i = 0; i < jamList.size(); i++) {
            labels[i] = describeJam(jamList.get(i));
        }
        labels[jamList.size()] = "Import from folder...";

        new AlertDialog.Builder(this)
                .setTitle("Load JAM")
                .setItems(labels, (dialog, which) -> {
                    if (which < jamList.size()) {
                        launchJam(jamList.get(which));
                    } else {
                        pickImportFolder();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String describeJam(File jam) {
        String name = jam.getName();
        try {
            Properties properties = JamMetadataResolver.loadJamProperties(java.nio.file.Paths.get(jam.getAbsolutePath()));
            String appName = properties.getProperty("AppName");
            if (appName != null && !appName.isBlank()) {
                return appName + " (" + name + ")";
            }
        } catch (IOException ignored) {
        }
        return name;
    }

    private void launchJam(File jam) {
        if (jam == null) {
            return;
        }
        String path = jam.getAbsolutePath();
        selectedGamePath = path;
        getSharedPreferences(HOME_PREFS, MODE_PRIVATE).edit()
                .putString(KEY_LAST_GAME, path).apply();
        Intent intent = new Intent(this, EntryActivity.class);
        intent.putExtra("jamPath", path);
        startActivity(intent);
    }

    private void onDeleteClicked() {
        File gamesDir = JamAssets.gamesDir(this);
        File[] found = gamesDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".jam"));
        final File[] jams = found == null ? new File[0] : found;
        Arrays.sort(jams, Comparator.comparing(File::getName));
        if (jams.length == 0) {
            Toast.makeText(this, "????????", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[jams.length];
        for (int i = 0; i < jams.length; i++) {
            labels[i] = describeJam(jams[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle("????")
                .setItems(labels, (dialog, which) -> confirmDelete(jams[which]))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(File jam) {
        new AlertDialog.Builder(this)
                .setTitle("Delete")
                .setMessage("Delete " + describeJam(jam) + "?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    int deleted = deleteGameFiles(jam);
                    Toast.makeText(this, "Deleted " + deleted + " files", Toast.LENGTH_SHORT).show();
                    refreshGames();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Removes the jam plus every sibling/cache file that shares its basename. */
    private int deleteGameFiles(File jam) {
        String base = stripExtension(jam.getName()).toLowerCase();
        int deleted = 0;
        File[] siblings = jam.getParentFile().listFiles();
        if (siblings != null) {
            for (File sibling : siblings) {
                String name = sibling.getName().toLowerCase();
                if (name.equals(base + ".jam") || name.equals(base + ".jar")
                        || name.equals(base + ".sp") || name.equals(base + ".dex")
                        || name.equals(base + ".sp.undo") || name.equals(base + ".sp.orig")
                        || name.equals(base + SaveBaseline.SUFFIX)
                        || name.equals(base + ".jar.dex.ok") || name.equals(base + ".jar.sjisfix.jar")) {
                    if (sibling.delete()) {
                        deleted++;
                    }
                }
            }
        }
        File dexCache = new File(getCodeCacheDir(), "jam-dex");
        deleted += deleteMatchingRecursive(dexCache, base);
        return deleted;
    }

    private static int deleteMatchingRecursive(File file, String baseLower) {
        if (!file.exists()) {
            return 0;
        }
        if (file.isDirectory()) {
            int deleted = 0;
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (child.getName().toLowerCase().startsWith(baseLower)) {
                        deleted += deleteRecursively(child);
                    } else {
                        deleted += deleteMatchingRecursive(child, baseLower);
                    }
                }
            }
            return deleted;
        }
        return file.getName().toLowerCase().startsWith(baseLower) && file.delete() ? 1 : 0;
    }

    private static int deleteRecursively(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        return file.delete() ? 1 : 0;
    }

    private void pickImportFolder() {
        // Built-in folder picker first: DocumentsUI's "Use this folder" button
        // cannot be reached with a D-pad. The system picker is only a fallback
        // for devices where direct shared-storage access cannot be granted.
        runWithStorageAccess(false,
                () -> CustomFilePicker.pickFolder(this, getString(R.string.import_pick_title),
                        getString(R.string.picker_import_folder),
                        getString(R.string.picker_import_hint),
                        dir -> importer.startBatchImportFromFiles(dir)),
                this::launchSafImportPicker);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_SD_DATA) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingSdDataGame != null) {
                final Uri treeUri = data.getData();
                final File jam = pendingSdDataGame;
                try {
                    getContentResolver().takePersistableUriPermission(treeUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Throwable ignored) {
                }
                new Thread(() -> {
                    try {
                        String appName = GameDataTransfer.readJamAppName(jam);
                        if (appName == null) {
                            appName = stripExtension(jam.getName());
                        }
                        File target = new File(getFilesDir(),
                                ".opendoja/storage/ext0/SD_BIND/" + GameDataTransfer.sanitizeSdName(appName));
                        if (!target.exists() && !target.mkdirs()) {
                            throw new java.io.IOException("cannot create " + target);
                        }
                        String rootId = DocumentsContract.getTreeDocumentId(treeUri);
                        String sdChild = dataTransfer.findSdcardDataChild(treeUri, rootId);
                        String sourceId = sdChild != null ? sdChild : rootId;
                        int count = dataTransfer.copyTreeToDir(treeUri, sourceId, target, 0);
                        final int copied = count;
                        diagnostics.writeExternalReport("pocketdoja-sd-import.txt",
                                "source=SAF\ntreeDocId=" + rootId
                                        + "\nsdcardChild=" + sdChild
                                        + "\ntarget=" + target.getAbsolutePath()
                                        + "\ncopied=" + count + "\n");
                        runOnUiThread(() -> {
                            Toast.makeText(this,
                                    "Imported " + copied + " SD file(s) into " + target.getAbsolutePath(),
                                    Toast.LENGTH_LONG).show();
                            if (copied == 0) {
                                Toast.makeText(this,
                                        "No files found there. Pick the folder that contains the .BIN files.",
                                        Toast.LENGTH_LONG).show();
                                dataTransfer.pickSdFolderCustom(jam);
                            }
                        });
                    } catch (Throwable throwable) {
                        diagnostics.writeExternalReport("pocketdoja-sd-import.txt",
                                "source=SAF\nerror=" + throwable + "\n");
                        runOnUiThread(() -> Toast.makeText(this,
                                "SD data import failed: " + throwable.getMessage(),
                                Toast.LENGTH_LONG).show());
                    }
                }).start();
            }
            pendingSdDataGame = null;
            return;
        }
        if (requestCode == REQUEST_CHANGE_ICON) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingIconGame != null) {
                try {
                    icons.saveCustomIcon(pendingIconGame, data.getData());
                    refreshGames();
                } catch (Exception e) {
                    Toast.makeText(this, "Invalid image: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            pendingIconGame = null;
            return;
        }
        if (requestCode == REQUEST_EXPORT_SAVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingSaveGame != null) {
                final GameEntry game = pendingSaveGame;
                final Uri uri = data.getData();
                new Thread(() -> {
                    try {
                        dataTransfer.exportSaveToUri(game, uri);
                        runOnUiThread(() -> Toast.makeText(this, "Save exported", Toast.LENGTH_SHORT).show());
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start();
            }
            pendingSaveGame = null;
            return;
        }
        if (requestCode == REQUEST_IMPORT_SAVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingSaveGame != null) {
                final GameEntry game = pendingSaveGame;
                final Uri uri = data.getData();
                new Thread(() -> {
                    try {
                        dataTransfer.importSaveFromUri(game, uri);
                        runOnUiThread(() -> Toast.makeText(this, "Save imported successfully", Toast.LENGTH_SHORT).show());
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }).start();
            }
            pendingSaveGame = null;
            return;
        }
        if (requestCode != REQUEST_IMPORT_FOLDER || resultCode != RESULT_OK || data == null) {
            return;
        }
        Uri treeUri = data.getData();
        if (treeUri == null) {
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        android.app.ProgressDialog scanning = new android.app.ProgressDialog(this);
        scanning.setMessage("Scanning for games...");
        scanning.setIndeterminate(true);
        scanning.show();
        new Thread(() -> {
            List<GameImporter.DiscoveredFolder> folders = importer.scanJamFolders(treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri), 0, new int[]{0});
            runOnUiThread(() -> {
                scanning.dismiss();
                if (folders.isEmpty()) {
                    Toast.makeText(this, "No valid games found", Toast.LENGTH_LONG).show();
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle("Import " + folders.size() + " game(s)?")
                        .setMessage("Found " + folders.size() + " game folder(s). Import them now?")
                        .setPositiveButton("Import", (dialog, which) ->
                                importer.startBatchImport(treeUri, folders))
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }).start();
        return;
    }

    static File siblingFile(File jam, String extension) {
        String name = stripExtension(jam.getName());
        return new File(jam.getParentFile(), name + extension);
    }

    static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    static final class GameEntry {
        final File jam;
        final String displayName;
        final LibraryStats stats;
        final long modified;
        /** Phone group found from the game's own data. */
        final String phoneAuto;
        /** Phone group shown: the one picked by hand, else {@link #phoneAuto}. */
        final String phone;
        /** Name in Latin letters, or null when the name has no Japanese. */
        final String romaji;

        GameEntry(File jam, String displayName, String romaji, LibraryStats stats,
                  String phoneAuto, long modified) {
            this.jam = jam;
            this.displayName = displayName;
            this.romaji = romaji;
            this.stats = stats;
            this.modified = modified;
            this.phoneAuto = phoneAuto;
            this.phone = PhoneSeries.isKnownKey(stats.phone) ? stats.phone : phoneAuto;
        }
    }

    static final class CachedGame {
        final long jamModified;
        final long statsModified;
        final long nameModified;
        final GameEntry entry;

        CachedGame(long jamModified, long statsModified, long nameModified, GameEntry entry) {
            this.jamModified = jamModified;
            this.statsModified = statsModified;
            this.nameModified = nameModified;
            this.entry = entry;
        }
    }

    static final class JamMeta {
        final long modified;
        final Properties properties;

        JamMeta(long modified, Properties properties) {
            this.modified = modified;
            this.properties = properties;
        }
    }

    /** A list row or grid row of the library and the games in it. */
    static final class BindUnit {
        final View container;
        final List<LinearLayout> shells = new ArrayList<>();
        final List<GameEntry> games = new ArrayList<>();
        final List<Integer> indices = new ArrayList<>();
        final boolean grid;
        boolean bound;

        BindUnit(View container, boolean grid) {
            this.container = container;
            this.grid = grid;
        }
    }

    // ------------------------------------------------------------------
    // Direct-filesystem picker plus a storage-access gate shared by every
    // entry point: Import .JAM, Export Save, Import Save, Change Icon,
    // Import SD File, and the custom BGM picker in ThemeActivity.
    // ------------------------------------------------------------------

    private boolean hasDirectStorageAccess(boolean needWrite) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return android.os.Environment.isExternalStorageManager();
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            if (needWrite && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    /**
     * Runs a direct-filesystem picker when shared storage is available.
     * Otherwise asks for permission, or offers the system picker (SAF) as a
     * fallback for devices that still have DocumentsUI.
     */
    void runWithStorageAccess(boolean needWrite, Runnable directAction, Runnable safAction) {
        if (hasDirectStorageAccess(needWrite)) {
            clearPendingStorageAction();
            directAction.run();
            return;
        }
        pendingStorageAction = directAction;
        pendingSafAction = safAction;
        pendingStorageWrite = needWrite;
        waitingForStorageSettings = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            showStorageAccessChoice();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (needWrite) {
                requestPermissions(new String[]{
                        android.Manifest.permission.READ_EXTERNAL_STORAGE,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        REQUEST_STORAGE_PERMISSION);
            } else {
                requestPermissions(new String[]{
                        android.Manifest.permission.READ_EXTERNAL_STORAGE},
                        REQUEST_STORAGE_PERMISSION);
            }
        }
    }

    /**
     * Android 11+ hides the shared filesystem behind "All files access". Some
     * devices never expose that switch (or an OEM ROM refuses to grant it), so
     * offer the system picker as a permission-free fallback instead of
     * dead-ending on the Settings screen. That fallback needs DocumentsUI,
     * which is exactly what this app avoids on devices that lack it; those
     * users should choose "Grant access".
     */
    private void showStorageAccessChoice() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Storage access")
                .setMessage("The built-in file browser needs 'All files access' to browse shared storage. "
                        + "Grant it in Settings, or use the system file picker instead (if available).")
                .setPositiveButton("Grant access", (d, which) -> {
                    if (!openAllFilesAccessSettings()) {
                        Toast.makeText(this, "All files access is not available; opening the system picker",
                                Toast.LENGTH_LONG).show();
                        runPendingSafAction();
                    }
                })
                .setNeutralButton("System picker", (d, which) -> runPendingSafAction())
                .setNegativeButton("Cancel", (d, which) -> clearPendingStorageAction())
                .create();
        dialog.setOnCancelListener(d -> clearPendingStorageAction());
        dialog.show();
    }

    private void showStoragePermissionDenied() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Storage access")
                .setMessage("Storage permission was denied. Allow it in the app settings to use the built-in "
                        + "browser, or use the system file picker instead (if available).")
                .setPositiveButton("App settings", (d, which) -> openAppDetailsSettings())
                .setNeutralButton("System picker", (d, which) -> runPendingSafAction())
                .setNegativeButton("Cancel", (d, which) -> clearPendingStorageAction())
                .create();
        dialog.setOnCancelListener(d -> clearPendingStorageAction());
        dialog.show();
    }

    private boolean openAllFilesAccessSettings() {
        waitingForStorageSettings = true;
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            return true;
        } catch (Exception first) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                return true;
            } catch (Exception ignored) {
                waitingForStorageSettings = false;
                return false;
            }
        }
    }

    private void openAppDetailsSettings() {
        waitingForStorageSettings = true;
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception exception) {
            waitingForStorageSettings = false;
            Toast.makeText(this, "App settings are not available", Toast.LENGTH_LONG).show();
        }
    }

    private void runPendingSafAction() {
        Runnable safAction = pendingSafAction;
        clearPendingStorageAction();
        if (safAction != null) {
            safAction.run();
        }
    }

    private void clearPendingStorageAction() {
        pendingStorageAction = null;
        pendingSafAction = null;
        pendingStorageWrite = false;
        waitingForStorageSettings = false;
    }

    /** System folder picker (SAF): imports through content URIs and needs no storage permission. */
    private void launchSafImportPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_IMPORT_FOLDER);
        } catch (Exception exception) {
            Toast.makeText(this, "No system file picker available", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_STORAGE_PERMISSION || pendingStorageAction == null) {
            return;
        }
        if (hasDirectStorageAccess(pendingStorageWrite)) {
            Runnable action = pendingStorageAction;
            clearPendingStorageAction();
            action.run();
            return;
        }
        // Keep the pending action: the user can grant access in Settings and
        // come back, or use the system picker fallback.
        showStoragePermissionDenied();
    }

    private void pickImageFileCustom(GameEntry game) {
        runWithStorageAccess(false,
                () -> pickImageFileDirect(game),
                () -> launchSafChangeIcon(game));
    }

    private void pickImageFileDirect(GameEntry game) {
        pendingIconGame = game;
        // Built-in picker filtered to image files; works with or without
        // DocumentsUI and is fully D-pad navigable.
        CustomFilePicker.pickFile(this, "Select icon image",
                new String[]{".png", ".jpg", ".jpeg", ".webp", ".ico", ".bmp", ".gif"},
                file -> {
                    GameEntry target = pendingIconGame;
                    pendingIconGame = null;
                    if (target == null) {
                        return;
                    }
                    try {
                        icons.saveCustomIconFromFile(target, file);
                        refreshGames();
                        Toast.makeText(this, "Icon updated", Toast.LENGTH_SHORT).show();
                    } catch (Exception exception) {
                        Toast.makeText(this, "Invalid image: " + exception.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void launchSafChangeIcon(GameEntry game) {
        pendingIconGame = game;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQUEST_CHANGE_ICON);
        } catch (Exception exception) {
            pendingIconGame = null;
            Toast.makeText(this, "No system file picker available", Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Finds every game under {@code root}, at any depth, asks once and imports
     * them. A live count shows while it searches, so big collections are not
     * cut off silently.
     */
}
