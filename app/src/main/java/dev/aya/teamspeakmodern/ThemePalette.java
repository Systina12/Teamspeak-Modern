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
    private static final float ACCENT_TEXT_CONTRAST = 4.5f;
    final boolean light;
    final boolean oled;
    final boolean oledBorders;
    final int radius;
    final int background;
    final int surface;
    final int card;
    final int dialog;
    final int dialogOutline;
    final int divider;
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

    private ThemePalette(Appearance.Mode mode, int radius, boolean oledBorders,
                         int background, int surface, int card, int text,
                         int secondary, int accent, int outline) {
        light = mode == Appearance.Mode.LIGHT;
        oled = mode == Appearance.Mode.OLED;
        this.oledBorders = oledBorders;
        this.radius = radius;
        this.background = oled ? Color.BLACK : background;
        this.surface = oled ? Color.BLACK : surface;
        this.card = oled ? mix(Color.BLACK, card, 0.48f) : card;
        this.text = text;
        this.secondary = secondary;
        this.accent = accent;
        this.outline = outline;
        dialog = light ? surface : this.card;
        dialogOutline = mix(dialog, outline, oled ? 0.55f : 0.45f);
        divider = oled ? mix(Color.BLACK, outline, 0.48f)
                : mix(this.surface, outline, light ? 0.35f : 0.30f);
        control = controlColor(this.card, accent, light);
        outgoing = outgoingColor(this.card, accent, light);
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

    static ThemePalette create(Context context, Appearance appearance, Appearance.Mode mode) {
        return create(context, appearance.theme, mode, appearance.effectiveRadius(),
                appearance.oledBorders, appearance.customAccent);
    }

    static ThemePalette create(Context context, Appearance.Theme theme, Appearance.Mode mode) {
        return create(context, theme, mode, theme.radius, true, 0);
    }

    static int[] previewColors(Context context, Appearance.Theme theme, Appearance.Mode mode) {
        ThemePalette sample = create(context, theme, mode, theme.radius, true, 0);
        return new int[]{sample.background, sample.card, sample.accent};
    }

    private static ThemePalette create(Context context, Appearance.Theme theme, Appearance.Mode mode,
                                       int radius, boolean oledBorders, int customAccent) {
        boolean light = mode == Appearance.Mode.LIGHT;
        int background;
        int surface;
        int card;
        int text;
        int secondary;
        int accent;
        int outline;

        switch (theme) {
            case TEAMSPEAK_BLUE:
                if (light) {
                    background = 0xfff3f8fd;
                    surface = 0xffe5effa;
                    card = 0xffffffff;
                    text = 0xff102338;
                    secondary = 0xff41586e;
                    accent = 0xff005c93;
                    outline = 0xff8094aa;
                } else {
                    background = 0xff10151e;
                    surface = 0xff18212e;
                    card = 0xff202b3a;
                    text = 0xfff0f4ff;
                    secondary = 0xffadbacf;
                    accent = 0xffadc7ff;
                    outline = 0xff6e81a0;
                }
                break;
            case GRAPHITE:
                if (light) {
                    background = 0xfff5f5f5;
                    surface = 0xffe9e9e9;
                    card = 0xffffffff;
                    text = 0xff1b1b1b;
                    secondary = 0xff4d4d4d;
                    accent = 0xff424242;
                    outline = 0xff818181;
                } else {
                    background = 0xff151515;
                    surface = 0xff202020;
                    card = 0xff292929;
                    text = 0xfff3f3f3;
                    secondary = 0xffbdbdbd;
                    accent = 0xffd4d4d4;
                    outline = 0xff797979;
                }
                break;
            case EMERALD:
                if (light) {
                    background = 0xfff2faf6;
                    surface = 0xffe3f3eb;
                    card = 0xffffffff;
                    text = 0xff0f281f;
                    secondary = 0xff3f6053;
                    accent = 0xff0d7a56;
                    outline = 0xff7fa192;
                } else {
                    background = 0xff0f1814;
                    surface = 0xff16241e;
                    card = 0xff1e3028;
                    text = 0xffebf8f2;
                    secondary = 0xffa7c6b8;
                    accent = 0xff6ee7b7;
                    outline = 0xff5f8173;
                }
                break;
            case ROSE:
                if (light) {
                    background = 0xfffef5f7;
                    surface = 0xfff9e6eb;
                    card = 0xffffffff;
                    text = 0xff2e131b;
                    secondary = 0xff6c4450;
                    accent = 0xffbe185d;
                    outline = 0xffab818e;
                } else {
                    background = 0xff1a1114;
                    surface = 0xff27191e;
                    card = 0xff332128;
                    text = 0xfffdf0f4;
                    secondary = 0xffd6b1bd;
                    accent = 0xfff9a8d4;
                    outline = 0xff8d6874;
                }
                break;
            case CATPPUCCIN:
                if (light) {
                    background = 0xffeff1f5;
                    surface = 0xffe6e9ef;
                    card = 0xffffffff;
                    text = 0xff4c4f69;
                    secondary = 0xff6c6f85;
                    accent = 0xff7287fd;
                    outline = 0xff9ca0b0;
                } else {
                    background = 0xff1e1e2e;
                    surface = 0xff181825;
                    card = 0xff313244;
                    text = 0xffcdd6f4;
                    secondary = 0xffa6adc8;
                    accent = 0xffb4befe;
                    outline = 0xff6c7086;
                }
                break;
            case AMBER:
                if (light) {
                    background = 0xfffef9f0;
                    surface = 0xfff8ecd8;
                    card = 0xffffffff;
                    text = 0xff2b1e0a;
                    secondary = 0xff6a5230;
                    accent = 0xffb45309;
                    outline = 0xffaa906d;
                } else {
                    background = 0xff19140d;
                    surface = 0xff241d13;
                    card = 0xff302619;
                    text = 0xfffdf5e6;
                    secondary = 0xffd4bfa0;
                    accent = 0xfffbbf24;
                    outline = 0xff887253;
                }
                break;
            case MATERIAL_3:
            default:
                if (light) {
                    background = systemColor(context, android.R.color.system_neutral1_10, 0xfffffbfe);
                    surface = systemColor(context, android.R.color.system_neutral1_50, 0xfff3edf7);
                    card = mix(background, Color.WHITE, 0.7f);
                    text = systemColor(context, android.R.color.system_neutral1_900, 0xff1d1b20);
                    secondary = systemColor(context, android.R.color.system_neutral2_700, 0xff49454f);
                    accent = systemColor(context, android.R.color.system_accent1_700, 0xff5b4496);
                    outline = systemColor(context, android.R.color.system_neutral2_500, 0xff79747e);
                } else {
                    background = systemColor(context, android.R.color.system_neutral1_900, 0xff141218);
                    surface = systemColor(context, android.R.color.system_neutral1_800, 0xff211f26);
                    card = systemColor(context, android.R.color.system_neutral2_800, 0xff292533);
                    text = systemColor(context, android.R.color.system_neutral1_50, 0xffe6e1e5);
                    secondary = systemColor(context, android.R.color.system_neutral2_200, 0xffcac4d0);
                    accent = systemColor(context, android.R.color.system_accent1_200, 0xffd0bcff);
                    outline = systemColor(context, android.R.color.system_neutral2_400, 0xff938f99);
                }
                break;
        }

        if (customAccent != 0 || light) {
            boolean oled = mode == Appearance.Mode.OLED;
            int accentCard = oled ? mix(Color.BLACK, card, 0.48f) : card;
            accent = ensureContrast(customAccent == 0 ? accent : customAccent, oled ? Color.BLACK : surface, accentCard, light);
        }
        return new ThemePalette(mode, radius, oledBorders,
                background, surface, card, text, secondary, accent, outline);
    }

    private static int ensureContrast(int accent, int surface, int card, boolean light) {
        if (accentHasContrast(accent, surface, card, light)) {
            return accent;
        }
        int target = light ? 0xff0d0d0d : 0xfff8f8f8;
        float low = 0f;
        float high = 1f;
        int best = target;
        for (int i = 0; i < 10; i++) {
            float mid = (low + high) * 0.5f;
            int candidate = mix(accent, target, mid);
            if (accentHasContrast(candidate, surface, card, light)) {
                best = candidate;
                high = mid;
            } else {
                low = mid;
            }
        }
        return best;
    }

    private static boolean accentHasContrast(int accent, int surface, int card, boolean light) {
        return contrastRatio(accent, surface) >= ACCENT_TEXT_CONTRAST
                && contrastRatio(accent, card) >= ACCENT_TEXT_CONTRAST
                && contrastRatio(accent, controlColor(card, accent, light)) >= ACCENT_TEXT_CONTRAST
                && contrastRatio(accent, outgoingColor(card, accent, light)) >= ACCENT_TEXT_CONTRAST;
    }

    private static int controlColor(int card, int accent, boolean light) {
        return mix(card, accent, light ? 0.12f : 0.17f);
    }

    private static int outgoingColor(int card, int accent, boolean light) {
        return mix(card, accent, light ? 0.14f : 0.22f);
    }

    static float contrastRatio(int colorA, int colorB) {
        float lumA = Color.luminance(colorA);
        float lumB = Color.luminance(colorB);
        float lighter = Math.max(lumA, lumB);
        float darker = Math.min(lumA, lumB);
        return (lighter + 0.05f) / (darker + 0.05f);
    }

    private static int systemColor(Context context, int resource, int fallback) {
        return Build.VERSION.SDK_INT >= 31 ? context.getColor(resource) : fallback;
    }

    static int mix(int from, int to, float amount) {
        float rest = 1 - amount;
        return Color.rgb(
                Math.round(Color.red(from) * rest + Color.red(to) * amount),
                Math.round(Color.green(from) * rest + Color.green(to) * amount),
                Math.round(Color.blue(from) * rest + Color.blue(to) * amount));
    }
}
