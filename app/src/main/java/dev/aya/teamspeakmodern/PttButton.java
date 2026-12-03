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
        TEXT("text", "PTT text pill", "PTT 文字胶囊");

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
        if (size <= 0) {
            return;
        }
        float x = width * 0.5f;
        float y = height * 0.5f;
        boolean pill = style == Style.TEXT;
        float halfWidth = size * 0.5f;
        float halfHeight = pill ? size * 0.31f : halfWidth;
        int fill = active ? palette.accent : palette.control;
        int foreground = active
                ? (Color.luminance(fill) > 0.179f ? Color.BLACK : Color.WHITE)
                : palette.text;

        color(fill, alpha);
        canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                halfHeight, halfHeight, paint);

        if (style == Style.CURRENT && currentIcon != null) {
            int iconHalf = Math.round(Math.min(width, height) * 0.25f);
            currentIcon.setBounds(Math.round(x) - iconHalf, Math.round(y) - iconHalf,
                    Math.round(x) + iconHalf, Math.round(y) + iconHalf);
            currentIcon.draw(canvas);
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
        private boolean active;
        private int alpha = 255;

        Overlay(Drawable original, PttButton renderer) {
            this.original = original;
            this.renderer = renderer;
        }

        void configure(Style style, ThemePalette palette) {
            this.style = style;
            this.palette = palette;
            invalidateSelf();
        }

        void setActive(boolean active) {
            if (this.active != active) {
                this.active = active;
                invalidateSelf();
            }
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            original.setBounds(bounds);
        }

        @Override
        public void draw(Canvas canvas) {
            if (style == Style.CURRENT) {
                original.draw(canvas);
                return;
            }

            Rect bounds = getBounds();
            int checkpoint = canvas.save();
            canvas.translate(bounds.left, bounds.top);
            renderer.draw(canvas, bounds.width(), bounds.height(), style, palette, active, alpha, null);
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
