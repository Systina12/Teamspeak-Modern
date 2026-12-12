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
            String line;
            while ((line = reader.readLine()) != null) data.append(line);
        }
        JSONObject settings = new JSONObject(data.toString()).getJSONObject(FORMAT);
        SharedPreferences.Editor edit = preferences.edit().clear();
        for (Iterator<String> it = settings.keys(); it.hasNext();) {
            String key = it.next();
            String field = key.substring(key.lastIndexOf('.') + 1);
            if (key.startsWith("favorite.")) edit.putBoolean(key, settings.getBoolean(key));
            else switch (field) {
                case "mode": case "theme": case "corner_style": case "density":
                case "bubble_style": case "ptt_style":
                    edit.putString(key, settings.getString(key));
                    break;
                case "custom_accent": case "chat_text_scale": case "ptt_bar_size":
                case "ptt_floating_size": case "ptt_idle_opacity":
                case "denoiser_level": case "playback_denoiser_level":
                    edit.putInt(key, settings.getInt(key));
                    break;
                default:
                    edit.putBoolean(key, settings.getBoolean(key));
            }
        }
        edit.apply();
    }

    private static void toast(Context context, TeamSpeakStyle style, String key) {
        Toast.makeText(context, style.strings().text(key), Toast.LENGTH_SHORT).show();
    }
}
