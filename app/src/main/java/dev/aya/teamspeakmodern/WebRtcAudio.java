package dev.aya.teamspeakmodern;

import de.robv.android.xposed.XposedBridge;

/** One AudioProcessing session for the selected WebRTC effects. */
final class WebRtcAudio {
    private static final boolean AVAILABLE = load();

    private long session;
    private int captureRate;
    private int renderRate;
    private boolean echoEnabled;
    private boolean gainEnabled;
    private int noiseLevel = -1;

    static boolean isAvailable() {
        return AVAILABLE;
    }

    private static boolean load() {
        try {
            System.loadLibrary("teamspeakmodern_webrtc");
            return true;
        } catch (UnsatisfiedLinkError error) {
            XposedBridge.log("TeamSpeak Modern: WebRTC audio is unavailable: " + error);
            return false;
        }
    }

    void open(int captureRate, int renderRate) {
        close();
        this.captureRate = captureRate;
        this.renderRate = renderRate;
    }

    void close() {
        destroySession();
        captureRate = 0;
        renderRate = 0;
    }

    void configure(boolean echo, int level) {
        configure(echo, level, false);
    }

    boolean hasGain() { return session != 0 && gainEnabled; }

    void configure(boolean echo, int level, boolean gain) {
        if (!AVAILABLE || captureRate == 0 || renderRate == 0) {
            return;
        }
        if ((!echo && !gain && level < 0) || echo != echoEnabled || gain != gainEnabled) {
            destroySession();
        }
        if (!echo && !gain && level < 0) {
            return;
        }
        if (session == 0) {
            session = nativeCreate(captureRate, renderRate, echo, level, gain);
        } else if (level != noiseLevel) {
            nativeNoiseLevel(session, level);
        }
        echoEnabled = echo;
        gainEnabled = gain;
        noiseLevel = level;
    }

    boolean hasEcho() {
        return session != 0 && echoEnabled;
    }

    boolean hasNoise() {
        return session != 0 && noiseLevel >= 0;
    }

    void render(short[] pcm) {
        if (hasEcho()) {
            nativeRender(session, pcm, System.nanoTime());
        }
    }

    void capture(short[] pcm, int count) {
        if (session != 0) {
            nativeCapture(session, pcm, count, System.nanoTime());
        }
    }

    private void destroySession() {
        if (session != 0) {
            nativeDestroy(session);
            session = 0;
        }
        echoEnabled = false;
        gainEnabled = false;
        noiseLevel = -1;
    }

    private static native long nativeCreate(int captureRate, int renderRate, boolean echo, int noiseLevel, boolean gain);
    private static native void nativeDestroy(long session);
    private static native void nativeNoiseLevel(long session, int level);
    private static native void nativeRender(long session, short[] pcm, long timestamp);
    private static native void nativeCapture(long session, short[] pcm, int count, long timestamp);
}
