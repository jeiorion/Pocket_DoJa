package opendoja.android;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

/**
 * The app's look in one place, taken from the library screen: each theme has
 * its own bar gradient and tint, cards are light with a thin dark outline,
 * the selected or focused item is yellow, and headings use the pixel font.
 * Every screen and dialog reads its colours from here so they follow the
 * theme chosen under Theme.
 */
final class AppStyle {
    /** Yellow used for the selected game, focus and "on" states everywhere. */
    static final int SELECT = 0xFFFFD600;

    private static Typeface pixelBold;
    private static Typeface pixelRegular;

    private AppStyle() {
    }

    /** Colours of one theme. */
    static final class Palette {
        final String theme;
        final boolean dark;
        final int[] bar;
        final int barText;
        final int background;
        final int card;
        final int outline;
        final int divider;
        final int text;
        final int subtext;
        /** Strong theme colour for section labels and icons. */
        final int ink;
        final int badge;
        final int trackOff;
        final int pressed;

        Palette(String theme, boolean dark, int[] bar, int barText, int background, int card,
                int outline, int divider, int text, int subtext, int ink, int badge,
                int trackOff, int pressed) {
            this.theme = theme;
            this.dark = dark;
            this.bar = bar;
            this.barText = barText;
            this.background = background;
            this.card = card;
            this.outline = outline;
            this.divider = divider;
            this.text = text;
            this.subtext = subtext;
            this.ink = ink;
            this.badge = badge;
            this.trackOff = trackOff;
            this.pressed = pressed;
        }
    }

    static String themeName(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(ThemeActivity.PREFS_NAME,
                Context.MODE_PRIVATE);
        return prefs.getString(ThemeActivity.KEY_THEME, "flow");
    }

    static Palette palette(Context context) {
        return palette(themeName(context));
    }

    static Palette palette(String theme) {
        int outline = 0xFF2A2E36;
        int text = 0xFF1A1A1A;
        int subtext = 0xFF5F6670;
        int divider = 0x1F000000;
        int pressed = 0x14000000;
        switch (theme) {
            case "flow-dream":
                return new Palette(theme, false, barColors(theme), text, 0xFFFCE4EC, 0xFFFFF7FA,
                        outline, divider, text, subtext, 0xFFC2185B, 0xFFF8BBD0, 0xFFE9CDD6,
                        pressed);
            case "flow-azure":
                return new Palette(theme, false, barColors(theme), text, 0xFFE1F5FE, 0xFFF7FCFF,
                        outline, divider, text, subtext, 0xFF0277BD, 0xFFB3E5FC, 0xFFC9DDE6,
                        pressed);
            case "flow-green":
                return new Palette(theme, false, barColors(theme), text, 0xFFF1F8E9, 0xFFFBFEF7,
                        outline, divider, text, subtext, 0xFF558B2F, 0xFFDCEDC8, 0xFFD4DECB,
                        pressed);
            case "flow-midnight":
                return new Palette(theme, true, barColors(theme), 0xFFFFFFFF, 0xFF1A2327,
                        0xFF263238, 0xFF546E7A, 0x33FFFFFF, 0xFFFFFFFF, 0xFFB0BEC5, SELECT,
                        0xFF37474F, 0xFF455A64, 0x1FFFFFFF);
            default:
                return new Palette(theme, false, barColors(theme), text, 0xFFF2F3F5, 0xFFFFFFFF,
                        outline, divider, text, subtext, 0xFF2A2E36, 0xFFEEEEEE, 0xFFD5D8DC,
                        pressed);
        }
    }

    /** Top-bar gradient, top to bottom, as on the library screen. */
    static int[] barColors(String theme) {
        switch (theme) {
            case "flow-dream":
                return new int[]{0xFFF8BBD0, 0xFFF48FB1, 0xFFEC407A};
            case "flow-azure":
                return new int[]{0xFFB3E5FC, 0xFF81D4FA, 0xFF4FC3F7};
            case "flow-green":
                return new int[]{0xFFDCEDC8, 0xFFC5E1A5, 0xFFAED581};
            case "flow-midnight":
                return new int[]{0xFF37474F, 0xFF263238, 0xFF1A2327};
            default:
                return new int[]{0xFFFFFFFF, 0xFFF5F5F5, 0xFFEEEEEE};
        }
    }

    static GradientDrawable barBackground(Palette p) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, p.bar);
    }

    /** A card like the library's game tiles: light fill, thin dark outline. */
    static GradientDrawable card(Palette p, float radiusPx, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(p.card);
        d.setCornerRadius(radiusPx);
        d.setStroke(strokePx, p.outline);
        return d;
    }

    /** Pixelify Sans, the library's font. Missing glyphs (CJK) fall back to the system font. */
    static synchronized Typeface pixel(Context context, boolean bold) {
        try {
            if (bold) {
                if (pixelBold == null) {
                    pixelBold = Typeface.createFromAsset(context.getAssets(),
                            "fonts/PixelifySans-Bold.ttf");
                }
                return pixelBold;
            }
            if (pixelRegular == null) {
                pixelRegular = Typeface.createFromAsset(context.getAssets(),
                        "fonts/PixelifySans-Regular.ttf");
            }
            return pixelRegular;
        } catch (RuntimeException e) {
            return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
        }
    }

    /**
     * Applies the light or dark app theme, which styles the system dialogs.
     * Call before {@code super.onCreate} in every activity.
     */
    static void applyTheme(Activity activity) {
        activity.setTheme(palette(activity).dark ? R.style.AppTheme_Dark : R.style.AppTheme);
    }
}
