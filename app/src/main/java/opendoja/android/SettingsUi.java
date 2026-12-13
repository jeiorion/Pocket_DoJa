package opendoja.android;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Small toolkit for the app's option screens: a page with a top bar, grouped
 * rows on rounded cards, switches, sliders and a bottom-sheet picker. Every
 * screen is built in code, so this keeps them consistent without pulling in a
 * UI library. Rows are focusable, so the screens also work with a D-pad.
 */
final class SettingsUi {
    // Colours of the current theme (see AppStyle); refreshed for each screen.
    static int BG;
    static int CARD;
    static int DIVIDER;
    static int TEXT;
    static int SUBTEXT;
    static int ACCENT = AppStyle.SELECT;
    static int INK;
    static int ICON_BG;
    static int TRACK_OFF;
    static int OUTLINE;
    static int PRESSED;
    static boolean DARK;

    static {
        usePalette(AppStyle.palette("flow"));
    }

    static void usePalette(AppStyle.Palette p) {
        BG = p.background;
        CARD = p.card;
        DIVIDER = p.divider;
        TEXT = p.text;
        SUBTEXT = p.subtext;
        INK = p.ink;
        ICON_BG = p.badge;
        TRACK_OFF = p.trackOff;
        OUTLINE = p.outline;
        PRESSED = p.pressed;
        DARK = p.dark;
    }

    private final Activity activity;
    private final float density;

    private final AppStyle.Palette palette;

    SettingsUi(Activity activity) {
        this(activity, AppStyle.palette(activity));
    }

    /** Uses the given theme's colours instead of the saved one (theme preview). */
    SettingsUi(Activity activity, AppStyle.Palette palette) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
        this.palette = palette;
        usePalette(palette);
    }

    AppStyle.Palette palette() {
        return palette;
    }

    Typeface pixel(boolean bold) {
        return AppStyle.pixel(activity, bold);
    }

    int dp(float value) {
        return Math.round(value * density);
    }

    /** A full screen with a back arrow, a title and a scrolling column. */
    static final class Page {
        final View root;
        final LinearLayout content;
        final View back;

        Page(View root, LinearLayout content, View back) {
            this.root = root;
            this.content = content;
            this.back = back;
        }
    }

    /** One row of a group. The subtitle and switch are optional. */
    static final class Row {
        final View view;
        final TextView title;
        final TextView subtitle;
        final Toggle toggle;

        Row(View view, TextView title, TextView subtitle, Toggle toggle) {
            this.view = view;
            this.title = title;
            this.subtitle = subtitle;
            this.toggle = toggle;
        }

        void setSubtitle(CharSequence text) {
            if (subtitle == null) {
                return;
            }
            subtitle.setText(text);
            subtitle.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
        }

        void setEnabled(boolean enabled) {
            view.setEnabled(enabled);
            view.setAlpha(enabled ? 1f : 0.4f);
        }
    }

    /** A labelled slider. The caller sets the range and listener. */
    static final class Slider {
        final TextView label;
        final SeekBar bar;

        Slider(TextView label, SeekBar bar) {
            this.label = label;
            this.bar = bar;
        }
    }

    Page page(String title, Runnable onBack) {
        LinearLayout outer = new LinearLayout(activity);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);

        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), dp(8), dp(16), dp(8));
        bar.setBackground(AppStyle.barBackground(palette));

        Icon back = new Icon(activity, Icon.BACK, false);
        back.setFocusable(true);
        back.setClickable(true);
        back.setContentDescription(activity.getString(R.string.settings_back));
        back.setBackground(rowBackground(true));
        back.setOnClickListener(v -> onBack.run());
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView titleView = new TextView(activity);
        titleView.setText(title);
        titleView.setTextColor(palette.barText);
        titleView.setTextSize(22f);
        titleView.setTypeface(pixel(true));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setPadding(dp(8), 0, 0, 0);
        bar.addView(titleView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        outer.addView(bar, matchWrap());
        View barLine = new View(activity);
        barLine.setBackgroundColor(OUTLINE);
        outer.addView(barLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        FocusHighlight.disable(scroll);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), 0, dp(16), dp(24));
        scroll.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return new Page(outer, content, back);
    }

    void sectionLabel(LinearLayout parent, String text) {
        TextView label = new TextView(activity);
        label.setText(text);
        label.setTextColor(INK);
        label.setTextSize(15f);
        label.setTypeface(pixel(true));
        label.setPadding(dp(12), dp(20), dp(12), dp(8));
        parent.addView(label, matchWrap());
    }

    /** A rounded card; add rows to it with the row methods below. */
    LinearLayout group(LinearLayout parent) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(AppStyle.card(palette, dp(12), Math.max(1, dp(1))));
        card.setClipToOutline(true);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = parent.getChildCount() == 0 ? dp(8) : 0;
        lp.bottomMargin = dp(4);
        parent.addView(card, lp);
        return card;
    }

    /** A main-menu entry: round icon, title, short summary and a chevron. */
    Row categoryRow(LinearLayout group, int icon, String title, String summary,
                    Runnable onClick) {
        LinearLayout row = baseRow(group, onClick);
        Icon badge = new Icon(activity, icon, true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(40), dp(40));
        ilp.rightMargin = dp(16);
        row.addView(badge, ilp);
        Row result = addTexts(row, title, summary);
        row.addView(new Icon(activity, Icon.CHEVRON, false),
                new LinearLayout.LayoutParams(dp(20), dp(20)));
        return result;
    }

    /** A row that opens something; the subtitle shows the current value. */
    Row navRow(LinearLayout group, String title, String value, boolean chevron,
               Runnable onClick) {
        LinearLayout row = baseRow(group, onClick);
        Row result = addTexts(row, title, value);
        if (chevron) {
            row.addView(new Icon(activity, Icon.CHEVRON, false),
                    new LinearLayout.LayoutParams(dp(20), dp(20)));
        }
        return result;
    }

    Row switchRow(LinearLayout group, String title, String description, boolean checked,
                  Consumer<Boolean> onChange) {
        Toggle toggle = new Toggle(activity, checked);
        LinearLayout row = baseRow(group, null);
        Row result = addTexts(row, title, description);
        row.addView(toggle, new LinearLayout.LayoutParams(dp(44), dp(26)));
        row.setOnClickListener(v -> {
            toggle.setChecked(!toggle.isChecked());
            onChange.accept(toggle.isChecked());
        });
        return new Row(result.view, result.title, result.subtitle, toggle);
    }

    /**
     * One choice of a list shown in place: a radio mark, the title, an
     * optional subtitle and an optional colour swatch (a theme's bar).
     */
    View radioRow(LinearLayout group, String title, String subtitle, boolean checked,
                  int[] swatch, Runnable onClick) {
        LinearLayout row = baseRow(group, onClick);
        Radio radio = new Radio(activity, checked);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(22), dp(22));
        rlp.rightMargin = dp(16);
        row.addView(radio, rlp);
        addTexts(row, title, subtitle);
        if (swatch != null) {
            View chip = new View(activity);
            GradientDrawable d = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, swatch);
            d.setCornerRadius(dp(8));
            d.setStroke(Math.max(1, dp(1)), OUTLINE);
            chip.setBackground(d);
            row.addView(chip, new LinearLayout.LayoutParams(dp(56), dp(32)));
        }
        return row;
    }

    /** A row that only shows information. */
    Row infoRow(LinearLayout group, String title, String subtitle) {
        LinearLayout row = baseRow(group, null);
        row.setFocusable(false);
        row.setClickable(false);
        return addTexts(row, title, subtitle);
    }

    /** Explanatory text between cards. */
    TextView note(LinearLayout parent, String text) {
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextColor(SUBTEXT);
        t.setTextSize(13f);
        t.setPadding(dp(12), dp(2), dp(12), dp(8));
        parent.addView(t, matchWrap());
        return t;
    }

    /** A large figure in the pixel font with a caption, e.g. total storage. */
    void headline(LinearLayout parent, String figure, String caption) {
        LinearLayout card = group(parent);
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        TextView big = new TextView(activity);
        big.setText(figure);
        big.setTextColor(TEXT);
        big.setTextSize(32f);
        big.setTypeface(pixel(true));
        card.addView(big, matchWrap());
        TextView small = new TextView(activity);
        small.setText(caption);
        small.setTextColor(SUBTEXT);
        small.setTextSize(13f);
        card.addView(small, matchWrap());
    }

    Slider sliderRow(LinearLayout group, String label) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(8));
        TextView text = new TextView(activity);
        text.setText(label);
        text.setTextColor(TEXT);
        text.setTextSize(15f);
        box.addView(text, matchWrap());

        SeekBar bar = new SeekBar(activity);
        bar.setBackground(null);
        bar.setProgressDrawable(sliderTrack());
        bar.setThumb(sliderThumb());
        bar.setThumbOffset(0);
        bar.setPadding(dp(11), dp(8), dp(11), dp(8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            bar.setSplitTrack(false);
        }
        box.addView(bar, matchWrap());
        addToGroup(group, box);
        return new Slider(text, bar);
    }

    /**
     * Bottom sheet with one choice per row. The picked row is marked at once
     * and the sheet closes a moment later, so the change is visible.
     */
    void choose(String title, String[] labels, int selected, IntConsumer onPick) {
        sheet(title, labels, selected, onPick, true);
    }

    /** Bottom sheet listing actions (no radio marks); a tap runs one and closes. */
    void actions(String title, String[] labels, IntConsumer onPick) {
        sheet(title, labels, -1, onPick, false);
    }

    /** A bottom sheet the caller fills with rows (switches, actions…). */
    static final class Sheet {
        final Dialog dialog;
        final LinearLayout list;

        Sheet(Dialog dialog, LinearLayout list) {
            this.dialog = dialog;
            this.list = list;
        }
    }

    /**
     * Builds a bottom sheet with the library's card look: a rounded top edge,
     * a thin outline, a pull handle and a title in the pixel font.
     */
    Sheet openSheet(String title) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        float r = dp(20);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        bg.setStroke(Math.max(1, dp(1)), OUTLINE);
        sheet.setBackground(bg);
        sheet.setPadding(dp(8), dp(10), dp(8), dp(16));

        View handle = new View(activity);
        GradientDrawable hbg = new GradientDrawable();
        hbg.setColor(TRACK_OFF);
        hbg.setCornerRadius(dp(2));
        handle.setBackground(hbg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(8);
        sheet.addView(handle, hlp);

        TextView titleView = new TextView(activity);
        titleView.setText(title);
        titleView.setTextColor(TEXT);
        titleView.setTextSize(19f);
        titleView.setTypeface(pixel(true));
        titleView.setPadding(dp(16), dp(8), dp(16), dp(12));
        sheet.addView(titleView, matchWrap());

        ScrollView scroll = new ScrollView(activity);
        FocusHighlight.disable(scroll);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        sheet.addView(scroll, matchWrap());
        dialog.setContentView(sheet);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.getDecorView().setPadding(0, 0, 0, 0);
            window.setGravity(Gravity.BOTTOM);
            int width = ViewGroup.LayoutParams.MATCH_PARENT;
            android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            if (dm.widthPixels > dm.heightPixels) {
                // Landscape: a centred sheet rather than one across the whole width.
                width = Math.min(dm.widthPixels, dp(560));
            }
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setWindowAnimations(android.R.style.Animation_InputMethod);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.5f);
        }
        return new Sheet(dialog, list);
    }

    /** A row in a sheet: optional radio mark, label, optional colour. */
    View sheetRow(Sheet sheet, String label, Radio mark, int textColor, Runnable onClick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setFocusable(true);
        row.setClickable(true);
        row.setBackground(rowBackground(true));
        if (mark != null) {
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(22), dp(22));
            rlp.rightMargin = dp(16);
            row.addView(mark, rlp);
        }
        TextView text = new TextView(activity);
        text.setText(label);
        text.setTextColor(textColor);
        text.setTextSize(16f);
        row.addView(text, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> onClick.run());
        sheet.list.addView(row, matchWrap());
        return row;
    }

    /** A switch row in a sheet. */
    View sheetSwitch(Sheet sheet, String label, boolean checked, Consumer<Boolean> onChange) {
        Toggle toggle = new Toggle(activity, checked);
        View[] holder = new View[1];
        holder[0] = sheetRow(sheet, label, null, TEXT, () -> {
            toggle.setChecked(!toggle.isChecked());
            onChange.accept(toggle.isChecked());
        });
        ((LinearLayout) holder[0]).addView(toggle, new LinearLayout.LayoutParams(dp(44), dp(26)));
        return holder[0];
    }

    /** Text colour for destructive actions (exit, delete). */
    int dangerColor() {
        return DARK ? 0xFFFF8A80 : 0xFFC62828;
    }

    void showSheet(Sheet sheet, View focus) {
        sheet.dialog.setOnShowListener(d -> {
            View target = focus;
            if (target == null && sheet.list.getChildCount() > 0) {
                target = sheet.list.getChildAt(0);
            }
            if (target != null) {
                target.requestFocus();
            }
        });
        sheet.dialog.show();
    }

    private void sheet(String title, String[] labels, int selected, IntConsumer onPick,
                       boolean radios) {
        Sheet sheet = openSheet(title);
        Radio[] marks = new Radio[labels.length];
        View focusTarget = null;
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            if (radios) {
                marks[i] = new Radio(activity, i == selected);
            }
            View row = sheetRow(sheet, labels[i], marks[i], TEXT, () -> {
                if (radios) {
                    for (int k = 0; k < marks.length; k++) {
                        marks[k].setChecked(k == index);
                    }
                    onPick.accept(index);
                    sheet.list.postDelayed(sheet.dialog::dismiss, 160);
                } else {
                    sheet.dialog.dismiss();
                    onPick.accept(index);
                }
            });
            if (i == selected) {
                focusTarget = row;
            }
        }
        showSheet(sheet, focusTarget);
    }

    // ---- building blocks ----

    private LinearLayout baseRow(LinearLayout group, Runnable onClick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setFocusable(true);
        row.setClickable(true);
        row.setBackground(rowBackground(false));
        if (onClick != null) {
            row.setOnClickListener(v -> onClick.run());
        }
        addToGroup(group, row);
        return row;
    }

    private Row addTexts(LinearLayout row, String title, String subtitle) {
        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(activity);
        t.setText(title);
        t.setTextColor(TEXT);
        t.setTextSize(15f);
        texts.addView(t, matchWrap());
        TextView s = new TextView(activity);
        s.setTextColor(SUBTEXT);
        s.setTextSize(13f);
        s.setPadding(0, dp(2), 0, 0);
        texts.addView(s, matchWrap());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(12);
        row.addView(texts, lp);
        Row result = new Row(row, t, s, null);
        result.setSubtitle(subtitle);
        return result;
    }

    private void addToGroup(LinearLayout group, View row) {
        if (group.getChildCount() > 0) {
            View divider = new View(activity);
            divider.setBackgroundColor(DIVIDER);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f)));
            dlp.leftMargin = dp(16);
            group.addView(divider, dlp);
        }
        group.addView(row, matchWrap());
    }

    /** Pressed and focused states; focus draws an accent outline for D-pad use. */
    Drawable rowBackground(boolean rounded) {
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(PRESSED);
        focused.setStroke(dp(3), ACCENT);
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(PRESSED);
        if (rounded) {
            focused.setCornerRadius(dp(12));
            pressed.setCornerRadius(dp(12));
        }
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
        return states;
    }

    /** Row waiting for input (e.g. a key to bind): yellow fill and outline. */
    Drawable captureBackground() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0x55FFD600);
        d.setStroke(dp(3), ACCENT);
        return d;
    }

    private Drawable sliderTrack() {
        int inset = dp(8);
        GradientDrawable track = new GradientDrawable();
        track.setColor(TRACK_OFF);
        track.setCornerRadius(dp(2));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(ACCENT);
        fill.setCornerRadius(dp(2));
        Drawable progress = new ClipDrawable(new InsetDrawable(fill, 0, inset, 0, inset),
                Gravity.LEFT, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{
                new InsetDrawable(track, 0, inset, 0, inset), progress});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        return layers;
    }

    private Drawable sliderThumb() {
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focused = new GradientDrawable();
        focused.setShape(GradientDrawable.OVAL);
        focused.setColor(ACCENT);
        focused.setStroke(dp(4), OUTLINE);
        focused.setSize(dp(22), dp(22));
        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.OVAL);
        normal.setColor(ACCENT);
        normal.setStroke(Math.max(1, dp(1.5f)), OUTLINE);
        normal.setSize(dp(22), dp(22));
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[0], normal);
        return states;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    // ---- drawn widgets ----

    /** On/off switch drawn in the app's colours; the row handles the clicks. */
    static final class Toggle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean checked;
        private float position;

        Toggle(Context context, boolean checked) {
            super(context);
            this.checked = checked;
            this.position = checked ? 1f : 0f;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        boolean isChecked() {
            return checked;
        }

        void setChecked(boolean value) {
            if (checked == value) {
                return;
            }
            checked = value;
            android.animation.ValueAnimator anim =
                    android.animation.ValueAnimator.ofFloat(position, value ? 1f : 0f);
            anim.setDuration(140);
            anim.addUpdateListener(a -> {
                position = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = h / 2f;
            float line = Math.max(1f, h * 0.05f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(TRACK_OFF, ACCENT, position));
            rect.set(line / 2, line / 2, w - line / 2, h - line / 2);
            canvas.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(line);
            paint.setColor(OUTLINE);
            canvas.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.FILL);
            float inset = h * 0.16f;
            float knob = r - inset;
            float cx = r + (w - 2 * r) * position;
            paint.setColor(DARK ? blend(SUBTEXT, 0xFF1A2327, position) : OUTLINE);
            canvas.drawCircle(cx, r, knob, paint);
        }
    }

    /** Radio mark for the bottom-sheet picker. */
    static final class Radio extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean checked;

        Radio(Context context, boolean checked) {
            super(context);
            this.checked = checked;
        }

        void setChecked(boolean value) {
            checked = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float c = getWidth() / 2f;
            float stroke = getWidth() * 0.1f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(checked ? OUTLINE : SUBTEXT);
            canvas.drawCircle(c, c, c - stroke, paint);
            if (checked) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ACCENT);
                canvas.drawCircle(c, c, c * 0.52f, paint);
            }
        }
    }

    /** Simple line icons, drawn so the app needs no icon assets. */
    static final class Icon extends View {
        static final int BACK = 0;
        static final int CHEVRON = 1;
        static final int DISPLAY = 2;
        static final int CONTROLS = 3;
        static final int APPEARANCE = 4;
        static final int SYSTEM = 5;
        static final int STORAGE = 6;
        static final int FOLDER = 7;
        static final int GAME_FILE = 8;
        static final int UP = 9;
        static final int SD_CARD = 10;
        static final int DOWNLOAD = 11;
        static final int HISTORY = 12;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final int type;
        private final boolean badge;

        Icon(Context context, int type, boolean badge) {
            super(context);
            this.type = type;
            this.badge = badge;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setImportantForAccessibility(type == BACK
                    ? IMPORTANT_FOR_ACCESSIBILITY_YES : IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            if (badge) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ICON_BG);
                float radius = Math.min(w, h) / 2f;
                canvas.drawCircle(cx, cy, radius - 1f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, radius * 0.06f));
                paint.setColor(OUTLINE);
                canvas.drawCircle(cx, cy, radius - 1f, paint);
            }
            // Icons are drawn on a 24-unit grid centred in the view.
            float u = (badge ? Math.min(w, h) * 0.55f : Math.min(w, h) * 0.5f) / 24f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(badge ? INK : (type == CHEVRON ? SUBTEXT : TEXT));
            canvas.save();
            canvas.translate(cx - 12 * u, cy - 12 * u);
            canvas.scale(u, u);
            paint.setStrokeWidth(badge ? 2f : 2.2f);
            drawGlyph(canvas);
            canvas.restore();
        }

        private void drawGlyph(Canvas c) {
            path.reset();
            switch (type) {
                case BACK:
                    path.moveTo(19, 12);
                    path.lineTo(5, 12);
                    path.moveTo(11, 6);
                    path.lineTo(5, 12);
                    path.lineTo(11, 18);
                    c.drawPath(path, paint);
                    break;
                case CHEVRON:
                    path.moveTo(9, 5);
                    path.lineTo(16, 12);
                    path.lineTo(9, 19);
                    c.drawPath(path, paint);
                    break;
                case DISPLAY:
                    rect.set(6, 2, 18, 22);
                    c.drawRoundRect(rect, 2.5f, 2.5f, paint);
                    c.drawLine(10.5f, 18.5f, 13.5f, 18.5f, paint);
                    break;
                case CONTROLS:
                    rect.set(1.5f, 6, 22.5f, 18);
                    c.drawRoundRect(rect, 6, 6, paint);
                    c.drawLine(7.5f, 9.5f, 7.5f, 14.5f, paint);
                    c.drawLine(5, 12, 10, 12, paint);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(15.5f, 13, 1.3f, paint);
                    c.drawCircle(18, 10.5f, 1.3f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    break;
                case APPEARANCE:
                    path.moveTo(12, 2.5f);
                    path.cubicTo(6.5f, 2.5f, 2.5f, 6.5f, 2.5f, 12);
                    path.cubicTo(2.5f, 17.5f, 6.5f, 21.5f, 12, 21.5f);
                    path.cubicTo(14, 21.5f, 14, 19.5f, 13, 18.5f);
                    path.cubicTo(12, 17.5f, 12.5f, 15.5f, 14.5f, 15.5f);
                    path.lineTo(17, 15.5f);
                    path.cubicTo(19.5f, 15.5f, 21.5f, 13.5f, 21.5f, 11);
                    path.cubicTo(21.5f, 6.5f, 17.5f, 2.5f, 12, 2.5f);
                    path.close();
                    c.drawPath(path, paint);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(7.5f, 11, 1.4f, paint);
                    c.drawCircle(10.5f, 7, 1.4f, paint);
                    c.drawCircle(15.5f, 7.5f, 1.4f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    break;
                case SYSTEM:
                    rect.set(6, 6, 18, 18);
                    c.drawRoundRect(rect, 2, 2, paint);
                    rect.set(9.5f, 9.5f, 14.5f, 14.5f);
                    c.drawRect(rect, paint);
                    for (float p : new float[]{9, 12, 15}) {
                        c.drawLine(p, 2.5f, p, 6, paint);
                        c.drawLine(p, 18, p, 21.5f, paint);
                        c.drawLine(2.5f, p, 6, p, paint);
                        c.drawLine(18, p, 21.5f, p, paint);
                    }
                    break;
                case STORAGE:
                    rect.set(4, 2.5f, 20, 7.5f);
                    c.drawOval(rect, paint);
                    c.drawLine(4, 5, 4, 19, paint);
                    c.drawLine(20, 5, 20, 19, paint);
                    rect.set(4, 9.5f, 20, 14.5f);
                    c.drawArc(rect, 0, 180, false, paint);
                    rect.set(4, 16.5f, 20, 21.5f);
                    c.drawArc(rect, 0, 180, false, paint);
                    break;
                case FOLDER:
                    path.moveTo(2.5f, 18.5f);
                    path.lineTo(2.5f, 6);
                    path.quadTo(2.5f, 4.5f, 4, 4.5f);
                    path.lineTo(9, 4.5f);
                    path.lineTo(11, 7);
                    path.lineTo(20, 7);
                    path.quadTo(21.5f, 7, 21.5f, 8.5f);
                    path.lineTo(21.5f, 18.5f);
                    path.quadTo(21.5f, 20, 20, 20);
                    path.lineTo(4, 20);
                    path.quadTo(2.5f, 20, 2.5f, 18.5f);
                    path.close();
                    c.drawPath(path, paint);
                    c.drawLine(2.5f, 10, 21.5f, 10, paint);
                    break;
                case GAME_FILE:
                    rect.set(6, 2.5f, 18, 21.5f);
                    c.drawRoundRect(rect, 2.5f, 2.5f, paint);
                    rect.set(8.5f, 5.5f, 15.5f, 11.5f);
                    c.drawRect(rect, paint);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(10, 16, 1.2f, paint);
                    c.drawCircle(14, 16, 1.2f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    break;
                case UP:
                    path.moveTo(12, 19);
                    path.lineTo(12, 5);
                    path.moveTo(6, 11);
                    path.lineTo(12, 5);
                    path.lineTo(18, 11);
                    c.drawPath(path, paint);
                    break;
                case SD_CARD:
                    path.moveTo(9, 2.5f);
                    path.lineTo(18, 2.5f);
                    path.quadTo(19.5f, 2.5f, 19.5f, 4);
                    path.lineTo(19.5f, 20);
                    path.quadTo(19.5f, 21.5f, 18, 21.5f);
                    path.lineTo(6, 21.5f);
                    path.quadTo(4.5f, 21.5f, 4.5f, 20);
                    path.lineTo(4.5f, 7);
                    path.close();
                    c.drawPath(path, paint);
                    c.drawLine(10, 5.5f, 10, 8.5f, paint);
                    c.drawLine(13, 5.5f, 13, 8.5f, paint);
                    c.drawLine(16, 5.5f, 16, 8.5f, paint);
                    break;
                case DOWNLOAD:
                    path.moveTo(12, 3);
                    path.lineTo(12, 15);
                    path.moveTo(7, 10);
                    path.lineTo(12, 15);
                    path.lineTo(17, 10);
                    path.moveTo(4, 20.5f);
                    path.lineTo(20, 20.5f);
                    c.drawPath(path, paint);
                    break;
                case HISTORY:
                    c.drawCircle(12, 12, 9, paint);
                    path.moveTo(12, 7);
                    path.lineTo(12, 12);
                    path.lineTo(15.5f, 14);
                    c.drawPath(path, paint);
                    break;
                default:
                    break;
            }
        }
    }

    static int blend(int from, int to, float t) {
        int a = Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t);
        int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t);
        int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t);
        int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t);
        return Color.argb(a, r, g, b);
    }
}
