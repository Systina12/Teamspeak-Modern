package dev.aya.teamspeakmodern;

import android.content.SharedPreferences;
import android.media.AudioDeviceInfo;
import android.media.AudioRouting;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

final class AudioProcessing {
    private static final String CUSTOM_DEVICE = "AndroidLegacy";
    private static final String ECHO = "software_echo_cancellation";
    private static final String NOISE = "denoiser_level";
    private static final String PLAYBACK_NOISE = "playback_denoiser_level";
    private static final String WEBRTC_ECHO = "webrtc_echo";
    private static final String WEBRTC_NOISE = "webrtc_noise";

    enum NoiseLevel {
        OFF(-1, "off"),
        LOW(0, "low"),
        MODERATE(1, "moderate"),
        HIGH(2, "high"),
        VERY_HIGH(3, "very_high");

        final int nativeLevel;
        private final String key;

        NoiseLevel(int nativeLevel, String key) {
            this.nativeLevel = nativeLevel;
            this.key = key;
        }

        String label(ModuleStrings strings) {
            return strings.text("audio.level." + key);
        }
    }

    private final SharedPreferences prefs;
    private final Map<Long, Object> captureDevices = new HashMap<>();
    private final SoftwareEcho echo = new SoftwareEcho();
    private final WebRtcAudio webrtc = new WebRtcAudio();
    private final WebRtcAudio playbackNoise = new WebRtcAudio();
    private int playbackSamples;
    private short[] silence;
    private boolean playing;
    private final PlaybackDynamics dynamics = new PlaybackDynamics();
    private final Map<Long, Boolean> hostGain = new HashMap<>();
    private volatile String route = "speaker";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile AudioTrack track;
    private volatile boolean checkRouteOnPlayback;
    private final AudioRouting.OnRoutingChangedListener routing = device -> {
        if (device == track) routeChanged(device.getRoutedDevice());
    };
    Runnable onProfileChange;

    AudioProcessing(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    boolean echoCancellation() {
        return option(ECHO);
    }

    boolean echoCancellationAvailable() {
        return SoftwareEcho.isAvailable() || WebRtcAudio.isAvailable();
    }

    boolean useWebRtcEcho() {
        return WebRtcAudio.isAvailable()
                && (option(WEBRTC_ECHO) || !SoftwareEcho.isAvailable());
    }

    boolean useWebRtcNoise() {
        return WebRtcAudio.isAvailable() && option(WEBRTC_NOISE);
    }

    synchronized void setWebRtcEcho(boolean selected) {
        prefs.edit().putBoolean(key(WEBRTC_ECHO), selected).apply();
        updateEngines();
    }

    synchronized void setWebRtcNoise(boolean selected) {
        prefs.edit().putBoolean(key(WEBRTC_NOISE), selected).apply();
        updateEngines();
    }

    NoiseLevel noiseLevel() {
        return readNoiseLevel(NOISE, NoiseLevel.MODERATE);
    }

    NoiseLevel playbackNoiseLevel() {
        return readNoiseLevel(PLAYBACK_NOISE, NoiseLevel.OFF);
    }

    private NoiseLevel readNoiseLevel(String key, NoiseLevel fallback) {
        int level = prefs.getInt(key(key), prefs.getInt(key, fallback.nativeLevel));
        for (NoiseLevel option : NoiseLevel.values()) {
            if (option.nativeLevel == level) {
                return option;
            }
        }
        return fallback;
    }

    synchronized void setEchoCancellation(boolean enabled) {
        prefs.edit().putBoolean(key(ECHO), enabled).apply();
        updateEngines();
    }

    synchronized void setNoiseLevel(NoiseLevel level) {
        prefs.edit().putInt(key(NOISE), level.nativeLevel).apply();
        updateEngines();
    }

    synchronized void setPlaybackNoiseLevel(NoiseLevel level) {
        prefs.edit().putInt(key(PLAYBACK_NOISE), level.nativeLevel).apply();
        playbackNoise.configure(false, level.nativeLevel);
    }

    private void updateEngines() {
        boolean echoEnabled = echoCancellation();
        NoiseLevel level = noiseLevel();
        dynamics.configure(option("compress"), option("limit"));
        webrtc.configure(echoEnabled && useWebRtcEcho(), useWebRtcNoise() ? level.nativeLevel : -1, option("agc2"));
        echo.setEnabled(echoEnabled && !webrtc.hasEcho());
        NoiseLevel nativeNoise = webrtc.hasNoise() ? NoiseLevel.OFF : level;
        for (Map.Entry<Long, Object> capture : captureDevices.entrySet()) {
            configureNoise(capture.getValue(), capture.getKey(), nativeNoise);
            Boolean agc = hostGain.get(capture.getKey());
            if (agc != null) configure(capture.getValue(), capture.getKey(), "agc", agc.toString());
        }
    }

    void install(ClassLoader loader) {
        Class<?> jni = XposedHelpers.findClass(Target.PACKAGE + ".jni.Ts3Jni", loader);
        XposedHelpers.findAndHookMethod(jni, "ts3client_setPreProcessorConfigValue",
                long.class, String.class, String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (!"agc".equals(p.args[1])) return;
                synchronized (AudioProcessing.this) {
                    hostGain.put((long) p.args[0], Boolean.parseBoolean((String) p.args[2]));
                    if (webrtc.hasGain()) p.args[2] = "false";
                }
            }
        });
        XposedHelpers.findAndHookMethod("p4.v", loader, "l", int.class, int.class, int.class,
                int.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!Boolean.TRUE.equals(p.getResult())) return;
                AudioTrack next = (AudioTrack) XposedHelpers.getObjectField(p.thisObject, "i");
                if (track != null) track.removeOnRoutingChangedListener(routing);
                track = next;
                next.addOnRoutingChangedListener(routing, ui);
                // A newly prepared track may only acquire a route once playback starts.
                checkRouteOnPlayback = true;
                ui.post(() -> { if (track == next) routeChanged(next.getRoutedDevice()); });
            }
        });
        XposedHelpers.findAndHookMethod("p4.v", loader, "p", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (track != null) track.removeOnRoutingChangedListener(routing);
                track = null;
                checkRouteOnPlayback = false;
            }
        });
        XC_MethodHook deviceChanged = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (Integer.valueOf(0).equals(param.getResult())) {
                    onDeviceChanged(param.method.getName(), (long) param.args[0], param.thisObject);
                }
            }
        };
        XposedHelpers.findAndHookMethod(jni, "ts3client_openCaptureDevice",
                long.class, String.class, String.class, deviceChanged);
        XposedHelpers.findAndHookMethod(jni, "ts3client_closeCaptureDevice", long.class, deviceChanged);
        XposedHelpers.findAndHookMethod(jni, "ts3client_destroyServerConnectionHandler",
                long.class, deviceChanged);

        XposedHelpers.findAndHookMethod(jni, "ts3client_registerCustomDevice",
                String.class, String.class, int.class, int.class, int.class, int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (CUSTOM_DEVICE.equals(param.args[0]) && Integer.valueOf(0).equals(param.getResult())) {
                            openCustomDevice((int) param.args[2], (int) param.args[4]);
                        }
                    }
                });
        XposedHelpers.findAndHookMethod(jni, "ts3client_unregisterCustomDevice", String.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (CUSTOM_DEVICE.equals(param.args[0]) && Integer.valueOf(0).equals(param.getResult())) {
                            closeCustomDevice();
                        }
                    }
                });
        // The AndroidLegacy playback loop writes this PCM to AudioTrack immediately.
        XposedHelpers.findAndHookMethod(jni, "requestAudioData", String.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (CUSTOM_DEVICE.equals(param.args[0]) && !param.hasThrowable()) {
                    render((short[]) param.getResult());
                }
            }
        });
        XposedHelpers.findAndHookMethod(jni, "ts3client_processCustomCaptureData",
                String.class, short[].class, int.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (CUSTOM_DEVICE.equals(param.args[0])) {
                            capture((short[]) param.args[1], (int) param.args[2]);
                        }
                    }
                });
    }

    private synchronized void openCustomDevice(int captureRate, int renderRate) {
        echo.open(captureRate, renderRate, false);
        webrtc.open(captureRate, renderRate);
        // AudioTrack writes 20 ms of mono PCM from each AndroidLegacy playback buffer.
        playbackSamples = 2 * (renderRate / 100);
        dynamics.open(renderRate);
        silence = new short[playbackSamples];
        playing = false;
        playbackNoise.open(renderRate, renderRate);
        playbackNoise.configure(false, playbackNoiseLevel().nativeLevel);
        updateEngines();
    }

    private synchronized void closeCustomDevice() {
        playing = false;
        playbackNoise.close();
        webrtc.close();
        echo.close();
    }

    private synchronized void render(short[] pcm) {
        if (pcm != null && pcm.length > 0) {
            if (checkRouteOnPlayback) {
                checkRouteOnPlayback = false;
                AudioTrack current = track;
                ui.postDelayed(() -> {
                    if (current != null && track == current) routeChanged(current.getRoutedDevice());
                }, 50);
            }
            playing = playbackNoise.hasNoise();
            int count = Math.min(pcm.length, playbackSamples);
            if (playing) playbackNoise.capture(pcm, count);
            dynamics.process(pcm, count);
        } else {
            dynamics.reset();
            if (playing) {
                // AudioTrack stops here. Drain the overlap once, without playing the tail.
                playing = false;
                for (int i = 0; i < 2; i++) {
                    java.util.Arrays.fill(silence, (short) 0);
                    playbackNoise.capture(silence, silence.length);
                }
            }
        }
        echo.render(pcm);
        webrtc.render(pcm);
    }

    private synchronized void capture(short[] pcm, int count) {
        echo.capture(pcm, count);
        webrtc.capture(pcm, count);
    }

    private synchronized void onDeviceChanged(String operation, long connection, Object jni) {
        if (operation.equals("ts3client_openCaptureDevice")) {
            captureDevices.put(connection, jni);
            configureNoise(jni, connection, webrtc.hasNoise() ? NoiseLevel.OFF : noiseLevel());
        } else {
            if (captureDevices.remove(connection) != null && captureDevices.isEmpty()) {
                webrtc.capture(null, 0);
            }
            hostGain.remove(connection);
        }
    }

    private static void configureNoise(Object jni, long connection, NoiseLevel level) {
        if (level != NoiseLevel.OFF) {
            configure(jni, connection, NOISE, Integer.toString(level.nativeLevel));
        }
        configure(jni, connection, "denoise", Boolean.toString(level != NoiseLevel.OFF));
    }

    private static void configure(Object jni, long connection, String key, String value) {
        int error = (int) XposedHelpers.callMethod(jni,
                "ts3client_setPreProcessorConfigValue", connection, key, value);
        if (error != 0) {
            XposedBridge.log("TeamSpeak Modern: could not set " + key + " (error " + error + ")");
        }
    }

    boolean profiles() { return prefs.getBoolean("route_profiles", false); }
    String route() { return route; }
    private String key(String name) { return profiles() ? route + "." + name : name; }

    boolean option(String name) {
        return prefs.getBoolean(key(name), prefs.getBoolean(name, false));
    }

    synchronized void change(String name, boolean enabled) {
        if (name.equals("route_profiles")) {
            prefs.edit().putBoolean(name, enabled).apply();
            applyProfile();
        } else {
            prefs.edit().putBoolean(key(name), enabled).apply();
            updateEngines();
        }
    }

    private synchronized void routeChanged(AudioDeviceInfo device) {
        if (device == null) return;
        String next;
        switch (device.getType()) {
            case 7: case 8: case 23: case 26: case 27: case 30: next = "bluetooth"; break;
            case 3: case 4: case 11: case 12: case 22: next = "wired"; break;
            case 1: next = "earpiece"; break;
            default: next = "speaker";
        }
        if (next.equals(route)) return;
        route = next;
        if (profiles()) applyProfile();
    }

    synchronized void applyProfile() {
        dynamics.reset();
        updateEngines();
        playbackNoise.configure(false, playbackNoiseLevel().nativeLevel);
        ui.post(() -> {
            if (onProfileChange != null) onProfileChange.run();
        });
    }
}
