package opendoja.android;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Paints the on-screen keys in the style of a Japanese flip phone: pearl keys
 * with a raised lip that sinks when pressed, letters under the digits, pill
 * soft keys and a round D-pad with a centre button. Drawn as vectors at the
 * key's final size, so corners and text stay sharp in any layout.
 *
 * <p>The translucent variant keeps the same shapes with frosted faces and
 * white text, so more of the game shows through.</p>
 */
final class KeitaiKeys {
    static final String STYLE_KEITAI = "keitai";
    static final String STYLE_KEITAI_GLASS = "keitai_glass";
    static final String STYLE_ORIGINAL = "original";

    static final int KIND_NUMBER = 0;
    static final int KIND_SOFT = 1;
    static final int KIND_FUNCTION = 2;

    private static final Typeface LABEL_FACE = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    /** Colours of one variant. Gradients run from the top of a face to its bottom. */
    private static final class Palette {
        int lip;
        int edge;
        int highlight;
        int text;
        int subText;
        int textShadow;
        int arrow;
        int pressOverlay;
        int groove;
        Shader face;
        Shader softFace;
        Shader pressedFace;
        Shader glint;
    }

    private final Palette opaque = new Palette();
    private final Palette glass = new Palette();
    private final Matrix shaderMatrix = new Matrix();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF face = new RectF();
    private final RectF oval = new RectF();
    private final Path path = new Path();
    private final android.graphics.Rect glyphBounds = new android.graphics.Rect();

    KeitaiKeys() {
        opaque.lip = 0xFF8A867C;
        opaque.edge = 0xFF9E998D;
        opaque.highlight = 0xCCFFFFFF;
        opaque.text = 0xFF2B2A27;
        opaque.subText = 0xFF6B6860;
        opaque.textShadow = 0;
        opaque.arrow = 0xFF5F5E5A;
        opaque.pressOverlay = 0x24000000;
        opaque.groove = 0x55807B70;
        opaque.face = gradient(0xFFF7F5F0, 0xFFDDD9CF);
        opaque.softFace = gradient(0xFFE6E2D8, 0xFFC8C3B7);
        opaque.pressedFace = gradient(0xFFD6D2C7, 0xFFC4BFB3);
        opaque.glint = gradient(opaque.highlight, opaque.highlight & 0x00FFFFFF);

        glass.lip = 0x40000000;
        glass.edge = 0x99FFFFFF;
        glass.highlight = 0xB3FFFFFF;
        glass.text = 0xFFFFFFFF;
        glass.subText = 0xDDFFFFFF;
        glass.textShadow = 0xA0000000;
        glass.arrow = 0xF2FFFFFF;
        glass.pressOverlay = 0x40FFFFFF;
        glass.groove = 0x66FFFFFF;
        glass.face = gradient(0x66F6F2EA, 0x24F6F2EA);
        glass.softFace = gradient(0x52E6E0D4, 0x1CE6E0D4);
        glass.pressedFace = gradient(0x9CFFFFFF, 0x5CFFFFFF);
        glass.glint = gradient(glass.highlight, glass.highlight & 0x00FFFFFF);

        stroke.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(LABEL_FACE);
    }

    private static Shader gradient(int top, int bottom) {
        return new LinearGradient(0f, 0f, 0f, 1f, top, bottom, Shader.TileMode.CLAMP);
    }

    /** Letters printed under the digit keys, as on a handset keypad. */
    static String lettersFor(String digit) {
        switch (digit) {
            case "2": return "abc";
            case "3": return "def";
            case "4": return "ghi";
            case "5": return "jkl";
            case "6": return "mno";
            case "7": return "pqrs";
            case "8": return "tuv";
            case "9": return "wxyz";
            default: return null;
        }
    }

    /** Draws one key. {@code alpha} is the overall opacity, 0-255. */
    void drawKey(Canvas canvas, RectF rect, int kind, String label, String letters,
                 boolean pressed, boolean translucent, int alpha) {
        Palette p = translucent ? glass : opaque;
        float w = rect.width();
        float h = rect.height();
        if (w <= 0f || h <= 0f || alpha <= 0) {
            return;
        }
        float lip = Math.max(2f, h * 0.07f);
        float radius = kind == KIND_NUMBER ? Math.min(w, h) * 0.30f : Math.min(w, h - lip) / 2f;
        float edgeWidth = Math.max(1f, Math.min(w, h) * 0.022f);

        // The lip: the side of the key, visible under an unpressed face.
        if (!pressed) {
            face.set(rect.left, rect.top + lip, rect.right, rect.bottom);
            fill.setShader(null);
            fill.setColor(scale(p.lip, alpha));
            canvas.drawRoundRect(face, radius, radius, fill);
            face.set(rect.left, rect.top, rect.right, rect.bottom - lip);
        } else {
            face.set(rect.left, rect.top + lip, rect.right, rect.bottom);
        }

        Shader shader = pressed ? p.pressedFace : (kind == KIND_SOFT ? p.softFace : p.face);
        paintShader(shader, face, alpha);
        canvas.drawRoundRect(face, radius, radius, fill);
        fill.setShader(null);

        stroke.setStrokeWidth(edgeWidth);
        stroke.setColor(scale(p.edge, alpha));
        canvas.drawRoundRect(face, radius, radius, stroke);

        // A thin glint along the top edge that fades out down the sides.
        if (!pressed) {
            float inset = edgeWidth * 1.6f;
            oval.set(face.left + inset, face.top + inset, face.right - inset, face.bottom - inset);
            glintStroke(p, oval.top, face.height() * 0.4f, edgeWidth * 0.9f, alpha);
            float r = Math.max(0f, radius - inset);
            canvas.drawRoundRect(oval, r, r, stroke);
            stroke.setShader(null);
        }

        drawLabel(canvas, p, kind, label, letters, alpha);
    }

    private void drawLabel(Canvas canvas, Palette p, int kind, String label, String letters,
                           int alpha) {
        if (label == null || label.isEmpty()) {
            return;
        }
        float fw = face.width();
        float fh = face.height();
        if (kind == KIND_NUMBER && letters != null && fw > fh * 1.8f) {
            drawWideNumber(canvas, p, label, letters, alpha);
            return;
        }
        boolean withLetters = kind == KIND_NUMBER && letters != null && fh >= 30f;
        float size = kind == KIND_NUMBER ? Math.min(fh * 0.48f, fw * 0.52f) : fh * 0.40f;
        text.setTextSize(size);
        float maxWidth = fw * (kind == KIND_NUMBER ? 0.8f : 0.82f);
        float measured = text.measureText(label);
        if (measured > maxWidth && measured > 0f) {
            text.setTextSize(Math.max(7f, size * maxWidth / measured));
        }
        if (p.textShadow != 0) {
            text.setShadowLayer(Math.max(1.5f, fh * 0.05f), 0f, Math.max(0.5f, fh * 0.015f),
                    scale(p.textShadow, alpha));
        } else {
            text.clearShadowLayer();
        }
        text.setColor(scale(p.text, alpha));
        Paint.FontMetrics metrics = text.getFontMetrics();
        float centreY = withLetters ? face.centerY() - fh * 0.09f : face.centerY();
        float baseline;
        if (kind == KIND_NUMBER) {
            // Centre the glyph itself: "*" sits high in its em box.
            text.getTextBounds(label, 0, label.length(), glyphBounds);
            baseline = centreY - glyphBounds.exactCenterY();
        } else {
            baseline = centreY - (metrics.ascent + metrics.descent) / 2f;
        }
        canvas.drawText(label, face.centerX(), baseline, text);
        if (withLetters) {
            text.setTextSize(fh * 0.17f);
            text.setColor(scale(p.subText, alpha));
            metrics = text.getFontMetrics();
            float letterY = face.centerY() + fh * 0.27f;
            canvas.drawText(letters, face.centerX(),
                    letterY - (metrics.ascent + metrics.descent) / 2f, text);
        }
        text.clearShadowLayer();
    }

    /** Wide, short number keys: the letters sit beside the digit instead of under it. */
    private void drawWideNumber(Canvas canvas, Palette p, String digit, String letters, int alpha) {
        float fh = face.height();
        if (p.textShadow != 0) {
            text.setShadowLayer(Math.max(1.5f, fh * 0.05f), 0f, Math.max(0.5f, fh * 0.015f),
                    scale(p.textShadow, alpha));
        }
        text.setTextAlign(Paint.Align.LEFT);
        float digitSize = fh * 0.56f;
        float letterSize = fh * 0.30f;
        text.setTextSize(digitSize);
        float digitWidth = text.measureText(digit);
        text.getTextBounds(digit, 0, digit.length(), glyphBounds);
        float baseline = face.centerY() - glyphBounds.exactCenterY();
        text.setTextSize(letterSize);
        float letterWidth = text.measureText(letters);
        float gap = fh * 0.16f;
        float left = face.centerX() - (digitWidth + gap + letterWidth) / 2f;
        text.setTextSize(digitSize);
        text.setColor(scale(p.text, alpha));
        canvas.drawText(digit, left, baseline, text);
        text.setTextSize(letterSize);
        text.setColor(scale(p.subText, alpha));
        canvas.drawText(letters, left + digitWidth + gap, baseline, text);
        text.setTextAlign(Paint.Align.CENTER);
        text.clearShadowLayer();
    }

    /**
     * Draws the whole D-pad as one round key centred on (cx, cy). The flags say
     * which parts are held; diagonals light two neighbouring arrows.
     */
    void drawDpad(Canvas canvas, float cx, float cy, float radius, boolean up, boolean down,
                  boolean left, boolean right, boolean centre, boolean withCentre,
                  boolean translucent, int alpha) {
        Palette p = translucent ? glass : opaque;
        if (radius <= 0f || alpha <= 0) {
            return;
        }
        float lip = Math.max(2f, radius * 0.06f);
        float edgeWidth = Math.max(1f, radius * 0.018f);
        float centreRadius = radius * 0.36f;

        fill.setShader(null);
        fill.setColor(scale(p.lip, alpha));
        canvas.drawCircle(cx, cy + lip, radius, fill);

        float top = cy - radius;
        face.set(cx - radius, top, cx + radius, cy + radius);
        paintShader(p.face, face, alpha);
        canvas.drawCircle(cx, cy, radius, fill);
        fill.setShader(null);

        // Held directions darken (or, translucent, light up) their quarter of the ring.
        drawSector(canvas, p, cx, cy, radius, centreRadius * 1.22f, 270f, up, alpha);
        drawSector(canvas, p, cx, cy, radius, centreRadius * 1.22f, 90f, down, alpha);
        drawSector(canvas, p, cx, cy, radius, centreRadius * 1.22f, 180f, left, alpha);
        drawSector(canvas, p, cx, cy, radius, centreRadius * 1.22f, 0f, right, alpha);

        stroke.setStrokeWidth(edgeWidth);
        stroke.setColor(scale(p.edge, alpha));
        canvas.drawCircle(cx, cy, radius, stroke);

        oval.set(cx - radius + edgeWidth * 1.6f, cy - radius + edgeWidth * 1.6f,
                cx + radius - edgeWidth * 1.6f, cy + radius - edgeWidth * 1.6f);
        glintStroke(p, oval.top, radius * 0.8f, edgeWidth * 0.9f, alpha);
        canvas.drawOval(oval, stroke);
        stroke.setShader(null);

        float arrowDistance = radius * 0.69f;
        float arrowSize = radius * 0.12f;
        if (!withCentre) {
            // A plain ring: Select is a separate button.
            drawArrow(canvas, p, cx, cy - arrowDistance, 270f, arrowSize, up, alpha);
            drawArrow(canvas, p, cx, cy + arrowDistance, 90f, arrowSize, down, alpha);
            drawArrow(canvas, p, cx - arrowDistance, cy, 180f, arrowSize, left, alpha);
            drawArrow(canvas, p, cx + arrowDistance, cy, 0f, arrowSize, right, alpha);
            return;
        }

        // The groove around the centre button.
        stroke.setColor(scale(p.groove, alpha));
        stroke.setStrokeWidth(edgeWidth * 1.4f);
        canvas.drawCircle(cx, cy, centreRadius * 1.22f, stroke);

        drawArrow(canvas, p, cx, cy - arrowDistance, 270f, arrowSize, up, alpha);
        drawArrow(canvas, p, cx, cy + arrowDistance, 90f, arrowSize, down, alpha);
        drawArrow(canvas, p, cx - arrowDistance, cy, 180f, arrowSize, left, alpha);
        drawArrow(canvas, p, cx + arrowDistance, cy, 0f, arrowSize, right, alpha);

        // Centre button with its own lip.
        float centreLip = Math.max(1.5f, centreRadius * 0.12f);
        float faceY = centre ? cy + centreLip : cy;
        if (!centre) {
            fill.setColor(scale(p.lip, alpha));
            canvas.drawCircle(cx, cy + centreLip, centreRadius, fill);
        }
        face.set(cx - centreRadius, faceY - centreRadius, cx + centreRadius, faceY + centreRadius);
        paintShader(centre ? p.pressedFace : p.face, face, alpha);
        canvas.drawCircle(cx, faceY, centreRadius, fill);
        fill.setShader(null);
        stroke.setStrokeWidth(edgeWidth);
        stroke.setColor(scale(p.edge, alpha));
        canvas.drawCircle(cx, faceY, centreRadius, stroke);
        if (!centre) {
            float inset = edgeWidth * 1.6f;
            oval.set(face.left + inset, face.top + inset, face.right - inset, face.bottom - inset);
            glintStroke(p, oval.top, centreRadius * 0.8f, edgeWidth * 0.9f, alpha);
            canvas.drawOval(oval, stroke);
            stroke.setShader(null);
        }
    }

    private void drawSector(Canvas canvas, Palette p, float cx, float cy, float outer,
                            float inner, float angle, boolean held, int alpha) {
        if (!held) {
            return;
        }
        path.reset();
        oval.set(cx - outer, cy - outer, cx + outer, cy + outer);
        path.arcTo(oval, angle - 45f, 90f, true);
        oval.set(cx - inner, cy - inner, cx + inner, cy + inner);
        path.arcTo(oval, angle + 45f, -90f, false);
        path.close();
        fill.setShader(null);
        fill.setColor(scale(p.pressOverlay, alpha));
        canvas.drawPath(path, fill);
    }

    private void drawArrow(Canvas canvas, Palette p, float x, float y, float angle, float size,
                           boolean held, int alpha) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle);
        if (held) {
            canvas.translate(size * 0.15f, 0f);
        }
        path.reset();
        path.moveTo(size, 0f);
        path.lineTo(-size * 0.7f, -size);
        path.lineTo(-size * 0.7f, size);
        path.close();
        fill.setShader(null);
        if (p.textShadow != 0) {
            fill.setShadowLayer(Math.max(1.5f, size * 0.3f), 0f, size * 0.08f,
                    scale(p.textShadow, alpha));
        }
        fill.setColor(scale(p.arrow, alpha));
        canvas.drawPath(path, fill);
        fill.clearShadowLayer();
        canvas.restore();
    }

    /** Selects the fading glint on {@link #stroke}: full at {@code top}, gone {@code length} below. */
    private void glintStroke(Palette p, float top, float length, float width, int alpha) {
        shaderMatrix.setScale(1f, Math.max(1f, length));
        shaderMatrix.postTranslate(0f, top);
        p.glint.setLocalMatrix(shaderMatrix);
        stroke.setShader(p.glint);
        stroke.setColor(0xFF000000);
        stroke.setAlpha(Math.max(0, Math.min(255, alpha)));
        stroke.setStrokeWidth(width);
    }

    /** Stretches a 0..1 vertical gradient over {@code area} and selects it on {@link #fill}. */
    private void paintShader(Shader shader, RectF area, int alpha) {
        shaderMatrix.setScale(1f, Math.max(1f, area.height()));
        shaderMatrix.postTranslate(0f, area.top);
        shader.setLocalMatrix(shaderMatrix);
        fill.setShader(shader);
        fill.setColor(0xFF000000);
        fill.setAlpha(Math.max(0, Math.min(255, alpha)));
    }

    private static int scale(int color, int alpha) {
        int a = ((color >>> 24) * Math.max(0, Math.min(255, alpha))) / 255;
        return (a << 24) | (color & 0x00FFFFFF);
    }
}
