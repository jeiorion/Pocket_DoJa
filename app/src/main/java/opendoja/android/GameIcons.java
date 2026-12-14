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
 * Game icons for the library: the custom .icon.png, the AppIcon inside the
 * .jar (kept in memory and on disk so big libraries open fast), or the
 * default artwork; plus saving a custom icon chosen by the user.
 */
final class GameIcons {
    private final HomeActivity home;
    /** The default icon, prepared once for the current icon size. */
    private Bitmap defaultGameIcon;

    GameIcons(HomeActivity home) {
        this.home = home;
    }

    Bitmap loadGameIcon(File jam) {
        File customIcon = new File(jam.getParentFile(), HomeActivity.stripExtension(jam.getName()) + ".icon.png");
        if (customIcon.exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(customIcon.getAbsolutePath());
            if (bmp != null) {
                Bitmap prepared = prepareGameIcon(bmp);
                if (prepared != bmp) {
                    bmp.recycle();
                }
                return prepared;
            }
        }
        File jar = HomeActivity.siblingFile(jam, ".jar");
        String key = jam.getAbsolutePath() + ":" + jam.lastModified()
                + ":" + (jar != null && jar.exists() ? jar.lastModified() : 0);
        Bitmap cached = HomeActivity.iconCache.get(key);
        if (cached != null) {
            return cached;
        }
        // Prepared icons are also kept on disk, so a big library does not have
        // to open every .jar again after a restart.
        File diskFile = new File(new File(home.getCacheDir(), "icons"),
                Integer.toHexString((key + ":" + home.iconSizePx).hashCode()) + "_"
                        + Integer.toHexString(key.length()) + ".png");
        if (diskFile.isFile()) {
            Bitmap disk = BitmapFactory.decodeFile(diskFile.getAbsolutePath());
            if (disk != null) {
                HomeActivity.iconCache.put(key, disk);
                return disk;
            }
        }
        Bitmap icon = null;
        if (jar != null && jar.exists()) {
            try {
                Properties properties = JamMetadataResolver.loadJamProperties(java.nio.file.Paths.get(jam.getAbsolutePath()));
                String appIcon = properties.getProperty("AppIcon");
                if (appIcon != null && !appIcon.isBlank()) {
                    String[] candidates = appIcon.split(",");
                    // DoJa lists 48x48 first and 96x96 second: try the bigger one first.
                    for (int i = candidates.length - 1; i >= 0; i--) {
                        icon = decodeJarImage(jar, candidates[i].trim());
                        if (icon != null) {
                            break;
                        }
                    }
                }
            } catch (IOException | RuntimeException exception) {
                opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "cannot read app icon: " + jam.getName(), exception);
            }
        }
        if (icon == null) {
            // No icon in the JAM: use the Pocket DoJa app icon, so resetting a
            // custom icon always returns to the same recognizable default.
            return defaultGameIconBitmap();
        }
        Bitmap prepared = prepareGameIcon(icon);
        if (prepared != icon) {
            icon.recycle();
        }
        HomeActivity.iconCache.put(key, prepared);
        File iconDir = diskFile.getParentFile();
        if (iconDir != null && (iconDir.isDirectory() || iconDir.mkdirs())) {
            File tmp = new File(iconDir, diskFile.getName() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                prepared.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (IOException ignored) {
            }
            if (!tmp.renameTo(diskFile)) {
                tmp.delete();
            }
        }
        return prepared;
    }

    /**
     * Renders an icon into the square tile format used by the launcher, with
     * soft squircle corners instead of sharp square edges.
     */
    Bitmap prepareGameIcon(Bitmap source) {
        int size = Math.max(1, home.iconSizePx);
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Path clip = new Path();
        float radius = size * 0.235f;
        clip.addRoundRect(new RectF(0f, 0f, size, size), radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float scale = Math.min(size / (float) source.getWidth(),
                size / (float) source.getHeight());
        float width = source.getWidth() * scale;
        float height = source.getHeight() * scale;
        float left = (size - width) / 2f;
        float top = (size - height) / 2f;
        canvas.drawBitmap(source, null,
                new RectF(left, top, left + width, top + height), paint);
        return output;
    }

    Bitmap defaultGameIconBitmap() {
        if (defaultGameIcon != null && defaultGameIcon.getWidth() == home.iconSizePx
                && !defaultGameIcon.isRecycled()) {
            return defaultGameIcon;
        }
        Bitmap raw = loadDefaultGameIconArtwork();
        defaultGameIcon = prepareGameIcon(raw);
        if (raw != defaultGameIcon) {
            raw.recycle();
        }
        return defaultGameIcon;
    }

    /**
     * Loads the full-square artwork used for games that ship no icon. The tile
     * mask is applied by {@link #prepareGameIcon(Bitmap)}, so the source keeps
     * its background in the corners; the pre-masked launcher icon does not and
     * would end up looking rounded instead of squircle.
     */
    Bitmap loadDefaultGameIconArtwork() {
        int size = Math.max(1, home.iconSizePx);
        try {
            Bitmap artwork = BitmapFactory.decodeResource(home.getResources(), R.drawable.default_game_icon);
            if (artwork != null) {
                return artwork;
            }
        } catch (RuntimeException ignored) {
        }
        try {
            android.graphics.drawable.Drawable drawable =
                    home.getPackageManager().getApplicationIcon(home.getPackageName());
            if (drawable != null) {
                Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                drawable.setBounds(0, 0, size, size);
                drawable.draw(canvas);
                return bitmap;
            }
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) {
        }
        android.graphics.drawable.Drawable fallback = home.getDrawable(R.mipmap.ic_launcher);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        if (fallback != null) {
            Canvas canvas = new Canvas(bitmap);
            fallback.setBounds(0, 0, size, size);
            fallback.draw(canvas);
        }
        return bitmap;
    }

    Bitmap decodeJarImage(File jar, String entryName) {
        try (ZipFile zip = new ZipFile(jar)) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                Bitmap bitmap = BitmapFactory.decodeStream(in);
                if (bitmap == null) {
                    return null;
                }
                int width = bitmap.getWidth();
                int height = bitmap.getHeight();
                float scale = home.iconSizePx / (float) Math.max(width, height);
                if (Math.abs(scale - 1f) < 0.02f) {
                    return bitmap;
                }
                Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                        Math.max(1, Math.round(width * scale)),
                        Math.max(1, Math.round(height * scale)), true);
                if (scaled != bitmap) {
                    bitmap.recycle();
                }
                return scaled;
            }
        } catch (IOException | RuntimeException exception) {
            opendoja.host.OpenDoJaLog.warn(HomeActivity.class, "cannot decode " + entryName + " from " + jar.getName(), exception);
            return null;
        }
    }

    void saveCustomIcon(HomeActivity.GameEntry game, Uri uri) throws IOException {
        try (InputStream in = home.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open selected file");
            byte[] data = readAllBytes(in);
            saveCustomIconBytes(game, data);
        }
    }

    void saveCustomIconFromFile(HomeActivity.GameEntry game, File file) throws IOException {
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] data = readAllBytes(in);
            saveCustomIconBytes(game, data);
        }
    }

    void saveCustomIconBytes(HomeActivity.GameEntry game, byte[] data) throws IOException {
        Bitmap bmp = decodeIconBytes(data);
        if (bmp == null) throw new IOException("Unsupported or invalid image");
        Bitmap scaled = scaleIcon(bmp);
        File out = new File(game.jam.getParentFile(), HomeActivity.stripExtension(game.jam.getName()) + ".icon.png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            scaled.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        if (scaled != bmp) scaled.recycle();
        bmp.recycle();
    }

    Bitmap decodeIconBytes(byte[] data) {
        // Try standard decode first
        Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
        if (bmp != null) return bmp;
        // Try ICO: find largest PNG or BMP entry
        if (data.length > 6 && data[0] == 0 && data[1] == 0 && data[2] == 1 && data[3] == 0) {
            // ICO header: reserved(2), type(2), count(2)
            int count = (data[5] & 0xFF) << 8 | (data[4] & 0xFF);
            int bestSize = 0;
            int bestOffset = 0;
            int bestLen = 0;
            int off = 6;
            for (int i = 0; i < count; i++) {
                int w = data[off] == 0 ? 256 : (data[off] & 0xFF);
                int h = data[off + 1] == 0 ? 256 : (data[off + 1] & 0xFF);
                int size = (data[off + 8] & 0xFF) | ((data[off + 9] & 0xFF) << 8)
                        | ((data[off + 10] & 0xFF) << 16) | ((data[off + 11] & 0xFF) << 24);
                int imgOff = (data[off + 12] & 0xFF) | ((data[off + 13] & 0xFF) << 8)
                        | ((data[off + 14] & 0xFF) << 16) | ((data[off + 15] & 0xFF) << 24);
                if (size > bestSize) {
                    bestSize = size;
                    bestOffset = imgOff;
                    bestLen = size;
                }
                off += 16;
            }
            if (bestLen > 0) {
                Bitmap b = BitmapFactory.decodeByteArray(data, bestOffset, bestLen);
                if (b != null) return b;
            }
        }
        return null;
    }

    Bitmap scaleIcon(Bitmap bmp) {
        int size = home.iconSizePx;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        float scale = size / (float) Math.max(w, h);
        if (Math.abs(scale - 1f) < 0.02f) return bmp;
        return Bitmap.createScaledBitmap(bmp, Math.max(1, Math.round(w * scale)),
                Math.max(1, Math.round(h * scale)), true);
    }

    byte[] readAllBytes(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
        return baos.toByteArray();
    }
}
