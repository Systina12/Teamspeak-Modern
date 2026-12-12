package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

final class ExtrasDialog extends SettingsDialog {
    private final List<Switch> switches = new ArrayList<>();
    private final List<TextView> headings = new ArrayList<>();

    ExtrasDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "extras.title");
        option("call.actions", true);
        option("call.speakers", false);
    }

    private void section(String key) {
        headings.add(addHeading(strings.text(key)));
    }

    private void option(String key, boolean initial) {
        Context context = panel.getContext();
        Switch toggle = new Switch(context);
        toggle.setText(strings.text(key));
        toggle.setMinHeight(TeamSpeakStyle.dp(toggle, 48));
        toggle.setChecked(style.preferences().getBoolean(key, initial));
        toggle.setOnCheckedChangeListener((v, enabled) -> {
            style.preferences().edit().putBoolean(key, enabled).apply();
            if (enabled && key.equals("call.speakers") && !Settings.canDrawOverlays(context))
                context.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + Target.PACKAGE)));
            style.calls.refresh();
        });
        switches.add(toggle);
        panel.addView(toggle);
    }

    @Override void renderControls(ThemePalette p) {
        for (TextView heading : headings) TeamSpeakStyle.text(heading, p.accent, 14, true);
        for (Switch toggle : switches) {
            TeamSpeakStyle.text(toggle, p.text, 16, false);
            toggle.setThumbTintList(controlColors(p.accent, p.secondary, p.outline));
            toggle.setTrackTintList(controlColors(p.control, p.card, p.card));
        }
    }
}
