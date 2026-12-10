package dev.aya.teamspeakmodern;

import android.content.Context;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class AudioProcessingDialog extends SettingsDialog {
    private final Switch echo;
    private final RadioGroup echoAlgorithms;
    private final RadioGroup noiseAlgorithms;
    private final TextView noiseHeading;
    private final RadioGroup levels;

    AudioProcessingDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "audio.title");
        AudioProcessing audio = style.audioProcessing();

        echo = new Switch(context);
        boolean echoAvailable = audio.echoCancellationAvailable();
        echo.setText(strings.text(echoAvailable ? "audio.echo" : "audio.echo_unavailable"));
        echo.setMinHeight(dp(echo, 48));
        echo.setChecked(echoAvailable && audio.echoCancellation());
        echo.setEnabled(echoAvailable);
        pad(echo, 8, 4);
        panel.addView(echo);
        echoAlgorithms = algorithmOptions(context,
                strings.text("audio.algorithm.speex"), strings.text("audio.algorithm.aec3"),
                audio.useWebRtcEcho(), audio::setWebRtcEcho);
        echo.setOnCheckedChangeListener((button, checked) -> audio.setEchoCancellation(checked));

        noiseHeading = addHeading(strings.text("audio.noise"));
        noiseAlgorithms = algorithmOptions(context,
                strings.text("audio.algorithm.teamspeak"), strings.text("audio.algorithm.webrtc"),
                audio.useWebRtcNoise(), audio::setWebRtcNoise);
        levels = new RadioGroup(context);
        panel.addView(levels);
        AudioProcessing.NoiseLevel selected = audio.noiseLevel();
        for (AudioProcessing.NoiseLevel option : AudioProcessing.NoiseLevel.values()) {
            RadioButton level = addOption(levels, option.label(strings), selected == option);
            level.setOnClickListener(view -> {
                audio.setNoiseLevel(option);
                styleOptions(levels, true);
            });
        }
    }

    private RadioGroup algorithmOptions(Context context, String originalName, String webrtcName,
                                        boolean useWebRtc, Consumer<Boolean> select) {
        RadioGroup group = new RadioGroup(context);
        group.setOrientation(RadioGroup.HORIZONTAL);
        panel.addView(group);
        RadioButton original = addOption(group, originalName, !useWebRtc);
        RadioButton webrtc = addOption(group, webrtcName, useWebRtc);
        original.setLayoutParams(new RadioGroup.LayoutParams(0, RadioGroup.LayoutParams.WRAP_CONTENT, 1));
        webrtc.setLayoutParams(new RadioGroup.LayoutParams(0, RadioGroup.LayoutParams.WRAP_CONTENT, 1));
        group.setOnCheckedChangeListener((options, checked) -> {
            select.accept(checked == webrtc.getId());
            refresh();
        });
        return group;
    }

    @Override
    void renderControls(ThemePalette palette) {
        text(echo, palette.text, 16, false);
        echo.setThumbTintList(controlColors(palette.accent, palette.outline, palette.outline));
        echo.setTrackTintList(controlColors(palette.control, palette.card, palette.card));
        styleOptions(echoAlgorithms, true);
        styleOptions(noiseAlgorithms, true);
        echoAlgorithms.getChildAt(0).setEnabled(SoftwareEcho.isAvailable());
        echoAlgorithms.getChildAt(1).setEnabled(WebRtcAudio.isAvailable());
        noiseAlgorithms.getChildAt(1).setEnabled(WebRtcAudio.isAvailable());
        text(noiseHeading, palette.secondary, 14, true);
        styleOptions(levels, true);
    }
}
