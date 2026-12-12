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
        CURRENT("current"),
        MICROPHONE("microphone"),
        TEXT("text"),
        OUTLINE_RING("outline_ring"),
        ROUNDED_SQUARE("rounded_square");

        final String key;

        Style(String key) {
            this.key = key;
        }

        static Style fromKey(String key) {
            for (Style option : values()) {
                if (option.key.equals(key)) {
                    return option;
                }
            }
            return CURRENT;
        }

        String label(ModuleStrings strings) {
            return strings.text("ptt.style." + key);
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
        int opacityLayer = alpha < 255 ? canvas.saveLayerAlpha(0, 0, width, height, alpha) : 0;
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
            color(palette.accent, 66);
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
            int ringAlpha = active ? 255 : 107;
            color(ringBg, ringAlpha);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    cornerRadius, cornerRadius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, size * 0.055f));
            paint.setColor(palette.accent);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    cornerRadius, cornerRadius, paint);
        } else {
            color(fill, 255);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    cornerRadius, cornerRadius, paint);
            if (!active) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, size * 0.025f));
                paint.setColor(palette.dialogOutline);
                canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                        cornerRadius, cornerRadius, paint);
            }
        }

        if (style == Style.CURRENT && currentIcon != null) {
            int iconHalf = Math.round(Math.min(width, height) * 0.25f);
            currentIcon.setBounds(Math.round(x) - iconHalf, Math.round(y) - iconHalf,
                    Math.round(x) + iconHalf, Math.round(y) + iconHalf);
            currentIcon.draw(canvas);
        } else if (pill) {
            color(foreground, 255);
            paint.setTextSize(size * 0.31f);
            canvas.drawText("PTT", x, y - (paint.ascent() + paint.descent()) * 0.5f, paint);
        } else {
            microphone(canvas, x, y, size, foreground);
        }
        if (opacityLayer != 0) {
            canvas.restoreToCount(opacityLayer);
        }
    }

    private void microphone(Canvas canvas, float x, float y, float size, int foreground) {
        color(foreground, 255);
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

        private final TeamSpeakStyle owner;
        Overlay(Drawable original, PttButton renderer, TeamSpeakStyle owner) {
            this.owner = owner;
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
            return owner.overlayPressed(active);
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
            return isActive() ? alpha : Math.round(alpha * (idleOpacity / 100f));
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            original.setBounds(bounds);
        }

        @Override
        public void draw(Canvas canvas) {
            int layer = canvas.save();
            drawButton(canvas);
            canvas.translate(getBounds().left, getBounds().top);
            owner.drawCallState(canvas, getBounds().width(), getBounds().height());
            canvas.restoreToCount(layer);
        }

        private void drawButton(Canvas canvas) {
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
            renderer.draw(canvas, bounds.width(), bounds.height(), style, palette, isActive(), drawAlpha, null);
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
