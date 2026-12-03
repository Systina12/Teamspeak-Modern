package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Build;

final class ThemePalette {
    final boolean light;
    final int radius;
    final int background;
    final int surface;
    final int card;
    final int dialog;
    final int dialogOutline;
    final int text;
    final int secondary;
    final int accent;
    final int outline;
    final int control;
    final int outgoing;
    final ColorStateList ripple;
    final ColorFilter controlFilter;
    final ColorFilter pressedFilter;
    final ColorFilter glyphFilter;

    private ThemePalette(Appearance.Mode mode, Appearance.Theme theme, int background, int surface,
                         int card, int text, int secondary, int accent, int outline) {
        light = mode == Appearance.Mode.LIGHT;
        radius = theme.radius;
        boolean oled = mode == Appearance.Mode.OLED;
        this.background = oled ? Color.BLACK : background;
        this.surface = oled ? Color.BLACK : surface;
        this.card = oled ? mix(Color.BLACK, card, 0.48f) : card;
        this.text = text;
        this.secondary = secondary;
        this.accent = accent;
        this.outline = outline;
        dialog = light ? surface : this.card;
        dialogOutline = mix(dialog, outline, 0.45f);
        control = mix(this.card, accent, light ? 0.12f : 0.17f);
        outgoing = mix(this.card, accent, light ? 0.14f : 0.22f);
        ripple = ColorStateList.valueOf((text & 0x00ffffff) | (light ? 0x20000000 : 0x30000000));
        controlFilter = new PorterDuffColorFilter(control, PorterDuff.Mode.SRC_IN);
        pressedFilter = new PorterDuffColorFilter(mix(this.card, accent, light ? 0.27f : 0.30f),
                PorterDuff.Mode.SRC_IN);
        // Preserve red mute marks and other hues on the existing bitmap controls.
        glyphFilter = light ? new ColorMatrixColorFilter(new float[]{
                0.38f, 0, 0, 0, 0,
                0, 0.38f, 0, 0, 0,
                0, 0, 0.38f, 0, 0,
                0, 0, 0, 1, 0,
        }) : null;
    }

    static ThemePalette create(Context context, Appearance.Theme theme, Appearance.Mode mode) {
        boolean light = mode == Appearance.Mode.LIGHT;
        switch (theme) {
            case TEAMSPEAK_BLUE:
                return light
                        ? new ThemePalette(mode, theme, 0xfff3f8fd, 0xffe5effa, 0xffffffff,
                                0xff102338, 0xff41586e, 0xff005c93, 0xff8094aa)
                        : new ThemePalette(mode, theme, 0xff10151e, 0xff18212e, 0xff202b3a,
                                0xfff0f4ff, 0xffadbacf, 0xffadc7ff, 0xff6e81a0);
            case GRAPHITE:
                return light
                        ? new ThemePalette(mode, theme, 0xfff5f5f5, 0xffe9e9e9, 0xffffffff,
                                0xff1b1b1b, 0xff4d4d4d, 0xff424242, 0xff818181)
                        : new ThemePalette(mode, theme, 0xff151515, 0xff202020, 0xff292929,
                                0xfff3f3f3, 0xffbdbdbd, 0xffd4d4d4, 0xff797979);
            case MATERIAL_3:
            default:
                return material(context, mode);
        }
    }

    private static ThemePalette material(Context context, Appearance.Mode mode) {
        Appearance.Theme theme = Appearance.Theme.MATERIAL_3;
        if (mode == Appearance.Mode.LIGHT) {
            int background = systemColor(context, android.R.color.system_neutral1_10, 0xfffffbfe);
            int surface = systemColor(context, android.R.color.system_neutral1_50, 0xfff3edf7);
            int card = mix(background, Color.WHITE, 0.7f);
            return new ThemePalette(mode, theme, background, surface, card,
                    systemColor(context, android.R.color.system_neutral1_900, 0xff1d1b20),
                    systemColor(context, android.R.color.system_neutral2_700, 0xff49454f),
                    systemColor(context, android.R.color.system_accent1_700, 0xff5b4496),
                    systemColor(context, android.R.color.system_neutral2_500, 0xff79747e));
        }
        return new ThemePalette(mode, theme,
                systemColor(context, android.R.color.system_neutral1_900, 0xff141218),
                systemColor(context, android.R.color.system_neutral1_800, 0xff211f26),
                systemColor(context, android.R.color.system_neutral2_800, 0xff292533),
                systemColor(context, android.R.color.system_neutral1_50, 0xffe6e1e5),
                systemColor(context, android.R.color.system_neutral2_200, 0xffcac4d0),
                systemColor(context, android.R.color.system_accent1_200, 0xffd0bcff),
                systemColor(context, android.R.color.system_neutral2_400, 0xff938f99));
    }

    private static int systemColor(Context context, int resource, int fallback) {
        return Build.VERSION.SDK_INT >= 31 ? context.getColor(resource) : fallback;
    }

    private static int mix(int from, int to, float amount) {
        float rest = 1 - amount;
        return Color.rgb(
                Math.round(Color.red(from) * rest + Color.red(to) * amount),
                Math.round(Color.green(from) * rest + Color.green(to) * amount),
                Math.round(Color.blue(from) * rest + Color.blue(to) * amount));
    }
}
