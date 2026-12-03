package dev.aya.teamspeakmodern;

import android.content.Context;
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
        GRAPHITE("graphite", "Graphite", "石墨", 10),
        EMERALD("emerald", "Emerald", "翡翠绿", 18),
        ROSE("rose", "Rose", "玫瑰绯", 18),
        CATPPUCCIN("catppuccin", "Catppuccin", "柔雾紫", 20),
        AMBER("amber", "Amber", "琥珀金", 16);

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

    enum CornerStyle {
        THEME("theme", "Theme", "跟随主题", -1),
        SHARP("sharp", "Sharp", "方正", 8),
        STANDARD("standard", "Standard", "标准", 16),
        ROUNDED("rounded", "Rounded", "圆润", 24);

        final String key;
        final String english;
        final String chinese;
        final int radius;

        CornerStyle(String key, String english, String chinese, int radius) {
            this.key = key;
            this.english = english;
            this.chinese = chinese;
            this.radius = radius;
        }

        String label(boolean chineseUi) {
            return chineseUi ? chinese : english;
        }
    }

    enum Density {
        COMPACT("compact", "Compact", "紧凑", 0.86f, -1),
        STANDARD("standard", "Standard", "标准", 1.0f, 0),
        COMFORTABLE("comfortable", "Comfortable", "舒适", 1.14f, 1);

        final String key;
        final String english;
        final String chinese;
        final float scale;
        final int textDelta;

        Density(String key, String english, String chinese, float scale, int textDelta) {
            this.key = key;
            this.english = english;
            this.chinese = chinese;
            this.scale = scale;
            this.textDelta = textDelta;
        }

        String label(boolean chineseUi) {
            return chineseUi ? chinese : english;
        }

        int scaleDp(int baseDp) {
            return Math.max(1, Math.round(baseDp * scale));
        }
    }

    enum BubbleStyle {
        MODERN("modern", "Chat bubbles", "对话气泡"),
        ROUNDED("rounded", "Uniform", "统一圆角"),
        FLAT("flat", "Outlined", "极简描边");

        final String key;
        final String english;
        final String chinese;

        BubbleStyle(String key, String english, String chinese) {
            this.key = key;
            this.english = english;
            this.chinese = chinese;
        }

        String label(boolean chineseUi) {
            return chineseUi ? chinese : english;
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

    String summary(Context context) {
        Configuration configuration = context.getResources().getConfiguration();
        boolean chineseUi = chineseUi(context);
        String effective = effectiveMode(configuration).label(chineseUi);
        String system = followSystem ? (chineseUi ? "跟随系统 · " : "System · ") : "";
        String accentSuffix = customAccent != 0
                ? " · " + formatHexColor(customAccent) : "";
        return theme.label(chineseUi) + " · " + system + effective + accentSuffix;
    }

    static boolean chineseUi(Context context) {
        return "zh".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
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
