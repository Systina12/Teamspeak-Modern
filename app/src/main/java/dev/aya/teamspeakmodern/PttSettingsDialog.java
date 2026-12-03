package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.shape;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class PttSettingsDialog extends SettingsDialog {
    private final LinearLayout previewCard;
    private final BarPreview barPreview;
    private final TextView barPreviewLabel;
    private final FloatingPreview floatingPreview;
    private final TextView floatingPreviewLabel;
    private final TextView previewHint;
    private final SizeSlider bar;
    private final SizeSlider floating;
    private final SizeSlider opacity;
    private final Switch haptic;
    private final TextView styleHeading;
    private final RadioGroup styles;
    private boolean syncing;

    PttSettingsDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "PTT and button sizes", "PTT 与按钮大小");
        PttSettings initial = style.pttSettings();

        previewCard = new LinearLayout(context);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        pad(previewCard, 12, 10);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(previewCard, 8);
        panel.addView(previewCard, cardParams);

        LinearLayout previewRow = new LinearLayout(context);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);
        previewCard.addView(previewRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout leftCol = new LinearLayout(context);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setGravity(Gravity.CENTER_HORIZONTAL);
        barPreview = new BarPreview(context);
        leftCol.addView(barPreview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(barPreview, 96)));
        barPreviewLabel = new TextView(context);
        barPreviewLabel.setGravity(Gravity.CENTER);
        barPreviewLabel.setText(zh ? "底栏按钮" : "Bottom bar");
        leftCol.addView(barPreviewLabel);
        previewRow.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout rightCol = new LinearLayout(context);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.CENTER_HORIZONTAL);
        floatingPreview = new FloatingPreview(context);
        rightCol.addView(floatingPreview, new LinearLayout.LayoutParams(
                dp(floatingPreview, 108), dp(floatingPreview, 108)));
        floatingPreviewLabel = new TextView(context);
        floatingPreviewLabel.setGravity(Gravity.CENTER);
        floatingPreviewLabel.setText(zh ? "悬浮 PTT" : "Floating PTT");
        rightCol.addView(floatingPreviewLabel);
        previewRow.addView(rightCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        previewHint = new TextView(context);
        previewHint.setGravity(Gravity.CENTER);
        previewHint.setText(zh ? "按住右侧 PTT 预览激活态与触觉反馈" : "Hold right PTT to test active state");
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(previewHint, 6);
        previewCard.addView(previewHint, hintParams);

        bar = new SizeSlider(context, zh ? "底栏按钮大小" : "Bottom bar button size",
                PttSettings.BAR_MIN, PttSettings.BAR_MAX, PttSettings.SIZE_STEP, initial.barSize);
        panel.addView(bar);

        floating = new SizeSlider(context, zh ? "悬浮 PTT 大小" : "Floating PTT size",
                PttSettings.FLOATING_MIN, PttSettings.FLOATING_MAX, PttSettings.SIZE_STEP,
                initial.floatingSize);
        panel.addView(floating);

        opacity = new SizeSlider(context, zh ? "悬浮静默透明度" : "Floating idle opacity",
                PttSettings.OPACITY_MIN, PttSettings.OPACITY_MAX, PttSettings.OPACITY_STEP,
                initial.idleOpacity);
        panel.addView(opacity);

        haptic = new Switch(context);
        haptic.setText(zh ? "PTT 按压触觉反馈（震动）" : "PTT press haptic feedback");
        haptic.setTextSize(15);
        haptic.setMinHeight(dp(haptic, 48));
        pad(haptic, 8, 4);
        haptic.setChecked(initial.hapticFeedback);
        panel.addView(haptic);

        styleHeading = addHeading(zh ? "PTT 按钮样式" : "PTT button style");
        styles = new RadioGroup(context);
        panel.addView(styles);
        for (PttButton.Style option : PttButton.Style.values()) {
            addOption(styles, option.label(zh), option == initial.style);
        }

        styles.setOnCheckedChangeListener((group, id) -> save());
        haptic.setOnCheckedChangeListener((button, checked) -> save());
        bar.listen();
        floating.listen();
        opacity.listen();
    }

    @Override
    boolean supportsReset() {
        return true;
    }

    @Override
    void onReset() {
        PttSettings defaults = PttSettings.defaults();
        syncing = true;
        bar.setPercent(defaults.barSize);
        floating.setPercent(defaults.floatingSize);
        opacity.setPercent(defaults.idleOpacity);
        haptic.setChecked(defaults.hapticFeedback);
        int idx = defaults.style.ordinal();
        if (idx >= 0 && idx < styles.getChildCount()) {
            styles.check(styles.getChildAt(idx).getId());
        }
        syncing = false;
        style.setPttSettings(defaults);
    }

    static String summary(Context context, PttSettings settings) {
        boolean zh = Appearance.chineseUi(context);
        String base = settings.style.label(zh) + (zh ? " · 底栏 " : " · Bar ")
                + settings.barSize + (zh ? "% · 悬浮 " : "% · Floating ") + settings.floatingSize + "%";
        if (settings.idleOpacity < PttSettings.DEFAULT_OPACITY) {
            base += (zh ? " · 透明 " : " · Opacity ") + settings.idleOpacity + "%";
        }
        return base;
    }

    private PttButton.Style currentStyle() {
        int option = styles.indexOfChild(styles.findViewById(styles.getCheckedRadioButtonId()));
        if (option < 0 || option >= PttButton.Style.values().length) {
            return style.pttSettings().style;
        }
        return PttButton.Style.values()[option];
    }

    private void save() {
        if (syncing) {
            return;
        }
        style.setPttSettings(new PttSettings(currentStyle(), bar.percent(),
                floating.percent(), opacity.percent(), haptic.isChecked()));
    }

    @Override
    void renderControls(ThemePalette p) {
        GradientDrawable cardBg = shape(previewCard, p.background, p.radius);
        cardBg.setStroke(dp(previewCard, 1), p.dialogOutline);
        previewCard.setBackground(cardBg);
        text(barPreviewLabel, p.secondary, 12, false);
        text(floatingPreviewLabel, p.secondary, 12, false);
        text(previewHint, p.secondary, 11, false);
        text(styleHeading, p.accent, 13, true);

        haptic.setTextColor(p.text);
        haptic.setThumbTintList(controlColors(p.accent, p.secondary, p.outline));
        haptic.setTrackTintList(controlColors(p.control, p.card, p.outline));

        bar.render(p);
        floating.render(p);
        opacity.render(p);
        styleOptions(styles, true);
        barPreview.invalidate();
        floatingPreview.invalidate();
    }

    private final class SizeSlider extends LinearLayout implements SeekBar.OnSeekBarChangeListener {
        private final String caption;
        private final int minimum;
        private final int step;
        private final TextView label;
        private final SeekBar slider;
        private boolean dragging;

        SizeSlider(Context context, String caption, int min, int max, int step, int current) {
            super(context);
            this.caption = caption;
            minimum = min;
            this.step = step;
            setOrientation(VERTICAL);
            pad(this, 8, 4);
            label = new TextView(context);
            addView(label);
            slider = new SeekBar(context);
            slider.setMax((max - min) / step);
            slider.setProgress((current - min) / step);
            slider.setContentDescription(caption);
            slider.setMinimumHeight(dp(slider, 44));
            addView(slider);
            updateLabel();
        }

        void listen() {
            slider.setOnSeekBarChangeListener(this);
        }

        void setPercent(int value) {
            slider.setProgress(Math.max(0, Math.min(slider.getMax(), (value - minimum) / step)));
            updateLabel();
        }

        int percent() {
            return minimum + slider.getProgress() * step;
        }

        void render(ThemePalette p) {
            text(label, p.text, 15, true);
            ColorStateList accent = ColorStateList.valueOf(p.accent);
            slider.setProgressTintList(accent);
            slider.setThumbTintList(accent);
            slider.setProgressBackgroundTintList(ColorStateList.valueOf(p.outline));
        }

        private void updateLabel() {
            label.setText(caption + "  " + percent() + "%");
        }

        @Override
        public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            updateLabel();
            barPreview.invalidate();
            floatingPreview.invalidate();
            if (fromUser && !dragging) {
                save();
            }
        }

        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
            dragging = true;
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
            dragging = false;
            save();
        }
    }

    private final class BarPreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BarPreview(Context context) {
            super(context);
            setContentDescription(zh ? "底栏按钮大小预览" : "Bottom bar button size preview");
        }

        @Override
        protected void onDraw(Canvas canvas) {
            ThemePalette p = style.palette();
            float baseDiameter = dp(this, 32);
            float diameter = PttSettings.scale(Math.round(baseDiameter), bar.percent());
            float radius = Math.min(diameter * 0.5f, Math.min(getHeight() * 0.38f, getWidth() * 0.21f));
            float gap = dp(this, 10);
            float cy = getHeight() * 0.5f;
            float leftX = getWidth() * 0.5f - radius - gap * 0.5f;
            float rightX = getWidth() * 0.5f + radius + gap * 0.5f;

            drawBarCircle(canvas, leftX, cy, radius, p, true);
            drawBarCircle(canvas, rightX, cy, radius, p, false);
        }

        private void drawBarCircle(Canvas canvas, float cx, float cy, float r,
                                   ThemePalette p, boolean micGlyph) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(p.control);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, dp(this, 1)));
            paint.setColor(p.dialogOutline);
            canvas.drawCircle(cx, cy, r, paint);

            paint.setColor(p.text);
            paint.setStrokeWidth(Math.max(2f, r * 0.14f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            if (micGlyph) {
                float w = r * 0.2f;
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(cx - w, cy - r * 0.42f, cx + w, cy + r * 0.08f, w, w, paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(cx, cy + r * 0.18f, cx, cy + r * 0.42f, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(cx - r * 0.36f, cy - r * 0.32f, cx + r * 0.36f, cy + r * 0.32f,
                        180, 180, false, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx - r * 0.34f, cy + r * 0.12f, r * 0.12f, paint);
                canvas.drawCircle(cx + r * 0.34f, cy + r * 0.12f, r * 0.12f, paint);
            }
        }
    }

    private final class FloatingPreview extends View {
        private final PttButton painter = new PttButton();
        private final Drawable currentIcon;
        private boolean wasPressed;

        FloatingPreview(Context context) {
            super(context);
            int resource = getResources().getIdentifier(
                    "ic_bright_push_to_talk_30", "drawable", Target.PACKAGE);
            currentIcon = resource == 0 ? null : context.getDrawable(resource).mutate();
            setContentDescription(zh ? "悬浮 PTT 样式预览" : "Floating PTT preview");
            setClickable(true);
            setFocusable(true);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            boolean pressed = isPressed();
            if (pressed != wasPressed) {
                wasPressed = pressed;
                if (haptic.isChecked()) {
                    TeamSpeakStyle.performPttHaptic(this, pressed);
                }
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            ThemePalette palette = style.palette();
            if (currentIcon != null) {
                currentIcon.setColorFilter(palette.glyphFilter);
            }
            int size = PttSettings.scale(dp(this, 60), floating.percent());
            int maxSize = Math.min(getWidth(), getHeight());
            size = Math.min(size, maxSize);
            int alpha = isPressed() ? 255 : Math.max(1, Math.round(255f * (opacity.percent() / 100f)));
            int checkpoint = canvas.save();
            canvas.translate((getWidth() - size) * 0.5f, (getHeight() - size) * 0.5f);
            painter.draw(canvas, size, size, currentStyle(), palette, isPressed(), alpha, currentIcon);
            canvas.restoreToCount(checkpoint);
        }
    }
}
