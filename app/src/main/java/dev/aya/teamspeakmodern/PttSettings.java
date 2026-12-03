package dev.aya.teamspeakmodern;

import android.content.SharedPreferences;

final class PttSettings {
    static final int DEFAULT_SIZE = 100;
    static final int SIZE_STEP = 5;
    static final int BAR_MIN = 75;
    static final int BAR_MAX = 135;
    static final int FLOATING_MIN = 60;
    static final int FLOATING_MAX = 150;
    static final int OPACITY_MIN = 30;
    static final int OPACITY_MAX = 100;
    static final int OPACITY_STEP = 5;
    static final int DEFAULT_OPACITY = 100;

    final PttButton.Style style;
    final int barSize;
    final int floatingSize;
    final int idleOpacity;
    final boolean hapticFeedback;

    PttSettings(PttButton.Style style, int barSize, int floatingSize) {
        this(style, barSize, floatingSize, DEFAULT_OPACITY, false);
    }

    PttSettings(PttButton.Style style, int barSize, int floatingSize,
                int idleOpacity, boolean hapticFeedback) {
        this.style = style == null ? PttButton.Style.CURRENT : style;
        this.barSize = clampStep(barSize, BAR_MIN, BAR_MAX, SIZE_STEP);
        this.floatingSize = clampStep(floatingSize, FLOATING_MIN, FLOATING_MAX, SIZE_STEP);
        this.idleOpacity = clampStep(idleOpacity, OPACITY_MIN, OPACITY_MAX, OPACITY_STEP);
        this.hapticFeedback = hapticFeedback;
    }

    static PttSettings defaults() {
        return new PttSettings(PttButton.Style.CURRENT, DEFAULT_SIZE, DEFAULT_SIZE,
                DEFAULT_OPACITY, false);
    }

    static PttSettings from(SharedPreferences prefs) {
        return new PttSettings(
                PttButton.Style.fromKey(prefs.getString("ptt_style", PttButton.Style.CURRENT.key)),
                prefs.getInt("ptt_bar_size", DEFAULT_SIZE),
                prefs.getInt("ptt_floating_size", DEFAULT_SIZE),
                prefs.getInt("ptt_idle_opacity", DEFAULT_OPACITY),
                prefs.getBoolean("ptt_haptic_feedback", false));
    }

    void save(SharedPreferences prefs) {
        prefs.edit()
                .putString("ptt_style", style.key)
                .putInt("ptt_bar_size", barSize)
                .putInt("ptt_floating_size", floatingSize)
                .putInt("ptt_idle_opacity", idleOpacity)
                .putBoolean("ptt_haptic_feedback", hapticFeedback)
                .apply();
    }

    static int scale(int original, int percent) {
        return Math.round(original * (percent / 100f));
    }

    static int clampStep(int value, int min, int max, int step) {
        int clamped = Math.max(min, Math.min(max, value));
        return min + Math.round((clamped - min) / (float) step) * step;
    }
}
