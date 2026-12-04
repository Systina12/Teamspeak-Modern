package dev.aya.teamspeakmodern;

import android.content.Context;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.Consumer;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.pad;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class AudioProcessingDialog extends SettingsDialog {
    private final Switch echo;
    private final RadioGroup echoAlgorithms;
    private final RadioGroup noiseAlgorithms;
    private final Button measure;
    private final TextView measurement;
    private final TextView noiseHeading;
    private final RadioGroup levels;
    private boolean measuring;

    AudioProcessingDialog(Context context, TeamSpeakStyle style) {
        super(context, style, "Audio processing", "音频处理");
        AudioProcessing audio = style.audioProcessing();

        echo = new Switch(context);
        boolean echoAvailable = audio.echoCancellationAvailable();
        echo.setText(echoAvailable
                ? (zh ? "回声消除" : "Echo cancellation")
                : (zh ? "回声消除不可用" : "Echo cancellation unavailable"));
        echo.setMinHeight(dp(echo, 48));
        echo.setChecked(echoAvailable && audio.echoCancellation());
        echo.setEnabled(echoAvailable);
        pad(echo, 8, 4);
        panel.addView(echo);
        echoAlgorithms = algorithmOptions(context, "SpeexDSP", "WebRTC AEC3",
                audio.useWebRtcEcho(), audio::setWebRtcEcho);
        measure = new Button(context);
        measure.setAllCaps(false);
        measure.setText(zh ? "测量回声" : "Measure echo");
        measure.setEnabled(echo.isChecked());
        panel.addView(measure);

        measurement = new TextView(context);
        pad(measurement, 8, 4);
        measurement.setVisibility(TextView.GONE);
        panel.addView(measurement);
        measure.setOnClickListener(view -> measureEcho(audio));
        echo.setOnCheckedChangeListener((button, checked) -> {
            audio.setEchoCancellation(checked);
            measure.setEnabled(checked && !measuring);
        });

        noiseHeading = addHeading(zh ? "降噪" : "Noise suppression");
        noiseAlgorithms = algorithmOptions(context, "TeamSpeak", "WebRTC",
                audio.useWebRtcNoise(), audio::setWebRtcNoise);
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

    private void measureEcho(AudioProcessing audio) {
        measurement.setVisibility(TextView.VISIBLE);
        if (!audio.startEchoMeasurement()) {
            measurement.setText(zh ? "回声消除尚未收到音频会话，请先进入频道。"
                    : "No active echo processing. Join a channel first.");
            return;
        }
        measuring = true;
        measure.setEnabled(false);
        measurement.setText(zh ? "测量 8 秒。请让对方说话，你保持安静。"
                : "Measuring for 8 seconds. Ask the other person to speak while you stay quiet.");
        panel.postDelayed(() -> {
            long[] result = audio.finishEchoMeasurement();
            measuring = false;
            measure.setEnabled(echo.isChecked());
            if (result == null) {
                measurement.setText(zh ? "录音会话已改变，请重新测量。"
                        : "Audio session changed. Measure again.");
                return;
            }
            String delay = result[5] < 0 ? "—" : result[5] + " ms";
            String change = result[3] == 0 ? "—" : String.format(Locale.ROOT, "%+.1f dB",
                    10 * Math.log10((double) Math.max(1, result[4]) / result[3]));
            measurement.setText(String.format(Locale.ROOT, zh
                            ? "播放 %d · 录音 %d · 已处理 %d\n回声延迟 %s · 麦克风电平变化 %s"
                            : "Playback %d · Capture %d · Processed %d\nEcho delay %s · Mic level change %s",
                    result[0], result[1], result[2], delay, change));
        }, 8000);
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
        measure.setBackgroundTintList(null);
        measure.setBackground(style.ripple(measure, palette.control, palette.radius));
        measure.setTextColor(controlColors(palette.text, palette.text, palette.secondary));
        text(measurement, palette.secondary, 13, false);
        text(noiseHeading, palette.secondary, 14, true);
        styleOptions(levels, true);
    }
}
