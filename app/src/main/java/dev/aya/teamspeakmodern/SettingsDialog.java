package dev.aya.teamspeakmodern;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Supplier;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.shape;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

abstract class SettingsDialog {
    final TeamSpeakStyle style;
    final LinearLayout panel;
    final boolean zh;
    private final Dialog dialog;
    private final TextView title;
    private final Button done;

    SettingsDialog(Context context, TeamSpeakStyle style, String english, String chinese) {
        this.style = style;
        zh = Appearance.chineseUi(context);
        dialog = new Dialog(context, android.R.style.Theme_Material_Dialog_NoActionBar);

        ScrollView scroll = new ScrollView(context);
        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        pad(panel, 20, 16);
        scroll.addView(panel);
        dialog.setContentView(scroll);

        title = addHeading(zh ? chinese : english);
        done = new Button(context);
        done.setText(zh ? "完成" : "Done");
        done.setAllCaps(false);
        pad(done, 20, 0);
        done.setOnClickListener(view -> dialog.dismiss());
    }

    final void show() {
        LinearLayout.LayoutParams buttonSize = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(done, 48));
        buttonSize.gravity = Gravity.END;
        buttonSize.topMargin = dp(done, 12);
        panel.addView(done, buttonSize);
        render();

        Window window = window();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(0.52f);
        if (Build.VERSION.SDK_INT >= 29) {
            window.getDecorView().setForceDarkAllowed(false);
        }
        style.attachSettingsDialog(this);
        dialog.show();
        int screen = panel.getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(dp(panel, 448), screen - dp(panel, 32)),
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    final Window window() {
        return dialog.getWindow();
    }

    final void refresh() {
        if (dialog.isShowing()) {
            render();
        }
    }

    private void render() {
        ThemePalette p = style.palette();
        panel.setBackground(shape(panel, p.background, p.radius + 8));
        text(title, p.text, 24, true);
        done.setBackgroundTintList(null);
        done.setBackground(style.ripple(done, p.control, p.radius));
        done.setTextColor(p.text);
        renderControls(p);
    }

    abstract void renderControls(ThemePalette palette);

    final TextView addHeading(String label) {
        TextView view = new TextView(panel.getContext());
        view.setText(label);
        pad(view, 8, 12);
        markHeading(view);
        panel.addView(view);
        return view;
    }

    static void markHeading(TextView view) {
        if (Build.VERSION.SDK_INT >= 28) {
            view.setAccessibilityHeading(true);
        }
    }

    static void addOption(RadioGroup group, String label, boolean selected) {
        RadioButton option = new RadioButton(group.getContext());
        option.setId(View.generateViewId());
        option.setText(label);
        option.setTextSize(16);
        option.setMinHeight(dp(option, 48));
        pad(option, 10, 2);
        group.addView(option, new RadioGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (selected) {
            group.check(option.getId());
        }
    }

    final void styleOptions(RadioGroup group, boolean enabled) {
        ThemePalette p = style.palette();
        for (int i = 0; i < group.getChildCount(); i++) {
            RadioButton option = (RadioButton) group.getChildAt(i);
            option.setEnabled(enabled);
            option.setTextColor(option.isChecked() && enabled ? p.accent : p.secondary);
            option.setButtonTintList(controlColors(p.accent, p.secondary, p.outline));
            option.setBackground(style.ripple(option,
                    option.isChecked() && enabled ? p.control : Color.TRANSPARENT, p.radius));
        }
    }

    static ColorStateList controlColors(int checked, int unchecked, int disabled) {
        return new ColorStateList(new int[][]{
                {-android.R.attr.state_enabled}, {android.R.attr.state_checked}, {}
        }, new int[]{disabled, checked, unchecked});
    }

    static final class Entry extends LinearLayout {
        private final TextView title;
        private final TextView summary;
        private final TextView arrow;
        private final Supplier<String> summaryText;

        Entry(Context context, String label, Supplier<String> summaryText, Runnable onOpen) {
            super(context);
            this.summaryText = summaryText;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setFocusable(true);

            LinearLayout labels = new LinearLayout(context);
            labels.setOrientation(VERTICAL);
            title = new TextView(context);
            title.setText(label);
            labels.addView(title);
            summary = new TextView(context);
            labels.addView(summary);
            addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

            arrow = new TextView(context);
            arrow.setText("›");
            arrow.setTextSize(23);
            arrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(arrow, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            setOnClickListener(view -> onOpen.run());
        }

        void update(TeamSpeakStyle style) {
            ThemePalette p = style.palette();
            setBackground(style.ripple(this, p.card, p.radius));
            pad(this, 16, 12);
            text(title, p.text, 17, true);
            text(summary, p.secondary, 13, false);
            arrow.setTextColor(p.secondary);
            summary.setText(summaryText.get());
        }
    }
}
