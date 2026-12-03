package dev.aya.teamspeakmodern;

import android.content.SharedPreferences;

final class PttSettings {
    static final int DEFAULT_SIZE = 100;
    static final int SIZE_STEP = 5;
    static final int BAR_MIN = 75;
    static final int BAR_MAX = 135;
    static final int FLOATING_MIN = 60;
    static final int FLOATING_MAX = 150;

    final PttButton.Style style;
    final int barSize;
    final int floatingSize;

    PttSettings(PttButton.Style style, int barSize, int floatingSize) {
        this.style = style;
        this.barSize = barSize;
        this.floatingSize = floatingSize;
    }

    static PttSettings from(SharedPreferences prefs) {
        return new PttSettings(
                PttButton.Style.fromKey(prefs.getString("ptt_style", PttButton.Style.CURRENT.key)),
                prefs.getInt("ptt_bar_size", DEFAULT_SIZE),
                prefs.getInt("ptt_floating_size", DEFAULT_SIZE));
    }

    void save(SharedPreferences prefs) {
        prefs.edit().putString("ptt_style", style.key).putInt("ptt_bar_size", barSize)
                .putInt("ptt_floating_size", floatingSize).apply();
    }

    static int scale(int original, int percent) {
        return Math.round(original * (percent / 100f));
    }
}
