package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

final class ExtrasDialog extends SettingsDialog {
    private final List<Button> transfers = new ArrayList<>();
    private final List<Switch> switches = new ArrayList<>();
    private final List<TextView> headings = new ArrayList<>();

    ExtrasDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "extras.title");
        option("call.actions", true);
        option("call.speakers", false);
        option("call.network", false);
        section("sound.title");
        option("sound.arrival", true);
        option("sound.moves", true);
        option("sound.other", true);
        option("sound.private", true);
        option("sound.public", true);
        option("sound.sent", true);
        option("sound.mute", true);
        option("sound.click", true);
        option("sound.poke", true);
        option("sound.connection", true);
        option("sound.permissions", true);
        section("backup.title");
        transfer(context, true);
        transfer(context, false);
    }

    private void transfer(Context context, boolean export) {
        Button button = new Button(context);
        button.setAllCaps(false);
        button.setText(strings.text(export ? "backup.export" : "backup.import"));
        button.setOnClickListener(v -> {
            if (SettingsBackup.pick(context, style.strings(), export)) dismiss();
        });
        transfers.add(button);
        panel.addView(button);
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
            if (key.equals("call.network")) style.updateStrips();
            if (key.startsWith("call.")) style.calls.refresh();
        });
        switches.add(toggle);
        panel.addView(toggle);
    }

    @Override void renderControls(ThemePalette p) {
        for (Button button : transfers) {
            button.setBackgroundTintList(null);
            button.setBackground(style.ripple(button, p.control, p.radius));
            button.setTextColor(p.text);
        }
        for (TextView heading : headings) TeamSpeakStyle.text(heading, p.accent, 14, true);
        for (Switch toggle : switches) {
            TeamSpeakStyle.text(toggle, p.text, 16, false);
            toggle.setThumbTintList(controlColors(p.accent, p.secondary, p.outline));
            toggle.setTrackTintList(controlColors(p.control, p.card, p.card));
        }
    }
}
