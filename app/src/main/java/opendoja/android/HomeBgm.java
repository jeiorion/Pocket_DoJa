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
 * Background music of the home screen: an audio file or the default track
 * through MediaPlayer, or an .mld tune through MldBgmPlayer. Its state is
 * static so it survives the activity being recreated.
 */
final class HomeBgm {
    private final HomeActivity home;

    HomeBgm(HomeActivity home) {
        this.home = home;
    }

    static android.media.MediaPlayer bgmPlayer;
    static MldBgmPlayer mldBgm;
    static int bgmPosition = 0;
    static boolean bgmPaused = false;
    static String bgmCurrentPath = "";
    static boolean bgmEnabled = true;
    void playBgm() {
        if (HomeActivity.gameRunning || HomeActivity.bgmSuppressed) {
            opendoja.host.OpenDoJaLog.info(HomeActivity.class, "playBgm: gameRunning, skip");
            return;
        }
        SharedPreferences prefs = home.getSharedPreferences(ThemeActivity.PREFS_NAME, android.content.Context.MODE_PRIVATE);
        if (!prefs.getBoolean(ThemeActivity.KEY_BGM_ENABLED, true)) {
            bgmEnabled = false;
            stopBgmStatic();
            return;
        }
        bgmEnabled = true;
        String path = prefs.getString(ThemeActivity.KEY_BGM_PATH, "");
        if (MldBgmPlayer.isMldPath(path)) {
            playMldBgm(path);
            return;
        }
        if (mldBgm != null) {
            mldBgm.release();
            mldBgm = null;
        }
        if (bgmPlayer != null && !path.equals(bgmCurrentPath)) {
            releaseBgm();
        }
        if (bgmPlayer != null) {
            try {
                if (bgmPaused) {
                    bgmPlayer.seekTo(bgmPosition);
                    bgmPaused = false;
                }
                if (!bgmPlayer.isPlaying()) {
                    bgmPlayer.start();
                }
                opendoja.host.OpenDoJaLog.info(HomeActivity.class, "playBgm: resumed from " + bgmPosition);
            } catch (Exception e) {
                releaseBgm();
                createBgmPlayer(path);
                bgmCurrentPath = path;
            }
            return;
        }
        createBgmPlayer(path);
        bgmCurrentPath = path;
        opendoja.host.OpenDoJaLog.info(HomeActivity.class, "playBgm: created new player");
    }

    void playMldBgm(String path) {
        if (bgmPlayer != null) {
            releaseBgm();
        }
        if (mldBgm != null && !path.equals(bgmCurrentPath)) {
            mldBgm.release();
            mldBgm = null;
        }
        if (mldBgm != null) {
            bgmPaused = false;
            mldBgm.resume();
            opendoja.host.OpenDoJaLog.info(HomeActivity.class, "playBgm: resumed MLD at " + bgmPosition);
            return;
        }
        try {
            java.io.File f = new java.io.File(path);
            if (!f.exists() || !f.canRead()) {
                createBgmPlayer("");
                bgmCurrentPath = "";
                return;
            }
            mldBgm = new MldBgmPlayer(f);
            mldBgm.start(bgmPosition);
            bgmPaused = false;
            bgmCurrentPath = path;
            opendoja.host.OpenDoJaLog.info(HomeActivity.class, "playBgm: created MLD player");
        } catch (Exception e) {
            opendoja.host.OpenDoJaLog.error(HomeActivity.class, "playBgm: MLD init failed", e);
            try { if (mldBgm != null) mldBgm.release(); } catch (Exception ignored) {}
            mldBgm = null;
            createBgmPlayer("");
            bgmCurrentPath = "";
        }
    }

    void createBgmPlayer(String path) {
        try {
            bgmPlayer = new android.media.MediaPlayer();
            boolean useDefault = (path == null || path.isEmpty());
            if (!useDefault) {
                java.io.File f = new java.io.File(path);
                if (!f.exists() || !f.canRead()) useDefault = true;
            }
            if (useDefault) {
                android.content.res.AssetFileDescriptor afd = home.getResources().openRawResourceFd(R.raw.default_bgm);
                bgmPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
            } else {
                bgmPlayer.setDataSource(path);
            }
            bgmPlayer.setLooping(true);
            bgmPlayer.prepare();
            if (bgmPosition > 0) {
                bgmPlayer.seekTo(bgmPosition);
            }
            bgmPlayer.start();
            bgmPaused = false;
        } catch (Exception e) {
            try { if (bgmPlayer != null) bgmPlayer.release(); } catch (Exception ignored) {}
            bgmPlayer = null;
            if (path != null && !path.isEmpty()) {
                createBgmPlayer("");
                bgmCurrentPath = "";
            }
        }
    }

    void releaseBgm() {
        stopBgmStatic();
    }

    public static void stopBgmStatic() {
        if (mldBgm != null) {
            mldBgm.release();
            mldBgm = null;
        }
        if (bgmPlayer != null) {
            try {
                bgmPlayer.stop();
            } catch (Exception ignored) {
            }
            try {
                bgmPlayer.release();
            } catch (Exception ignored) {
            }
            bgmPlayer = null;
        }
        bgmPosition = 0;
        bgmPaused = false;
        bgmCurrentPath = "";
    }

    void stopBgm() {
        if (mldBgm != null) {
            if (mldBgm.isPlaying()) {
                bgmPosition = mldBgm.getCurrentTimeMillis();
                mldBgm.pause();
                bgmPaused = true;
                opendoja.host.OpenDoJaLog.info(HomeActivity.class, "stopBgm: paused MLD at " + bgmPosition);
            }
            return;
        }
        if (bgmPlayer != null) {
            try {
                if (bgmPlayer.isPlaying()) {
                    bgmPosition = bgmPlayer.getCurrentPosition();
                    bgmPlayer.pause();
                    bgmPaused = true;
                    opendoja.host.OpenDoJaLog.info(HomeActivity.class, "stopBgm: paused at " + bgmPosition);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public static void pauseBgmStatic() {
        if (mldBgm != null) {
            if (mldBgm.isPlaying()) {
                bgmPosition = mldBgm.getCurrentTimeMillis();
                mldBgm.pause();
                bgmPaused = true;
            }
            return;
        }
        if (bgmPlayer != null) {
            try {
                if (bgmPlayer.isPlaying()) {
                    bgmPosition = bgmPlayer.getCurrentPosition();
                    bgmPlayer.pause();
                    bgmPaused = true;
                }
            } catch (Exception ignored) {
            }
        }
    }

    public static void resumeBgmStatic() {
        if (HomeActivity.gameRunning) return;
        if (!bgmEnabled) {
            stopBgmStatic();
            return;
        }
        if (mldBgm != null) {
            mldBgm.resume();
            bgmPaused = false;
            return;
        }
        if (bgmPlayer != null) {
            try {
                if (bgmPaused) {
                    bgmPlayer.seekTo(bgmPosition);
                    bgmPaused = false;
                }
                if (!bgmPlayer.isPlaying()) {
                    bgmPlayer.start();
                }
            } catch (Exception ignored) {
            }
        }
    }
    public static void playBgmStatic() {
        if (HomeActivity.instance != null) {
            HomeActivity.instance.bgm.playBgm();
        }
    }
}
