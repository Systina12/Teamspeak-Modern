package dev.aya.teamspeakmodern;

import android.content.Context;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class AudioProcessingDialog extends SettingsDialog {
    private final Switch echo;
    private final TextView noiseHeading;
    private final RadioGroup levels;

    AudioProcessingDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "Audio processing", "音频处理");
        AudioProcessing audio = style.audioProcessing();

        echo = new Switch(context);
        echo.setText(zh ? "回声消除" : "Echo cancellation");
        echo.setMinHeight(dp(echo, 48));
        echo.setChecked(audio.echoCancellation());
        pad(echo, 8, 4);
        panel.addView(echo);
        echo.setOnCheckedChangeListener((button, checked) -> audio.setEchoCancellation(checked));

        noiseHeading = addHeading(zh ? "降噪强度" : "Noise suppression");
        levels = new RadioGroup(context);
        panel.addView(levels);
        AudioProcessing.NoiseLevel selected = audio.noiseLevel();
        for (AudioProcessing.NoiseLevel option : AudioProcessing.NoiseLevel.values()) {
            RadioButton level = addOption(levels, option.label(zh), selected == option);
            level.setOnClickListener(view -> {
                audio.setNoiseLevel(option);
                styleOptions(levels, true);
            });
        }
    }

    @Override
    void renderControls(ThemePalette palette) {
        text(echo, palette.text, 16, false);
        echo.setThumbTintList(controlColors(palette.accent, palette.outline, palette.outline));
        echo.setTrackTintList(controlColors(palette.control, palette.card, palette.card));
        text(noiseHeading, palette.secondary, 14, true);
        styleOptions(levels, true);
    }
}
