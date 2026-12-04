package dev.aya.teamspeakmodern;

import de.robv.android.xposed.XposedBridge;

/** SpeexDSP operates on the mono capture and render streams of TeamSpeak's custom device. */
final class SoftwareEcho {
    private static final boolean AVAILABLE = load();

    private int captureRate;
    private int renderRate;
    private long session;

    static boolean isAvailable() {
        return AVAILABLE;
    }

    private static boolean load() {
        try {
            System.loadLibrary("teamspeakmodern_echo");
            return true;
        } catch (UnsatisfiedLinkError error) {
            XposedBridge.log("TeamSpeak Modern: software echo cancellation unavailable: " + error);
            return false;
        }
    }

    synchronized void open(int captureRate, int renderRate, boolean enabled) {
        close();
        this.captureRate = captureRate;
        this.renderRate = renderRate;
        setEnabled(enabled);
    }

    synchronized void close() {
        setEnabled(false);
        captureRate = 0;
        renderRate = 0;
    }

    synchronized void setEnabled(boolean enabled) {
        if (enabled && AVAILABLE && session == 0 && captureRate > 0 && renderRate > 0) {
            session = nativeCreate(captureRate, renderRate);
        } else if (!enabled && session != 0) {
            nativeDestroy(session);
            session = 0;
        }
    }

    synchronized void render(short[] pcm) {
        if (session != 0) {
            nativeRender(session, pcm, System.nanoTime());
        }
    }

    synchronized void capture(short[] pcm, int count) {
        if (session != 0) {
            nativeCapture(session, pcm, count, System.nanoTime());
        }
    }

    synchronized boolean startMeasurement() {
        if (session == 0) {
            return false;
        }
        nativeStartMeasurement(session);
        return true;
    }

    synchronized long[] finishMeasurement() {
        return session == 0 ? null : nativeFinishMeasurement(session);
    }

    private static native long nativeCreate(int captureRate, int renderRate);
    private static native void nativeDestroy(long session);
    private static native void nativeRender(long session, short[] pcm, long timestamp);
    private static native void nativeCapture(long session, short[] pcm, int count, long timestamp);
    private static native void nativeStartMeasurement(long session);
    private static native long[] nativeFinishMeasurement(long session);
}
