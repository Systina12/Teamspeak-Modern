package dev.aya.teamspeakmodern;

import android.content.SharedPreferences;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

final class SoundEvents {
    static String category(String event) {
        if (event.startsWith("CLIENT_CONNECTION_")) return "arrival";
        if (event.startsWith("CLIENT_SWITCHED_") || event.startsWith("CLIENT_MOVED_"))
            return event.contains("CURRENT_CHANNEL") ? "moves" : "other";
        if (event.startsWith("CHAT_SENT_")) return "sent";
        if (event.startsWith("CHAT_RECEIVED_")) return event.endsWith("_CLIENT") ? "private" : "public";
        if (event.startsWith("SOUND_CAPTURE_") || event.startsWith("SOUND_PLAYBACK_")) return "mute";
        if (event.startsWith("SPECIAL_MIC_CLICK_")) return "click";
        if (event.equals("OTHER_RECEIVED_POKE")) return "poke";
        if (event.startsWith("CONNECTION_")) return "connection";
        if (event.contains("GROUP_") || event.contains("TALK_POWER")) return "permissions";
        return null;
    }

    static void install(ClassLoader loader, SharedPreferences prefs) {
        XposedHelpers.findAndHookMethod("p4.a0", loader, "e", Target.PACKAGE + ".jni.Enums$SoundEvents",
                "p4.y", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                String key = category(((Enum<?>) p.args[0]).name());
                if (key != null && !prefs.getBoolean("sound." + key, true)) p.setResult(null);
            }
        });
    }
}
