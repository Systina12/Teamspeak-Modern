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
    private final Switch profiles, gain, compressor, limiter;
    private boolean syncing;
    private final AudioProcessing audio;
    private final RadioGroup echoAlgorithms;
    private final RadioGroup noiseAlgorithms;
    private final TextView noiseHeading;
    private final RadioGroup levels;
    private final TextView playbackNoiseHeading;
    private final RadioGroup playbackLevels;

    AudioProcessingDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "audio.title");
        audio = style.audioProcessing();
        profiles = toggle("route_profiles", "profiles", audio.profiles());
        gain = toggle("agc2", "agc2", audio.option("agc2"));
        gain.setEnabled(WebRtcAudio.isAvailable());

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
        echo.setOnCheckedChangeListener((button, checked) -> { if (!syncing) audio.setEchoCancellation(checked); });

        noiseHeading = addHeading(strings.text("audio.noise"));
        noiseAlgorithms = algorithmOptions(context,
                strings.text("audio.algorithm.teamspeak"), strings.text("audio.algorithm.webrtc"),
                audio.useWebRtcNoise(), audio::setWebRtcNoise);
        levels = levelOptions(context, audio.noiseLevel(), audio::setNoiseLevel);

        playbackNoiseHeading = addHeading(strings.text("audio.playback_noise"));
        playbackLevels = levelOptions(context, audio.playbackNoiseLevel(), audio::setPlaybackNoiseLevel);
        compressor = toggle("compress", "compress", audio.option("compress"));
        limiter = toggle("limit", "limit", audio.option("limit"));
        audio.onProfileChange = this::syncProfile;
        window().getDecorView().addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(android.view.View v) {}
            public void onViewDetachedFromWindow(android.view.View v) { audio.onProfileChange = null; }
        });
        syncProfile();
    }

    private RadioGroup levelOptions(Context context, AudioProcessing.NoiseLevel selected,
                                    Consumer<AudioProcessing.NoiseLevel> select) {
        RadioGroup group = new RadioGroup(context);
        panel.addView(group);
        for (AudioProcessing.NoiseLevel option : AudioProcessing.NoiseLevel.values()) {
            RadioButton level = addOption(group, option.label(strings), selected == option);
            level.setOnClickListener(view -> {
                select.accept(option);
                styleOptions(group, true);
            });
        }
        return group;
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
            if (syncing) return;
            select.accept(checked == webrtc.getId());
            refresh();
        });
        return group;
    }

    @Override
    void renderControls(ThemePalette palette) {
        for (Switch toggle : new Switch[]{profiles, gain, compressor, limiter}) {
            text(toggle, palette.text, 15, false);
            toggle.setThumbTintList(controlColors(palette.accent, palette.outline, palette.outline));
            toggle.setTrackTintList(controlColors(palette.control, palette.card, palette.card));
        }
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
        text(playbackNoiseHeading, palette.secondary, 14, true);
        styleOptions(playbackLevels, WebRtcAudio.isAvailable());
    }

    @Override boolean supportsReset() { return true; }

    @Override void onReset() {
        gain.setChecked(false);
        compressor.setChecked(false);
        limiter.setChecked(false);
        echo.setChecked(false);
        echoAlgorithms.check(echoAlgorithms.getChildAt(SoftwareEcho.isAvailable() ? 0 : 1).getId());
        noiseAlgorithms.check(noiseAlgorithms.getChildAt(0).getId());
        levels.getChildAt(AudioProcessing.NoiseLevel.MODERATE.ordinal()).performClick();
        playbackLevels.getChildAt(0).performClick();
        refresh();
    }

    private Switch toggle(String key, String label, boolean enabled) {
        Switch toggle = new Switch(panel.getContext());
        toggle.setText(strings.text("audio." + label));
        toggle.setMinHeight(dp(toggle, 48));
        toggle.setChecked(enabled);
        pad(toggle, 8, 4);
        toggle.setOnCheckedChangeListener((v, checked) -> {
            if (!syncing) audio.change(key, checked);
        });
        panel.addView(toggle);
        return toggle;
    }

    private void syncProfile() {
        syncing = true;
        profiles.setText(strings.text("audio.profiles") + (audio.profiles()
                ? " · " + strings.text("audio." + audio.route()) : ""));
        gain.setChecked(audio.option("agc2"));
        compressor.setChecked(audio.option("compress"));
        limiter.setChecked(audio.option("limit"));
        echo.setChecked(audio.echoCancellationAvailable() && audio.echoCancellation());
        echoAlgorithms.check(echoAlgorithms.getChildAt(audio.useWebRtcEcho() ? 1 : 0).getId());
        noiseAlgorithms.check(noiseAlgorithms.getChildAt(audio.useWebRtcNoise() ? 1 : 0).getId());
        levels.check(levels.getChildAt(audio.noiseLevel().ordinal()).getId());
        playbackLevels.check(playbackLevels.getChildAt(audio.playbackNoiseLevel().ordinal()).getId());
        syncing = false;
        refresh();
    }
}
