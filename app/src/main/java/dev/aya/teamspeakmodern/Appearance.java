package dev.aya.teamspeakmodern;

import android.content.SharedPreferences;
import android.content.res.Configuration;

import java.util.Locale;

final class Appearance {
    static final String PREFERENCES = "teamspeak_modern_appearance";
    static final int CHAT_SCALE_MIN = 85;
    static final int CHAT_SCALE_MAX = 130;
    static final int CHAT_SCALE_STEP = 5;
    static final int CHAT_SCALE_DEFAULT = 100;

    enum Mode {
        LIGHT("light"),
        DARK("dark"),
        OLED("oled");

        final String key;

        Mode(String key) {
            this.key = key;
        }

        String label(ModuleStrings strings) {
            return strings.text("appearance.mode." + key);
        }
    }

    enum Theme {
        MATERIAL_3("material3", 22),
        TEAMSPEAK_BLUE("teamspeak_blue", 16),
        GRAPHITE("graphite", 10),
        EMERALD("emerald", 18),
        ROSE("rose", 18),
        CATPPUCCIN("catppuccin", 20),
        AMBER("amber", 16);

        final String key;
        final int radius;

        Theme(String key, int radius) {
            this.key = key;
            this.radius = radius;
        }

        String label(ModuleStrings strings) {
            return strings.text("appearance.theme." + key);
        }
    }

    enum CornerStyle {
        THEME("theme", -1),
        SHARP("sharp", 8),
        STANDARD("standard", 16),
        ROUNDED("rounded", 24);

        final String key;
        final int radius;

        CornerStyle(String key, int radius) {
            this.key = key;
            this.radius = radius;
        }

        String label(ModuleStrings strings) {
            return strings.text("appearance.corner." + key);
        }
    }

    enum Density {
        COMPACT("compact", 0.86f, -1),
        STANDARD("standard", 1.0f, 0),
        COMFORTABLE("comfortable", 1.14f, 1);

        final String key;
        final float scale;
        final int textDelta;

        Density(String key, float scale, int textDelta) {
            this.key = key;
            this.scale = scale;
            this.textDelta = textDelta;
        }

        String label(ModuleStrings strings) {
            return strings.text("appearance.density." + key);
        }

        int scaleDp(int baseDp) {
            return Math.max(1, Math.round(baseDp * scale));
        }
    }

    enum BubbleStyle {
        MODERN("modern"),
        ROUNDED("rounded"),
        FLAT("flat");

        final String key;

        BubbleStyle(String key) {
            this.key = key;
        }

        String label(ModuleStrings strings) {
            return strings.text("appearance.bubble." + key);
        }
    }

    final Mode mode;
    final Theme theme;
    final boolean followSystem;
    final boolean oledWhenDark;
    final boolean oledBorders;
    final int customAccent;
    final CornerStyle cornerStyle;
    final Density density;
    final BubbleStyle bubbleStyle;
    final int chatTextScale;

    Appearance(Mode mode, Theme theme, boolean followSystem) {
        this(mode, theme, followSystem, false, true, 0,
                CornerStyle.THEME, Density.STANDARD, BubbleStyle.MODERN, CHAT_SCALE_DEFAULT);
    }

    Appearance(Mode mode, Theme theme, boolean followSystem, boolean oledWhenDark,
               boolean oledBorders, int customAccent, CornerStyle cornerStyle,
               Density density, BubbleStyle bubbleStyle, int chatTextScale) {
        this.mode = mode;
        this.theme = theme;
        this.followSystem = followSystem;
        this.oledWhenDark = oledWhenDark;
        this.oledBorders = oledBorders;
        this.customAccent = customAccent == 0 ? 0 : (0xff000000 | (customAccent & 0x00ffffff));
        this.cornerStyle = cornerStyle;
        this.density = density;
        this.bubbleStyle = bubbleStyle;
        this.chatTextScale = clampChatScale(chatTextScale);
    }

    static Appearance defaults() {
        return new Appearance(Mode.DARK, Theme.MATERIAL_3, false, false, true, 0,
                CornerStyle.THEME, Density.STANDARD, BubbleStyle.MODERN, CHAT_SCALE_DEFAULT);
    }

    Mode effectiveMode(Configuration configuration) {
        if (!followSystem) {
            return mode;
        }
        boolean night = (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (!night) {
            return Mode.LIGHT;
        }
        return oledWhenDark ? Mode.OLED : Mode.DARK;
    }

    int effectiveRadius() {
        return cornerStyle.radius >= 0 ? cornerStyle.radius : theme.radius;
    }

    static int clampChatScale(int scale) {
        int clamped = Math.max(CHAT_SCALE_MIN, Math.min(CHAT_SCALE_MAX, scale));
        int offset = clamped - CHAT_SCALE_MIN;
        return CHAT_SCALE_MIN + Math.round(offset / (float) CHAT_SCALE_STEP) * CHAT_SCALE_STEP;
    }

    static int parseHexColor(String raw) {
        if (raw == null) {
            return 0;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.length() != 6) {
            return 0;
        }
        for (int i = 0; i < 6; i++) {
            char c = trimmed.charAt(i);
            boolean hex = (c >= '0' && c <= '9')
                    || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F');
            if (!hex) {
                return 0;
            }
        }
        return 0xff000000 | Integer.parseInt(trimmed, 16);
    }

    static String formatHexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0x00ffffff);
    }

    static Appearance from(SharedPreferences preferences) {
        Mode mode = findMode(preferences.getString("mode", Mode.DARK.key));
        Theme theme = findTheme(preferences.getString("theme", Theme.MATERIAL_3.key));
        boolean followSystem = preferences.getBoolean("follow_system", false);
        boolean oledWhenDark = preferences.getBoolean("oled_when_dark", false);
        boolean oledBorders = preferences.getBoolean("oled_borders", true);
        int customAccent = preferences.getInt("custom_accent", 0);
        CornerStyle cornerStyle = findCornerStyle(
                preferences.getString("corner_style", CornerStyle.THEME.key));
        Density density = findDensity(preferences.getString("density", Density.STANDARD.key));
        BubbleStyle bubbleStyle = findBubbleStyle(
                preferences.getString("bubble_style", BubbleStyle.MODERN.key));
        int chatTextScale = preferences.getInt("chat_text_scale", CHAT_SCALE_DEFAULT);
        return new Appearance(mode, theme, followSystem, oledWhenDark, oledBorders,
                customAccent, cornerStyle, density, bubbleStyle, chatTextScale);
    }

    void save(SharedPreferences preferences) {
        preferences.edit()
                .putString("mode", mode.key)
                .putString("theme", theme.key)
                .putBoolean("follow_system", followSystem)
                .putBoolean("oled_when_dark", oledWhenDark)
                .putBoolean("oled_borders", oledBorders)
                .putInt("custom_accent", customAccent)
                .putString("corner_style", cornerStyle.key)
                .putString("density", density.key)
                .putString("bubble_style", bubbleStyle.key)
                .putInt("chat_text_scale", chatTextScale)
                .apply();
    }

    String summary(Configuration configuration, ModuleStrings strings) {
        String effective = effectiveMode(configuration).label(strings);
        String modeSummary = followSystem ? strings.text("appearance.summary_system", effective) : effective;
        String accentSuffix = customAccent != 0
                ? " · " + formatHexColor(customAccent) : "";
        return theme.label(strings) + " · " + modeSummary + accentSuffix;
    }

    private static Mode findMode(String key) {
        for (Mode option : Mode.values()) {
            if (option.key.equals(key)) {
                return option;
            }
        }
        return Mode.DARK;
    }

    private static Theme findTheme(String key) {
        for (Theme option : Theme.values()) {
            if (option.key.equals(key)) {
                return option;
            }
        }
        return Theme.MATERIAL_3;
    }

    private static CornerStyle findCornerStyle(String key) {
        for (CornerStyle option : CornerStyle.values()) {
            if (option.key.equals(key)) {
                return option;
            }
        }
        return CornerStyle.THEME;
    }

    private static Density findDensity(String key) {
        for (Density option : Density.values()) {
            if (option.key.equals(key)) {
                return option;
            }
        }
        return Density.STANDARD;
    }

    private static BubbleStyle findBubbleStyle(String key) {
        for (BubbleStyle option : BubbleStyle.values()) {
            if (option.key.equals(key)) {
                return option;
            }
        }
        return BubbleStyle.MODERN;
    }
}
