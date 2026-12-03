package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

final class Appearance {
    static final String PREFERENCES = "teamspeak_modern_appearance";

    enum Mode {
        LIGHT("light", "Light", "亮色"),
        DARK("dark", "Dark", "深色"),
        OLED("oled", "OLED", "OLED 纯黑");

        final String key;
        final String english;
        final String chinese;

        Mode(String key, String english, String chinese) {
            this.key = key;
            this.english = english;
            this.chinese = chinese;
        }

        String label(boolean chineseUi) {
            return chineseUi ? chinese : english;
        }
    }

    enum Theme {
        MATERIAL_3("material3", "Material 3", "Material 3", 22),
        TEAMSPEAK_BLUE("teamspeak_blue", "TeamSpeak Blue", "TeamSpeak 蓝", 16),
        GRAPHITE("graphite", "Graphite", "石墨", 10);

        final String key;
        final String english;
        final String chinese;
        final int radius;

        Theme(String key, String english, String chinese, int radius) {
            this.key = key;
            this.english = english;
            this.chinese = chinese;
            this.radius = radius;
        }

        String label(boolean chineseUi) {
            return chineseUi ? chinese : english;
        }
    }

    final Mode mode;
    final Theme theme;
    final boolean followSystem;

    Appearance(Mode mode, Theme theme, boolean followSystem) {
        this.mode = mode;
        this.theme = theme;
        this.followSystem = followSystem;
    }

    Mode effectiveMode(Configuration configuration) {
        if (!followSystem) {
            return mode;
        }
        return (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES ? Mode.DARK : Mode.LIGHT;
    }

    static Appearance from(SharedPreferences preferences) {
        String modeKey = preferences.getString("mode", Mode.DARK.key);
        String themeKey = preferences.getString("theme", Theme.MATERIAL_3.key);
        Mode mode = Mode.DARK;
        Theme theme = Theme.MATERIAL_3;
        for (Mode option : Mode.values()) {
            if (option.key.equals(modeKey)) {
                mode = option;
                break;
            }
        }
        for (Theme option : Theme.values()) {
            if (option.key.equals(themeKey)) {
                theme = option;
                break;
            }
        }
        return new Appearance(mode, theme, preferences.getBoolean("follow_system", false));
    }

    void save(SharedPreferences preferences) {
        preferences.edit().putString("mode", mode.key).putString("theme", theme.key)
                .putBoolean("follow_system", followSystem).apply();
    }

    String summary(Context context) {
        Configuration configuration = context.getResources().getConfiguration();
        boolean chineseUi = chineseUi(context);
        String effective = effectiveMode(configuration).label(chineseUi);
        String system = followSystem ? (chineseUi ? "跟随系统 · " : "System · ") : "";
        return theme.label(chineseUi) + " · " + system + effective;
    }

    static boolean chineseUi(Context context) {
        return "zh".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }
}
