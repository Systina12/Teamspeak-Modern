package dev.aya.teamspeakmodern;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

final class PttButton {
    enum Style {
        CURRENT("current", "Current style", "当前样式"),
        MICROPHONE("microphone", "Round microphone", "圆形麦克风"),
        TEXT("text", "PTT text pill", "PTT 文字胶囊"),
        OUTLINE_RING("outline_ring", "Minimal ring", "极简圆环"),
        ROUNDED_SQUARE("rounded_square", "Rounded square", "圆角方形");

        final String key;
        private final String english;
        private final String chinese;

        Style(String key, String english, String chinese) {
            this.key = key;
            this.english = english;
            this.chinese = chinese;
        }

        static Style fromKey(String key) {
            for (Style option : values()) {
                if (option.key.equals(key)) {
                    return option;
                }
            }
            return CURRENT;
        }

        String label(boolean chineseUi) {
            return chineseUi ? chinese : english;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    PttButton() {
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    void draw(Canvas canvas, int width, int height, Style style, ThemePalette palette,
              boolean active, int alpha, Drawable currentIcon) {
        float size = Math.min(width, height) * 0.8f;
        if (size <= 0 || palette == null) {
            return;
        }
        float x = width * 0.5f;
        float y = height * 0.5f;
        boolean pill = style == Style.TEXT;
        boolean ring = style == Style.OUTLINE_RING;
        boolean squircle = style == Style.ROUNDED_SQUARE;
        float halfWidth = size * 0.5f;
        float halfHeight = pill ? size * 0.31f : halfWidth;
        float cornerRadius = squircle ? size * 0.28f : halfHeight;

        if (active) {
            float haloPad = size * 0.08f;
            color(palette.accent, Math.round(alpha * 0.26f));
            canvas.drawRoundRect(
                    x - halfWidth - haloPad, y - halfHeight - haloPad,
                    x + halfWidth + haloPad, y + halfHeight + haloPad,
                    cornerRadius + haloPad, cornerRadius + haloPad, paint);
        }

        int fill = active ? palette.accent : palette.control;
        int foreground;
        if (ring && !active) {
            foreground = palette.text;
        } else {
            foreground = active
                    ? (Color.luminance(fill) > 0.179f ? Color.BLACK : Color.WHITE)
                    : palette.text;
        }

        if (ring) {
            int ringBg = active ? palette.accent : palette.surface;
            int ringAlpha = active ? alpha : Math.round(alpha * 0.42f);
            color(ringBg, ringAlpha);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    cornerRadius, cornerRadius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, size * 0.055f));
            paint.setColor(active ? palette.accent : palette.accent);
            paint.setAlpha(alpha);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    cornerRadius, cornerRadius, paint);
        } else {
            color(fill, alpha);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    cornerRadius, cornerRadius, paint);
            if (!active) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, size * 0.025f));
                paint.setColor(palette.dialogOutline);
                paint.setAlpha(alpha);
                canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                        cornerRadius, cornerRadius, paint);
            }
        }

        if (style == Style.CURRENT && currentIcon != null) {
            int iconHalf = Math.round(Math.min(width, height) * 0.25f);
            int previousAlpha = currentIcon.getAlpha();
            currentIcon.setAlpha(alpha);
            currentIcon.setBounds(Math.round(x) - iconHalf, Math.round(y) - iconHalf,
                    Math.round(x) + iconHalf, Math.round(y) + iconHalf);
            currentIcon.draw(canvas);
            currentIcon.setAlpha(previousAlpha);
        } else if (pill) {
            color(foreground, alpha);
            paint.setTextSize(size * 0.31f);
            canvas.drawText("PTT", x, y - (paint.ascent() + paint.descent()) * 0.5f, paint);
        } else {
            microphone(canvas, x, y, size, foreground, alpha);
        }
    }

    private void microphone(Canvas canvas, float x, float y, float size, int foreground, int alpha) {
        color(foreground, alpha);
        float capsule = size * 0.085f;
        canvas.drawRoundRect(x - capsule, y - size * 0.24f, x + capsule, y + size * 0.07f,
                capsule, capsule, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(size * 0.036f);
        float cradle = size * 0.155f;
        float center = y - size * 0.035f;
        canvas.drawArc(x - cradle, center - cradle, x + cradle, center + cradle,
                0, 180, false, paint);
        canvas.drawLine(x, center + cradle, x, y + size * 0.23f, paint);
        canvas.drawLine(x - size * 0.085f, y + size * 0.23f,
                x + size * 0.085f, y + size * 0.23f, paint);
    }

    private void color(int value, int alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(value);
        paint.setAlpha(alpha);
    }

    /** Keeps the floating overlay's original intrinsic size and image-alpha feedback. */
    static final class Overlay extends Drawable {
        private final Drawable original;
        private final PttButton renderer;
        private Style style = Style.CURRENT;
        private ThemePalette palette;
        private int idleOpacity = PttSettings.DEFAULT_OPACITY;
        private boolean active;
        private int alpha = 255;

        Overlay(Drawable original, PttButton renderer) {
            this.original = original;
            this.renderer = renderer;
        }

        void configure(Style style, ThemePalette palette, int idleOpacity) {
            this.style = style;
            this.palette = palette;
            this.idleOpacity = idleOpacity;
            invalidateSelf();
        }

        boolean isActive() {
            return active;
        }

        boolean setActive(boolean active) {
            if (this.active != active) {
                this.active = active;
                invalidateSelf();
                return true;
            }
            return false;
        }

        int effectiveAlpha() {
            if (active) {
                return 255;
            }
            if (idleOpacity < PttSettings.DEFAULT_OPACITY) {
                return Math.max(1, Math.round(255f * (idleOpacity / 100f)));
            }
            return alpha;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            original.setBounds(bounds);
        }

        @Override
        public void draw(Canvas canvas) {
            int drawAlpha = effectiveAlpha();
            if (style == Style.CURRENT) {
                if (drawAlpha != alpha) {
                    original.setAlpha(drawAlpha);
                    original.draw(canvas);
                    original.setAlpha(alpha);
                } else {
                    original.draw(canvas);
                }
                return;
            }

            Rect bounds = getBounds();
            int checkpoint = canvas.save();
            canvas.translate(bounds.left, bounds.top);
            renderer.draw(canvas, bounds.width(), bounds.height(), style, palette, active, drawAlpha, null);
            canvas.restoreToCount(checkpoint);
        }

        @Override
        public int getIntrinsicWidth() {
            return original.getIntrinsicWidth();
        }

        @Override
        public int getIntrinsicHeight() {
            return original.getIntrinsicHeight();
        }

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
            original.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public int getAlpha() {
            return alpha;
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            original.setColorFilter(filter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
