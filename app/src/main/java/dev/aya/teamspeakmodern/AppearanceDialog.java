package dev.aya.teamspeakmodern;

import android.content.Context;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class AppearanceDialog extends SettingsDialog {
    private final TextView modeHeader;
    private final TextView themeHeader;
    private final Switch follow;
    private final RadioGroup modes;
    private final RadioGroup themes;

    AppearanceDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "Appearance", "界面外观");
        Appearance current = style.appearance();

        follow = new Switch(context);
        follow.setText(zh ? "跟随系统深色模式" : "Follow system dark mode");
        follow.setTextSize(16);
        follow.setMinHeight(dp(follow, 52));
        pad(follow, 8, 4);
        follow.setChecked(current.followSystem);
        panel.addView(follow);

        modeHeader = addHeading(zh ? "显示模式" : "Display mode");
        modes = new RadioGroup(context);
        panel.addView(modes);
        for (Appearance.Mode mode : Appearance.Mode.values()) {
            addOption(modes, mode.label(zh), mode == current.mode);
        }

        themeHeader = addHeading(zh ? "主题" : "Theme");
        themes = new RadioGroup(context);
        panel.addView(themes);
        for (Appearance.Theme theme : Appearance.Theme.values()) {
            addOption(themes, theme.label(zh), theme == current.theme);
        }

        follow.setOnCheckedChangeListener((button, checked) -> save());
        modes.setOnCheckedChangeListener((group, id) -> save());
        themes.setOnCheckedChangeListener((group, id) -> save());
    }

    private void save() {
        int mode = modes.indexOfChild(modes.findViewById(modes.getCheckedRadioButtonId()));
        int theme = themes.indexOfChild(themes.findViewById(themes.getCheckedRadioButtonId()));
        style.setAppearance(new Appearance(Appearance.Mode.values()[mode],
                Appearance.Theme.values()[theme], follow.isChecked()));
    }

    @Override
    void renderControls(ThemePalette p) {
        text(modeHeader, p.accent, 13, true);
        text(themeHeader, p.accent, 13, true);
        follow.setTextColor(p.text);
        follow.setThumbTintList(controlColors(p.accent, p.secondary, p.outline));
        follow.setTrackTintList(controlColors(p.control, p.card, p.outline));
        styleOptions(modes, !follow.isChecked());
        styleOptions(themes, true);
    }
}
