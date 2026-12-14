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
 * The game library behind the home screen: reading the games folder (with a
 * per-game cache so returning to the list is fast), the names to show, the
 * saved custom order, the tabs, the sort modes and the search.
 */
final class GameLibrary {
    private final HomeActivity home;

    GameLibrary(HomeActivity home) {
        this.home = home;
    }

    long librarySignature(List<HomeActivity.GameEntry> games) {
        long h = 1125899906842597L;
        String layout = effectiveTab() + "|" + sortMode() + "|" + nameStyle() + "|" + home.searchQuery + "|" + home.editMode
                + "|" + home.isGridView() + "|" + home.columns + "|" + home.iconSizePx + "|"
                + home.getSharedPreferences(ThemeActivity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                        .getString(ThemeActivity.KEY_THEME, "flow")
                + "|" + home.getResources().getConfiguration().getLocales().toLanguageTags();
        h = 31 * h + layout.hashCode();
        for (HomeActivity.GameEntry g : games) {
            h = 31 * h + g.jam.getAbsolutePath().hashCode();
            h = 31 * h + (g.displayName == null ? 0 : g.displayName.hashCode());
            h = 31 * h + (g.romaji == null ? 0 : g.romaji.hashCode());
            h = 31 * h + (g.stats.favorite ? 1 : 0);
            h = 31 * h + Long.hashCode(g.stats.lastPlayed);
            h = 31 * h + Long.hashCode(g.stats.playMillis);
            h = 31 * h + g.phone.hashCode();
            h = 31 * h + Long.hashCode(g.modified);
        }
        return h;
    }

    List<HomeActivity.GameEntry> scanGames() {
        File gamesDir = JamAssets.gamesDir(home);
        File[] jams = gamesDir.listFiles((dir, name) ->
                name.toLowerCase(Locale.ROOT).endsWith(".jam"));
        if (jams == null) {
            jams = new File[0];
        }
        List<HomeActivity.GameEntry> games = new ArrayList<>(jams.length);
        java.util.Set<String> present = new java.util.HashSet<>();
        for (File jam : jams) {
            String path = jam.getAbsolutePath();
            present.add(path);
            long jamModified = jam.lastModified();
            long statsModified = LibraryStats.fileFor(jam).lastModified();
            File nameFile = new File(jam.getParentFile(), HomeActivity.stripExtension(jam.getName()) + ".name.txt");
            long nameModified = nameFile.lastModified();
            HomeActivity.CachedGame cached = HomeActivity.gameCache.get(path);
            if (cached != null && cached.jamModified == jamModified
                    && cached.statsModified == statsModified && cached.nameModified == nameModified) {
                games.add(cached.entry);
                continue;
            }

            String name = HomeActivity.stripExtension(jam.getName());
            boolean customName = false;
            Properties jamProps = null;
            HomeActivity.JamMeta meta = HomeActivity.jamMetaCache.get(jam.getAbsolutePath());
            if (meta != null && meta.modified == jamModified) {
                jamProps = meta.properties;
            } else {
                try {
                    jamProps = JamMetadataResolver.loadJamProperties(java.nio.file.Paths.get(jam.getAbsolutePath()));
                    HomeActivity.jamMetaCache.put(jam.getAbsolutePath(), new HomeActivity.JamMeta(jamModified, jamProps));
                } catch (IOException | RuntimeException exception) {
                    opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "cannot read jam metadata: " + jam.getName(), exception);
                }
            }
            if (jamProps != null) {
                String appName = jamProps.getProperty("AppName");
                if (appName != null && !appName.isBlank()) {
                    name = appName.trim();
                }
            }
            if (nameModified != 0L) {
                try {
                    String custom = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(nameFile.getAbsolutePath()))).trim();
                    if (!custom.isEmpty()) {
                        name = custom;
                        customName = true;
                    }
                } catch (IOException ignored) {
                }
            }
            LibraryStats stats = LibraryStats.read(jam);
            HomeActivity.GameEntry entry = new HomeActivity.GameEntry(jam, name,
                    latinName(jam, name, customName), stats,
                    PhoneSeries.detect(jamProps, stats.source), jamModified);
            HomeActivity.gameCache.put(path, new HomeActivity.CachedGame(jamModified, statsModified, nameModified, entry));
            games.add(entry);
        }
        HomeActivity.gameCache.keySet().retainAll(present);
        games.sort(Comparator.comparingLong((HomeActivity.GameEntry e) -> e.modified).reversed());
        applySavedGameOrder(games);
        lastLibrary = new ArrayList<>(games);
        return arrangeLibrary(games);
    }

    /** Full library of the last scan, in saved order; tab switches reuse it. */
    static volatile List<HomeActivity.GameEntry> lastLibrary;

    static final String NAME_ORIGINAL = "original";
    static final String NAME_ROMAJI = "romaji";
    static final String NAME_BOTH = "both";

    String nameStyle() {
        return home.getSharedPreferences(DisplayActivity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .getString(DisplayActivity.KEY_NAME_STYLE, NAME_ORIGINAL);
    }

    /**
     * Title in Latin letters: a name the user typed is only romanized;
     * otherwise Keitai Archive's title for the game when it is in that
     * collection, else the romanized name. Null when it adds nothing.
     */
    String latinName(File jam, String name, boolean customName) {
        String latin = customName ? null
                : KeitaiTitles.lookup(home.getApplicationContext(), jam, HomeActivity.siblingFile(jam, ".jar"));
        if (latin == null && Romaji.hasJapanese(Romaji.normalize(name))) {
            latin = Romaji.kanaOnly(name);
        }
        return latin == null || latin.equalsIgnoreCase(name) ? null : latin;
    }

    /** The name shown as the game's title: romanized when chosen and available. */
    String shownName(HomeActivity.GameEntry game) {
        if (game.romaji != null && NAME_ROMAJI.equals(nameStyle())) {
            return game.romaji;
        }
        return game.displayName == null ? "" : game.displayName;
    }

    /** Recent row, tab filter, order and search over an already read library. */
    List<HomeActivity.GameEntry> arrangeLibrary(List<HomeActivity.GameEntry> games) {
        home.libraryCount = games.size();
        List<HomeActivity.GameEntry> recent = new ArrayList<>();
        for (HomeActivity.GameEntry g : games) {
            if (g.stats.lastPlayed > 0L) {
                recent.add(g);
            }
        }
        recent.sort((a, b) -> Long.compare(b.stats.lastPlayed, a.stats.lastPlayed));
        home.recentGames = new ArrayList<>(recent.subList(0, Math.min(HomeActivity.RECENT_ROW_SIZE, recent.size())));
        // Edit mode rearranges the custom order, so it always shows that order.
        if (!home.editMode) {
            games = applyTab(games, recent);
        }
        if (!home.searchQuery.isEmpty()) {
            String q = home.searchQuery.toLowerCase(Locale.ROOT);
            String folded = Romaji.fold(home.searchQuery);
            List<HomeActivity.GameEntry> filtered = new ArrayList<>();
            for (HomeActivity.GameEntry g : games) {
                if ((g.displayName != null && g.displayName.toLowerCase(Locale.ROOT).contains(q))
                        || (!folded.isEmpty() && (Romaji.fold(g.displayName).contains(folded)
                        || (g.romaji != null && Romaji.fold(g.romaji).contains(folded))))) {
                    filtered.add(g);
                }
            }
            games = filtered;
        }
        return games;
    }

    /**
     * Applies the order saved by edit mode. Matches by file name rather than
     * absolute path so a library moved between storage locations keeps its
     * layout. Games that are new (or were imported since the last save) keep
     * their last-modified order and are appended after the saved entries.
     */
    void applySavedGameOrder(List<HomeActivity.GameEntry> games) {
        String saved = home.getSharedPreferences(HomeActivity.HOME_PREFS, android.content.Context.MODE_PRIVATE)
                .getString(HomeActivity.KEY_GAME_ORDER, "");
        if (saved == null || saved.isEmpty() || games.isEmpty()) {
            return;
        }
        Map<String, HomeActivity.GameEntry> remaining = new LinkedHashMap<>();
        for (HomeActivity.GameEntry game : games) {
            remaining.put(game.jam.getName(), game);
        }
        List<HomeActivity.GameEntry> ordered = new ArrayList<>(games.size());
        for (String name : saved.split("\n")) {
            if (name.isEmpty()) {
                continue;
            }
            HomeActivity.GameEntry game = remaining.remove(name);
            if (game != null) {
                ordered.add(game);
            }
        }
        ordered.addAll(remaining.values());
        games.clear();
        games.addAll(ordered);
    }

    static final String KEY_SORT_MODE = "sortMode";
    static final String SORT_CUSTOM = "custom";
    static final String SORT_NAME = "name";
    static final String SORT_RECENT = "recent";
    static final String SORT_PLAY_TIME = "playTime";
    static final String SORT_PHONE = "phone";
    static final String[] SORT_MODES = {SORT_CUSTOM, SORT_NAME, SORT_RECENT, SORT_PLAY_TIME};

    /** Library split into phone groups with a header each (not while editing). */
    boolean groupedByPhone() {
        return !home.editMode && HomeActivity.TAB_PHONE.equals(effectiveTab());
    }

    String sortMode() {
        String mode = home.getSharedPreferences(HomeActivity.HOME_PREFS, android.content.Context.MODE_PRIVATE).getString(KEY_SORT_MODE, SORT_CUSTOM);
        // "By phone" moved from the sort list to its own tab.
        return SORT_PHONE.equals(mode) ? SORT_CUSTOM : mode;
    }

    String currentTab() {
        String tab = home.getSharedPreferences(HomeActivity.HOME_PREFS, android.content.Context.MODE_PRIVATE).getString(HomeActivity.KEY_TAB, HomeActivity.TAB_ALL);
        for (String t : HomeActivity.TABS) {
            if (t.equals(tab)) {
                return t;
            }
        }
        return HomeActivity.TAB_ALL;
    }

    /** The tab the list follows: a search always looks through all games. */
    String effectiveTab() {
        return home.searchQuery.isEmpty() ? currentTab() : HomeActivity.TAB_ALL;
    }

    /** Keeps and orders the games of the current tab. */
    List<HomeActivity.GameEntry> applyTab(List<HomeActivity.GameEntry> games, List<HomeActivity.GameEntry> recentSorted) {
        String tab = effectiveTab();
        java.text.Collator collator = java.text.Collator.getInstance();
        Comparator<HomeActivity.GameEntry> byName = (a, b) -> collator.compare(shownName(a), shownName(b));
        if (HomeActivity.TAB_RECENT.equals(tab)) {
            return new ArrayList<>(recentSorted);
        }
        if (HomeActivity.TAB_FAVORITES.equals(tab)) {
            List<HomeActivity.GameEntry> favorites = new ArrayList<>();
            for (HomeActivity.GameEntry g : games) {
                if (g.stats.favorite) {
                    favorites.add(g);
                }
            }
            favorites.sort(byName);
            return favorites;
        }
        if (HomeActivity.TAB_PHONE.equals(tab)) {
            // Oldest handsets first; favourites first inside each group, then by name.
            games.sort((a, b) -> {
                int byGroup = Integer.compare(PhoneSeries.rank(a.phone), PhoneSeries.rank(b.phone));
                if (byGroup != 0) {
                    return byGroup;
                }
                int byFavorite = Boolean.compare(b.stats.favorite, a.stats.favorite);
                if (byFavorite != 0) {
                    return byFavorite;
                }
                return byName.compare(a, b);
            });
            return games;
        }
        applySortMode(games);
        return games;
    }

    /**
     * Orders the library by the chosen sort mode (the custom order already
     * applied stays as the tie-breaker), then moves favourites to the top.
     * Both sorts are stable.
     */
    void applySortMode(List<HomeActivity.GameEntry> games) {
        String mode = sortMode();
        if (SORT_NAME.equals(mode)) {
            java.text.Collator collator = java.text.Collator.getInstance();
            games.sort((a, b) -> collator.compare(shownName(a), shownName(b)));
        } else if (SORT_RECENT.equals(mode)) {
            games.sort((a, b) -> Long.compare(b.stats.lastPlayed, a.stats.lastPlayed));
        } else if (SORT_PLAY_TIME.equals(mode)) {
            games.sort((a, b) -> Long.compare(b.stats.playMillis, a.stats.playMillis));
        }
        games.sort((a, b) -> Boolean.compare(b.stats.favorite, a.stats.favorite));
    }
}
