package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class PttSettingsDialog extends SettingsDialog {
    private final RadioGroup styles;
    private final SizeSlider bar;
    private final SizeSlider floating;
    private final TextView styleHeading;
    private final Preview preview;

    PttSettingsDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "PTT and button sizes", "PTT 与按钮大小");
        PttSettings initial = style.pttSettings();
        bar = new SizeSlider(context, zh ? "底栏按钮大小" : "Bottom bar button size",
                PttSettings.BAR_MIN, PttSettings.BAR_MAX, initial.barSize);
        panel.addView(bar);
        floating = new SizeSlider(context, zh ? "悬浮 PTT 大小" : "Floating PTT size",
                PttSettings.FLOATING_MIN, PttSettings.FLOATING_MAX, initial.floatingSize);
        panel.addView(floating);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(header);
        styleHeading = new TextView(context);
        styleHeading.setText(zh ? "PTT 按钮样式" : "PTT button style");
        pad(styleHeading, 8, 12);
        markHeading(styleHeading);
        header.addView(styleHeading, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        preview = new Preview(context);
        int previewSize = dp(preview, 86);
        header.addView(preview, new LinearLayout.LayoutParams(previewSize, previewSize));

        styles = new RadioGroup(context);
        panel.addView(styles);
        for (PttButton.Style option : PttButton.Style.values()) {
            addOption(styles, option.label(zh), option == initial.style);
        }
        styles.setOnCheckedChangeListener((group, id) -> save());
        bar.listen();
        floating.listen();
    }

    static String summary(Context context, PttSettings settings) {
        boolean zh = Appearance.chineseUi(context);
        return settings.style.label(zh) + (zh ? " · 底栏 " : " · Bar ")
                + settings.barSize + (zh ? "% · 悬浮 " : "% · Floating ") + settings.floatingSize + "%";
    }

    private PttButton.Style currentStyle() {
        int option = styles.indexOfChild(styles.findViewById(styles.getCheckedRadioButtonId()));
        return PttButton.Style.values()[option];
    }

    private void save() {
        style.setPttSettings(new PttSettings(currentStyle(), bar.percent(), floating.percent()));
    }

    @Override
    void renderControls(ThemePalette p) {
        text(styleHeading, p.accent, 13, true);
        bar.render(p);
        floating.render(p);
        styleOptions(styles, true);
        preview.invalidate();
    }

    private final class SizeSlider extends LinearLayout implements SeekBar.OnSeekBarChangeListener {
        private final String caption;
        private final int minimum;
        private final TextView label;
        private final SeekBar slider;
        private boolean dragging;

        SizeSlider(Context context, String caption, int min, int max, int current) {
            super(context);
            this.caption = caption;
            minimum = min;
            setOrientation(VERTICAL);
            pad(this, 8, 4);
            label = new TextView(context);
            addView(label);
            slider = new SeekBar(context);
            slider.setMax((max - min) / PttSettings.SIZE_STEP);
            slider.setProgress((current - min) / PttSettings.SIZE_STEP);
            slider.setContentDescription(caption);
            slider.setMinimumHeight(dp(slider, 48));
            addView(slider);
            updateLabel();
        }

        void listen() {
            slider.setOnSeekBarChangeListener(this);
        }

        int percent() {
            return minimum + slider.getProgress() * PttSettings.SIZE_STEP;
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
            preview.invalidate();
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

    private final class Preview extends View {
        private final PttButton painter = new PttButton();
        private final Drawable currentIcon;

        Preview(Context context) {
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
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            ThemePalette palette = style.palette();
            if (currentIcon != null) {
                currentIcon.setColorFilter(palette.glyphFilter);
            }
            int size = PttSettings.scale(dp(this, 57), floating.percent());
            int checkpoint = canvas.save();
            canvas.translate((getWidth() - size) * 0.5f, (getHeight() - size) * 0.5f);
            painter.draw(canvas, size, size, currentStyle(), palette, isPressed(), 255, currentIcon);
            canvas.restoreToCount(checkpoint);
        }
    }
}
