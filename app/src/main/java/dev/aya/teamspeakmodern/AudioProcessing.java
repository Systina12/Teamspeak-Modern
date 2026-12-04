package dev.aya.teamspeakmodern;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

final class AudioProcessing {
    private static final String ECHO = "echo_canceling";
    private static final String NOISE = "denoiser_level";

    enum NoiseLevel {
        OFF(-1, "Off", "关闭"),
        LOW(0, "Low", "低"),
        MODERATE(1, "Moderate", "中"),
        HIGH(2, "High", "高"),
        VERY_HIGH(3, "Very high", "极高");

        final int nativeLevel;
        final String english;
        final String chinese;

        NoiseLevel(int nativeLevel, String english, String chinese) {
            this.nativeLevel = nativeLevel;
            this.english = english;
            this.chinese = chinese;
        }

        String label(boolean zh) {
            return zh ? chinese : english;
        }
    }

    private final SharedPreferences prefs;
    private final Map<Long, Object> captureDevices = new HashMap<>();
    private final Set<Long> playbackDevices = new HashSet<>();

    AudioProcessing(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    boolean echoCancellation() {
        return prefs.getBoolean(ECHO, false);
    }

    NoiseLevel noiseLevel() {
        int level = prefs.getInt(NOISE, NoiseLevel.MODERATE.nativeLevel);
        for (NoiseLevel option : NoiseLevel.values()) {
            if (option.nativeLevel == level) {
                return option;
            }
        }
        return NoiseLevel.MODERATE;
    }

    synchronized void setEchoCancellation(boolean enabled) {
        prefs.edit().putBoolean(ECHO, enabled).apply();
        for (long connection : playbackDevices) {
            Object jni = captureDevices.get(connection);
            if (jni != null) {
                configure(jni, connection, ECHO, Boolean.toString(enabled));
            }
        }
    }

    synchronized void setNoiseLevel(NoiseLevel level) {
        prefs.edit().putInt(NOISE, level.nativeLevel).apply();
        for (Map.Entry<Long, Object> capture : captureDevices.entrySet()) {
            configureNoise(capture.getValue(), capture.getKey(), level);
        }
    }

    void install(ClassLoader loader) {
        Class<?> jni = XposedHelpers.findClass(Target.PACKAGE + ".jni.Ts3Jni", loader);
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
        XposedHelpers.findAndHookMethod(jni, "ts3client_openPlaybackDevice",
                long.class, String.class, String.class, deviceChanged);
        XposedHelpers.findAndHookMethod(jni, "ts3client_closeCaptureDevice", long.class, deviceChanged);
        XposedHelpers.findAndHookMethod(jni, "ts3client_closePlaybackDevice", long.class, deviceChanged);
        XposedHelpers.findAndHookMethod(jni, "ts3client_destroyServerConnectionHandler",
                long.class, deviceChanged);
    }

    private synchronized void onDeviceChanged(String operation, long connection, Object jni) {
        switch (operation) {
            case "ts3client_openCaptureDevice":
                captureDevices.put(connection, jni);
                configureNoise(jni, connection, noiseLevel());
                if (playbackDevices.contains(connection)) {
                    configure(jni, connection, ECHO, Boolean.toString(echoCancellation()));
                }
                break;
            case "ts3client_openPlaybackDevice":
                playbackDevices.add(connection);
                // Echo cancellation needs both the capture device and its playback reference.
                if (captureDevices.containsKey(connection)) {
                    configure(jni, connection, ECHO, Boolean.toString(echoCancellation()));
                }
                break;
            case "ts3client_closeCaptureDevice":
                captureDevices.remove(connection);
                break;
            case "ts3client_closePlaybackDevice":
                playbackDevices.remove(connection);
                break;
            case "ts3client_destroyServerConnectionHandler":
                captureDevices.remove(connection);
                playbackDevices.remove(connection);
                break;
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
}
