package dev.aya.teamspeakmodern;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

final class SettingsBackup {
    private static final int EXPORT = 0x5450, IMPORT = 0x5451;
    private static final String FORMAT = "TeamSpeakModern.v1";

    static boolean pick(Context context, ModuleStrings strings, boolean export) {
        while (context instanceof ContextWrapper && !(context instanceof Activity))
            context = ((ContextWrapper) context).getBaseContext();
        if (!(context instanceof Activity)) return false;
        Intent picker = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
        if (export) picker.putExtra(Intent.EXTRA_TITLE, "TeamSpeakModern.json");
        try {
            ((Activity) context).startActivityForResult(picker, export ? EXPORT : IMPORT);
            return true;
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, strings.text("backup.failed"), Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    static void install(ClassLoader loader, TeamSpeakStyle style) {
        XposedHelpers.findAndHookMethod(Target.ACTIVITY, loader, "onActivityResult", int.class,
                int.class, Intent.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                int request = (int) p.args[0];
                if ((request != EXPORT && request != IMPORT) || (int) p.args[1] != Activity.RESULT_OK) return;
                Intent result = (Intent) p.args[2];
                if (result == null || result.getData() == null) return;
                Activity activity = (Activity) p.thisObject;
                Uri uri = result.getData();
                new Thread(() -> {
                    try {
                        if (request == EXPORT) {
                            JSONObject file = new JSONObject().put(FORMAT, new JSONObject(style.preferences().getAll()));
                            try (OutputStream out = activity.getContentResolver().openOutputStream(uri, "wt")) {
                                if (out == null) throw new IOException();
                                out.write(file.toString(2).getBytes(StandardCharsets.UTF_8));
                            }
                        } else {
                            restore(activity, style.preferences(), uri);
                        }
                        activity.runOnUiThread(() -> {
                            if (request == IMPORT) style.reloadPreferences();
                            toast(activity, style, request == IMPORT ? "backup.restored" : "backup.saved");
                        });
                    } catch (IOException | JSONException | RuntimeException e) {
                        activity.runOnUiThread(() -> toast(activity, style, "backup.failed"));
                    }
                }, "TeamSpeakModern-settings").start();
            }
        });
    }

    private static void restore(Context context, SharedPreferences preferences, Uri uri)
            throws IOException, JSONException {
        StringBuilder data = new StringBuilder();
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            char[] buffer = new char[4096];
            int count;
            while ((count = reader.read(buffer)) != -1) data.append(buffer, 0, count);
        }
        restore(preferences, data.toString());
    }

    // v1 contains only settings explicitly saved by that installation. Merge,
    // so an older or partial backup cannot delete newer profiles and favorites.
    static void restore(SharedPreferences preferences, String json) throws JSONException, IOException {
        JSONTokener input = new JSONTokener(json);
        JSONObject settings = new JSONObject(input).getJSONObject(FORMAT);
        if (input.nextClean() != 0) throw new JSONException("Trailing backup data");
        SharedPreferences.Editor edit = preferences.edit();
        boolean changed = false;
        for (Iterator<String> it = settings.keys(); it.hasNext();) {
            String key = it.next();
            Object value = settings.get(key);
            String field = key;
            if (key.matches("(speaker|earpiece|wired|bluetooth)\\..+")) {
                field = key.substring(key.indexOf('.') + 1);
                if (!isAudio(field)) continue;
            }
            switch (field) {
                case "mode": case "theme": case "corner_style": case "density":
                case "bubble_style": case "ptt_style":
                    if (!(value instanceof String) || !validSelection(field, (String) value))
                        throw new JSONException("Invalid option: " + key);
                    edit.putString(key, (String) value);
                    break;
                case "custom_accent": case "chat_text_scale": case "ptt_bar_size":
                case "ptt_floating_size": case "ptt_idle_opacity":
                case "denoiser_level": case "playback_denoiser_level":
                    if (!(value instanceof Integer) || !validNumber(field, (int) value))
                        throw new JSONException("Invalid number: " + key);
                    edit.putInt(key, (int) value);
                    break;
                default:
                    if (!isAudio(field) && !isFlag(key)) continue;
                    if (!(value instanceof Boolean)) throw new JSONException("Invalid flag: " + key);
                    edit.putBoolean(key, (boolean) value);
            }
            changed = true;
        }
        if (!changed) throw new JSONException("No supported settings");
        if (!edit.commit()) throw new IOException("Settings not saved");
    }

    private static boolean isAudio(String field) {
        switch (field) {
            case "denoiser_level": case "playback_denoiser_level": case "software_echo_cancellation":
            case "webrtc_echo": case "webrtc_noise": case "agc2": case "compress": case "limit":
                return true;
            default: return false;
        }
    }

    private static boolean isFlag(String key) {
        switch (key) {
            case "follow_system": case "oled_when_dark": case "oled_borders":
            case "ptt_haptic_feedback": case "lock_overlay": case "route_profiles":
            case "call.actions": case "call.network": case "call.speakers":
            case "sound.arrival": case "sound.moves": case "sound.other": case "sound.private":
            case "sound.public": case "sound.sent": case "sound.mute": case "sound.click":
            case "sound.poke": case "sound.connection": case "sound.permissions": return true;
            default: return key.matches("favorite\\..+\\.[1-9][0-9]*");
        }
    }

    private static boolean validSelection(String field, String value) {
        switch (field) {
            case "mode": return Appearance.findMode(value).key.equals(value);
            case "theme": return Appearance.findTheme(value).key.equals(value);
            case "corner_style": return Appearance.findCornerStyle(value).key.equals(value);
            case "density": return Appearance.findDensity(value).key.equals(value);
            case "bubble_style": return Appearance.findBubbleStyle(value).key.equals(value);
            default: return PttButton.Style.fromKey(value).key.equals(value);
        }
    }

    private static boolean validNumber(String field, int value) {
        switch (field) {
            case "custom_accent": return true;
            case "chat_text_scale": return Appearance.clampChatScale(value) == value;
            case "ptt_bar_size": return value >= PttSettings.BAR_MIN && value <= PttSettings.BAR_MAX;
            case "ptt_floating_size": return value >= PttSettings.FLOATING_MIN && value <= PttSettings.FLOATING_MAX;
            case "ptt_idle_opacity": return value >= PttSettings.OPACITY_MIN && value <= PttSettings.OPACITY_MAX;
            default: return value >= -1 && value <= 3;
        }
    }

    private static void toast(Context context, TeamSpeakStyle style, String key) {
        Toast.makeText(context, style.strings().text(key), Toast.LENGTH_SHORT).show();
    }
}
