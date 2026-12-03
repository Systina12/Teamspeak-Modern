package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.shape;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class AppearanceDialog extends SettingsDialog {
    private static final int[] ACCENT_PRESETS = {
            0,          // Theme default
            0xff3b82f6, // Sky blue
            0xff10b981, // Emerald
            0xff8b5cf6, // Violet
            0xffec4899, // Pink
            0xfff59e0b, // Amber
            0xffef4444, // Red
            0xff06b6d4  // Cyan
    };

    private final LivePreview preview;
    private final Switch follow;
    private final Switch oledWhenDark;
    private final Switch oledBorders;
    private final TextView modeHeader;
    private final RadioGroup modes;
    private final TextView themeHeader;
    private final RadioGroup themes;
    private final TextView accentHeader;
    private final LinearLayout accentSwatches;
    private final EditText hexInput;
    private final Button hexApply;
    private final TextView cornerHeader;
    private final ChipRow cornerRow;
    private final TextView densityHeader;
    private final ChipRow densityRow;
    private final TextView bubbleHeader;
    private final ChipRow bubbleRow;
    private final TextView chatScaleLabel;
    private final SeekBar chatScaleSlider;

    private int selectedCustomAccent;
    private Appearance.CornerStyle selectedCorner;
    private Appearance.Density selectedDensity;
    private Appearance.BubbleStyle selectedBubble;
    private boolean syncing;
    private boolean draggingScale;

    AppearanceDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "Appearance", "界面外观");
        Appearance current = style.appearance();
        selectedCustomAccent = current.customAccent;
        selectedCorner = current.cornerStyle;
        selectedDensity = current.density;
        selectedBubble = current.bubbleStyle;

        preview = new LivePreview(context);
        LinearLayout.LayoutParams previewSize = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewSize.bottomMargin = dp(preview, 8);
        panel.addView(preview, previewSize);

        follow = makeSwitch(context, zh ? "跟随系统深色模式" : "Follow system dark mode",
                current.followSystem);
        panel.addView(follow);

        oledWhenDark = makeSwitch(context,
                zh ? "系统深色时使用 OLED 纯黑" : "Use OLED black in dark mode",
                current.oledWhenDark);
        panel.addView(oledWhenDark);

        modeHeader = addHeading(zh ? "显示模式" : "Display mode");
        modes = new RadioGroup(context);
        panel.addView(modes);
        for (Appearance.Mode mode : Appearance.Mode.values()) {
            addOption(modes, mode.label(zh), mode == current.mode);
        }

        oledBorders = makeSwitch(context,
                zh ? "OLED 卡片与区域描边" : "OLED card and bar borders",
                current.oledBorders);
        panel.addView(oledBorders);

        themeHeader = addHeading(zh ? "主题" : "Theme");
        themes = new RadioGroup(context);
        panel.addView(themes);
        for (Appearance.Theme theme : Appearance.Theme.values()) {
            addOption(themes, theme.label(zh), theme == current.theme);
        }

        accentHeader = addHeading(zh ? "自定义强调色" : "Custom accent color");
        accentSwatches = new LinearLayout(context);
        accentSwatches.setOrientation(LinearLayout.HORIZONTAL);
        accentSwatches.setGravity(Gravity.CENTER_VERTICAL);
        pad(accentSwatches, 4, 4);
        for (int preset : ACCENT_PRESETS) {
            AccentDot dot = new AccentDot(context, preset);
            LinearLayout.LayoutParams dotSize = new LinearLayout.LayoutParams(0, dp(dot, 36), 1);
            dotSize.setMarginEnd(dp(dot, 4));
            dot.setOnClickListener(view -> {
                selectedCustomAccent = preset;
                syncHexText();
                save();
            });
            accentSwatches.addView(dot, dotSize);
        }
        panel.addView(accentSwatches);

        LinearLayout hexRow = new LinearLayout(context);
        hexRow.setOrientation(LinearLayout.HORIZONTAL);
        hexRow.setGravity(Gravity.CENTER_VERTICAL);
        pad(hexRow, 6, 4);
        hexInput = new EditText(context);
        hexInput.setSingleLine(true);
        hexInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hexInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hexInput.setHint(zh ? "Hex 色值，如 #3B82F6（留空跟随主题）" : "Hex color, e.g. #3B82F6");
        hexInput.setTextSize(14);
        hexInput.setMinHeight(dp(hexInput, 44));
        pad(hexInput, 12, 6);
        syncHexText();
        hexRow.addView(hexInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        hexApply = new Button(context);
        hexApply.setText(zh ? "应用" : "Apply");
        hexApply.setAllCaps(false);
        pad(hexApply, 14, 0);
        LinearLayout.LayoutParams applySize = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(hexApply, 44));
        applySize.setMarginStart(dp(hexApply, 8));
        hexApply.setOnClickListener(view -> applyHexInput());
        hexRow.addView(hexApply, applySize);
        panel.addView(hexRow);

        cornerHeader = addHeading(zh ? "圆角风格" : "Corner radius");
        cornerRow = new ChipRow(context);
        for (Appearance.CornerStyle option : Appearance.CornerStyle.values()) {
            cornerRow.addChip(option.label(zh), () -> {
                selectedCorner = option;
                save();
            });
        }
        panel.addView(cornerRow);

        densityHeader = addHeading(zh ? "界面紧凑度" : "Interface density");
        densityRow = new ChipRow(context);
        for (Appearance.Density option : Appearance.Density.values()) {
            densityRow.addChip(option.label(zh), () -> {
                selectedDensity = option;
                save();
            });
        }
        panel.addView(densityRow);

        bubbleHeader = addHeading(zh ? "聊天气泡样式" : "Chat bubble style");
        bubbleRow = new ChipRow(context);
        for (Appearance.BubbleStyle option : Appearance.BubbleStyle.values()) {
            bubbleRow.addChip(option.label(zh), () -> {
                selectedBubble = option;
                save();
            });
        }
        panel.addView(bubbleRow);

        chatScaleLabel = new TextView(context);
        pad(chatScaleLabel, 8, 10);
        panel.addView(chatScaleLabel);
        chatScaleSlider = new SeekBar(context);
        chatScaleSlider.setMax((Appearance.CHAT_SCALE_MAX - Appearance.CHAT_SCALE_MIN)
                / Appearance.CHAT_SCALE_STEP);
        chatScaleSlider.setProgress((current.chatTextScale - Appearance.CHAT_SCALE_MIN)
                / Appearance.CHAT_SCALE_STEP);
        chatScaleSlider.setMinimumHeight(dp(chatScaleSlider, 44));
        pad(chatScaleSlider, 8, 0);
        panel.addView(chatScaleSlider);
        updateChatScaleLabel();

        setFooterNote("TeamSpeak Modern " + TeamSpeakModule.VERSION_NAME);

        follow.setOnCheckedChangeListener((button, checked) -> save());
        oledWhenDark.setOnCheckedChangeListener((button, checked) -> save());
        oledBorders.setOnCheckedChangeListener((button, checked) -> save());
        modes.setOnCheckedChangeListener((group, id) -> save());
        themes.setOnCheckedChangeListener((group, id) -> save());
        chatScaleSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateChatScaleLabel();
                preview.update(style.palette(), buildSelection());
                if (fromUser && !draggingScale) {
                    save();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                draggingScale = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                draggingScale = false;
                save();
            }
        });
    }

    @Override
    boolean supportsReset() {
        return true;
    }

    @Override
    void onReset() {
        Appearance defaults = Appearance.defaults();
        syncing = true;
        follow.setChecked(defaults.followSystem);
        oledWhenDark.setChecked(defaults.oledWhenDark);
        oledBorders.setChecked(defaults.oledBorders);
        checkRadioAt(modes, defaults.mode.ordinal());
        checkRadioAt(themes, defaults.theme.ordinal());
        selectedCustomAccent = defaults.customAccent;
        selectedCorner = defaults.cornerStyle;
        selectedDensity = defaults.density;
        selectedBubble = defaults.bubbleStyle;
        chatScaleSlider.setProgress((defaults.chatTextScale - Appearance.CHAT_SCALE_MIN)
                / Appearance.CHAT_SCALE_STEP);
        syncHexText();
        updateChatScaleLabel();
        syncing = false;
        style.setAppearance(defaults);
    }

    private static Switch makeSwitch(Context context, String label, boolean checked) {
        Switch toggle = new Switch(context);
        toggle.setText(label);
        toggle.setTextSize(15);
        toggle.setMinHeight(dp(toggle, 48));
        pad(toggle, 8, 4);
        toggle.setChecked(checked);
        return toggle;
    }

    private static void checkRadioAt(RadioGroup group, int index) {
        if (index >= 0 && index < group.getChildCount()) {
            group.check(group.getChildAt(index).getId());
        }
    }

    private void syncHexText() {
        hexInput.setError(null);
        hexInput.setText(selectedCustomAccent == 0 ? "" : Appearance.formatHexColor(selectedCustomAccent));
    }

    private void applyHexInput() {
        String raw = hexInput.getText().toString().trim();
        if (raw.isEmpty()) {
            selectedCustomAccent = 0;
            hexInput.setError(null);
            save();
            return;
        }
        int parsed = Appearance.parseHexColor(raw);
        if (parsed == 0) {
            hexInput.setError(zh ? "请输入 6 位十六进制颜色，如 #3B82F6" : "Enter 6-digit hex, e.g. #3B82F6");
            return;
        }
        hexInput.setError(null);
        selectedCustomAccent = parsed;
        hexInput.setText(Appearance.formatHexColor(parsed));
        save();
    }

    private int chatScalePercent() {
        return Appearance.CHAT_SCALE_MIN + chatScaleSlider.getProgress() * Appearance.CHAT_SCALE_STEP;
    }

    private void updateChatScaleLabel() {
        chatScaleLabel.setText((zh ? "聊天消息字号  " : "Chat text size  ") + chatScalePercent() + "%");
    }

    private Appearance buildSelection() {
        int modeIndex = modes.indexOfChild(modes.findViewById(modes.getCheckedRadioButtonId()));
        int themeIndex = themes.indexOfChild(themes.findViewById(themes.getCheckedRadioButtonId()));
        Appearance fallback = style.appearance();
        Appearance.Mode mode = modeIndex >= 0 && modeIndex < Appearance.Mode.values().length
                ? Appearance.Mode.values()[modeIndex] : fallback.mode;
        Appearance.Theme theme = themeIndex >= 0 && themeIndex < Appearance.Theme.values().length
                ? Appearance.Theme.values()[themeIndex] : fallback.theme;
        return new Appearance(mode, theme, follow.isChecked(), oledWhenDark.isChecked(),
                oledBorders.isChecked(), selectedCustomAccent, selectedCorner,
                selectedDensity, selectedBubble, chatScalePercent());
    }

    private void save() {
        if (syncing) {
            return;
        }
        style.setAppearance(buildSelection());
    }

    @Override
    void renderControls(ThemePalette p) {
        Appearance current = buildSelection();
        preview.update(p, current);

        text(modeHeader, p.accent, 13, true);
        text(themeHeader, p.accent, 13, true);
        text(accentHeader, p.accent, 13, true);
        text(cornerHeader, p.accent, 13, true);
        text(densityHeader, p.accent, 13, true);
        text(bubbleHeader, p.accent, 13, true);
        text(chatScaleLabel, p.text, 15, true);

        styleSwitch(follow, true, p);
        styleSwitch(oledWhenDark, follow.isChecked(), p);
        styleSwitch(oledBorders, true, p);

        styleOptions(modes, !follow.isChecked());
        styleOptions(themes, true);

        Appearance.Mode previewMode = current.effectiveMode(panel.getResources().getConfiguration());
        for (int i = 0; i < themes.getChildCount() && i < Appearance.Theme.values().length; i++) {
            RadioButton option = (RadioButton) themes.getChildAt(i);
            int[] colors = ThemePalette.previewColors(panel.getContext(),
                    Appearance.Theme.values()[i], previewMode);
            ThemeSwatches swatch = new ThemeSwatches(colors, p.outline, dp(option, 12), dp(option, 4));
            swatch.setBounds(0, 0, swatch.getIntrinsicWidth(), swatch.getIntrinsicHeight());
            option.setCompoundDrawablesRelative(null, null, swatch, null);
            option.setCompoundDrawablePadding(dp(option, 8));
        }

        for (int i = 0; i < accentSwatches.getChildCount(); i++) {
            AccentDot dot = (AccentDot) accentSwatches.getChildAt(i);
            dot.render(p, dot.preset == selectedCustomAccent);
        }

        GradientDrawable inputBg = shape(hexInput, p.card, Math.max(8, p.radius - 6));
        inputBg.setStroke(dp(hexInput, 1), p.outline);
        hexInput.setBackground(inputBg);
        hexInput.setTextColor(p.text);
        hexInput.setHintTextColor(p.secondary);
        hexApply.setBackgroundTintList(null);
        hexApply.setBackground(style.ripple(hexApply, p.control, Math.max(8, p.radius - 6)));
        hexApply.setTextColor(p.accent);

        cornerRow.render(selectedCorner.ordinal(), p);
        densityRow.render(selectedDensity.ordinal(), p);
        bubbleRow.render(selectedBubble.ordinal(), p);

        ColorStateList accentList = ColorStateList.valueOf(p.accent);
        chatScaleSlider.setProgressTintList(accentList);
        chatScaleSlider.setThumbTintList(accentList);
        chatScaleSlider.setProgressBackgroundTintList(ColorStateList.valueOf(p.outline));
    }

    private static void styleSwitch(Switch toggle, boolean enabled, ThemePalette p) {
        toggle.setEnabled(enabled);
        toggle.setTextColor(enabled ? p.text : p.outline);
        toggle.setThumbTintList(controlColors(p.accent, p.secondary, p.outline));
        toggle.setTrackTintList(controlColors(p.control, p.card, p.outline));
    }

    private final class ChipRow extends LinearLayout {
        ChipRow(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            pad(this, 4, 2);
        }

        void addChip(String label, Runnable onSelect) {
            TextView chip = new TextView(getContext());
            chip.setText(label);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(false);
            chip.setMaxLines(2);
            chip.setEllipsize(TextUtils.TruncateAt.END);
            chip.setMinHeight(dp(chip, 38));
            pad(chip, 4, 6);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(view -> onSelect.run());
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (getChildCount() > 0) {
                size.setMarginStart(dp(chip, 4));
            }
            addView(chip, size);
        }

        void render(int selectedIndex, ThemePalette p) {
            int chipRadius = Math.max(8, Math.min(20, p.radius));
            for (int i = 0; i < getChildCount(); i++) {
                TextView chip = (TextView) getChildAt(i);
                boolean selected = i == selectedIndex;
                GradientDrawable bg = shape(chip, selected ? p.control : p.card, chipRadius);
                bg.setStroke(dp(chip, 1), selected ? p.accent : p.dialogOutline);
                chip.setBackground(bg);
                text(chip, selected ? p.accent : p.secondary, 12, selected);
            }
        }
    }

    private final class AccentDot extends View {
        final int preset;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int fill;
        private int ring;
        private boolean selected;

        AccentDot(Context context, int preset) {
            super(context);
            this.preset = preset;
            setClickable(true);
            setFocusable(true);
            setContentDescription(preset == 0
                    ? (zh ? "跟随主题默认强调色" : "Theme default accent")
                    : Appearance.formatHexColor(preset));
        }

        void render(ThemePalette p, boolean selected) {
            this.selected = selected;
            this.fill = preset == 0 ? p.secondary : preset;
            this.ring = selected ? p.text : p.dialogOutline;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float radius = Math.min(getWidth(), getHeight()) * 0.32f;
            if (preset == 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(this, 2));
                paint.setColor(ring);
                canvas.drawCircle(cx, cy, radius, paint);
                canvas.drawLine(cx - radius * 0.6f, cy + radius * 0.6f,
                        cx + radius * 0.6f, cy - radius * 0.6f, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(fill);
                canvas.drawCircle(cx, cy, radius, paint);
            }
            if (selected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(this, 2));
                paint.setColor(ring);
                canvas.drawCircle(cx, cy, radius + dp(this, 3), paint);
            }
        }
    }

    private final class LivePreview extends LinearLayout {
        private final TextView channelTitle;
        private final TextView incomingBubble;
        private final TextView outgoingBubble;

        LivePreview(Context context) {
            super(context);
            setOrientation(VERTICAL);
            pad(this, 12, 10);

            channelTitle = new TextView(context);
            channelTitle.setText(zh ? "# 语音大厅 · 实时预览" : "# Voice Lobby · Preview");
            addView(channelTitle);

            incomingBubble = new TextView(context);
            incomingBubble.setText(zh ? "Alice：麦很清晰，准备开麦！" : "Alice: Mic sounds crisp!");
            LinearLayout.LayoutParams inParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            inParams.topMargin = dp(incomingBubble, 6);
            addView(incomingBubble, inParams);

            outgoingBubble = new TextView(context);
            outgoingBubble.setText(zh ? "收到，马上进频道" : "On my way!");
            LinearLayout.LayoutParams outParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            outParams.gravity = Gravity.END;
            outParams.topMargin = dp(outgoingBubble, 5);
            addView(outgoingBubble, outParams);
        }

        void update(ThemePalette p, Appearance selection) {
            GradientDrawable container = shape(this, p.background, p.radius);
            container.setStroke(dp(this, 1), p.dialogOutline);
            setBackground(container);

            text(channelTitle, p.accent, 13 + selection.density.textDelta, true);
            float msgSp = 13f * (selection.chatTextScale / 100f);
            incomingBubble.setTextColor(p.text);
            incomingBubble.setTextSize(msgSp);
            outgoingBubble.setTextColor(p.text);
            outgoingBubble.setTextSize(msgSp);

            int padH = selection.density.scaleDp(10);
            int padV = selection.density.scaleDp(6);
            pad(incomingBubble, padH, padV);
            pad(outgoingBubble, padH, padV);

            incomingBubble.setBackground(TeamSpeakStyle.messageBubble(
                    incomingBubble, p, selection.bubbleStyle, Target.INCOMING));
            outgoingBubble.setBackground(TeamSpeakStyle.messageBubble(
                    outgoingBubble, p, selection.bubbleStyle, Target.OUTGOING));
        }
    }

    private static final class ThemeSwatches extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors;
        private final int border;
        private final int diameter;
        private final int gap;

        ThemeSwatches(int[] colors, int border, int diameter, int gap) {
            this.colors = colors;
            this.border = border;
            this.diameter = diameter;
            this.gap = gap;
        }

        @Override
        public int getIntrinsicWidth() {
            return colors.length * diameter + (colors.length - 1) * gap;
        }

        @Override
        public int getIntrinsicHeight() {
            return diameter;
        }

        @Override
        public void draw(Canvas canvas) {
            float radius = diameter * 0.5f;
            float cy = getBounds().exactCenterY();
            float left = getBounds().left + radius;
            for (int i = 0; i < colors.length; i++) {
                float cx = left + i * (diameter + gap);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(colors[i]);
                canvas.drawCircle(cx, cy, radius - 1f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                paint.setColor(border);
                canvas.drawCircle(cx, cy, radius - 1f, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
