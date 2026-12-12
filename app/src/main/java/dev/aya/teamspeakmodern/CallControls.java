package dev.aya.teamspeakmodern;

import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.Map;
import de.robv.android.xposed.XC_MethodHook;
import static de.robv.android.xposed.XposedHelpers.*;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;

/** UI projections of the active TeamSpeak connection. All updates run on the main thread. */
final class CallControls {
    private static final String ACTION = Target.PACKAGE + ".MODERN_CALL_" + java.util.UUID.randomUUID();
    private final TeamSpeakStyle style;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<Integer, String> talking = new LinkedHashMap<>();
    private final ClassLoader loader;
    private Service service;
    private Object session;
    private long connection = -1;
    private TextView overlay;
    private Notification original;
    private boolean self;
    private final Runnable hide = () -> removeOverlay();

    CallControls(ClassLoader loader, TeamSpeakStyle style) {
        this.loader = loader;
        this.style = style;
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (session == null || intent.getLongExtra("connection", -1) != (long) callMethod(session, "U")) return;
            String action = intent.getAction();
            if ((ACTION + "leave").equals(action)) {
                callMethod(session, "Z0", true);
                callMethod(session, "s");
            } else if ((ACTION + "mic").equals(action) || (ACTION + "sound").equals(action)) {
                boolean sound = (ACTION + "sound").equals(action);
                boolean before = (boolean) callMethod(session, "n0");
                callStaticMethod(findClass("o4.a0", loader), "c",
                        newInstance(findClass(sound ? "f5.p1" : "f5.m1", loader)));
                // The playback toggle normally lives in the channel fragment.
                if (sound && before == (boolean) callMethod(session, "n0")) {
                    Object jni = callMethod(session, "L");
                    long id = (long) callMethod(session, "U");
                    callMethod(jni, "ts3client_setClientSelfVariableAsInt", id, 6, before ? 0 : 1);
                    callMethod(jni, "ts3client_flushClientSelfUpdates", id, "");
                    callMethod(session, "P0", !before);
                    callMethod(callMethod(service.getApplication(), "m"), "d", !before);
                    ((java.util.BitSet) callMethod(callMethod(session, "H"), "p")).set(1, !before);
                }
                refresh();
            }
        }
    };

    Object session() { return session; }

    void install() {
        SoundEvents.install(loader, style.preferences());
        findAndHookConstructor(Target.PACKAGE + ".jni.events.ConnectionInfo", loader,
                long.class, int.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                long id = (long) p.args[0];
                int user = (int) p.args[1];
                main.post(() -> style.onStats(id, user));
            }
        });
        Class<?> bg = findClass(Target.PACKAGE + ".ConnectionBackground", loader);
        findAndHookMethod(bg, "onCreate", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                service = (Service) p.thisObject;
                IntentFilter filter = new IntentFilter();
                for (String id : new String[]{"mic", "sound", "leave"}) filter.addAction(ACTION + id);
                if (Build.VERSION.SDK_INT >= 33) service.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
                else service.registerReceiver(receiver, filter);
            }
        });
        findAndHookMethod(bg, "onDestroy", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                clear();
                if (service != null) service.unregisterReceiver(receiver);
                service = null;
            }
        });
        event(bg, "onConnectionStatusChange", "ConnectStatusChange", e -> {
            int status = (int) callMethod(e, "getNewStatus");
            if (status == 0 && connection == (long) callMethod(e, "getServerConnectionHandlerID")) clear();
            if (status == 4) {
                long id = (long) callMethod(e, "getServerConnectionHandlerID");
                Object next = callMethod(service, "b", id);
                if (next == null) return;
                if (session != next || connection != id) {
                    session = next;
                    connection = id;
                    resetState();
                }
                refresh();
            }
        });
        event(bg, "onTalkStatusChanged", "TalkStatusChange", e -> {
            if (!matches(e)) return;
            int client = (int) callMethod(e, "getClientID");
            boolean active = (int) callMethod(e, "getStatus") == 1;
            if (client == (int) callMethod(session, "O")) {
                self = active;
                updatePtt();
            } else {
                Object user = callMethod(callMethod(session, "D"), "c", client);
                if (active && user != null) talking.put(client, (String) callMethod(user, "h"));
                else talking.remove(client);
                showSpeakers();
            }
        });
        for (String type : new String[]{"ClientMove", "ClientMoveMoved", "ClientMoveTimeout",
                "ClientKickFromChannel", "ClientKickFromServer", "ClientBanFromServer"}) {
            event(bg, "on" + type, type.equals("ClientBanFromServer") ? "rare." + type : type, e -> {
                if (!matches(e)) return;
                int id = (int) callMethod(e, "getClientID");
                if (id == (int) callMethod(session, "O")) {
                    talking.clear();
                    removeOverlay();
                    self = false;
                    refresh();
                } else if (talking.remove(id) != null) showSpeakers();
            });
        }
        Class<?> notifications = findClass("t4.r", loader);
        findAndHookMethod("w.l3", loader, "g", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (p.thisObject != getStaticObjectField(notifications, "n")) return;
                original = (Notification) p.getResult();
                if (session != null && original != null) p.setResult(decorate());
            }
        });
        XC_MethodHook sync = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (session != null) main.post(CallControls.this::refresh);
            }
        };
        findAndHookMethod("u4.w", loader, "ToggleMicMute", "f5.m1", sync);
        findAndHookMethod(Target.PACKAGE + ".s0", loader, "ToggleSoundMute", "f5.p1", sync);
        findAndHookMethod("u4.w", loader, "TogglePTT", "f5.o1", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object owner = p.thisObject;
                main.post(() -> { if (owner == session) updatePtt(); });
            }
        });
    }

    private void event(Class<?> bg, String method, String type, java.util.function.Consumer<Object> callback) {
        findAndHookMethod(bg, method, Target.PACKAGE + ".jni.events." + type, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object owner = p.thisObject;
                Object event = p.args[0];
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    if (service == owner) callback.accept(event);
                } else main.post(() -> { if (service == owner) callback.accept(event); });
            }
        });
    }

    private boolean matches(Object event) {
        return session != null && connection == (long) callMethod(event, "getServerConnectionHandlerID")
                && connection == (long) callMethod(session, "U");
    }

    private void clear() {
        session = null;
        connection = -1;
        original = null;
        resetState();
    }

    private void resetState() {
        self = false;
        talking.clear();
        removeOverlay();
        style.resetCall();
    }

    private void updatePtt() {
        boolean muted = session != null && (boolean) callMethod(session, "m0");
        boolean pressed = session != null && (boolean) callMethod(session, "r0");
        style.callState(self, muted, pressed);
    }

    void refresh() {
        updatePtt();
        showSpeakers();
        if (service != null && session != null && original != null)
            service.getSystemService(NotificationManager.class).notify(1, decorate());
    }

    private Notification decorate() {
        Notification n = original.clone();
        if (!style.preferences().getBoolean("call.actions", true)) return n;
        n.flags |= Notification.FLAG_ONLY_ALERT_ONCE;
        n.actions = new Notification.Action[]{
            action("mic", (boolean) callMethod(session, "m0") ? "unmute" : "mute"),
            action("sound", (boolean) callMethod(session, "n0") ? "listen" : "deafen"),
            action("leave", "leave")
        };
        Object channel = callMethod(callMethod(session, "A"), "k", callMethod(session, "I"));
        if (channel != null) n.extras.putCharSequence(Notification.EXTRA_TEXT,
                callMethod(session, "W") + " · " + callMethod(channel, "n"));
        return n;
    }

    private Notification.Action action(String id, String label) {
        Intent intent = new Intent(ACTION + id).setPackage(Target.PACKAGE)
                .putExtra("connection", (long) callMethod(session, "U"));
        PendingIntent command = PendingIntent.getBroadcast(service, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(original.getSmallIcon(), style.strings().text("call." + label), command).build();
    }

    private void showSpeakers() {
        main.removeCallbacks(hide);
        if (session == null || service == null || !style.preferences().getBoolean("call.speakers", false)
                || !Settings.canDrawOverlays(service)) {
            removeOverlay();
            return;
        }
        if (talking.isEmpty()) {
            if (overlay != null) main.postDelayed(hide, 350);
            return;
        }
        if (overlay == null) {
            overlay = new TextView(service);
            overlay.setTextSize(14);
            overlay.setMaxWidth(dp(overlay, 240));
            overlay.setMaxLines(2);
            overlay.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TeamSpeakStyle.pad(overlay, 14, 8);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(-2, -2,
                    Build.VERSION.SDK_INT >= 26 ? 2038 : 2002,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.x = dp(overlay, 12);
            params.y = dp(overlay, 12);
            params.alpha = 0.8f;
            service.getSystemService(WindowManager.class).addView(overlay, params);
        }
        overlay.setBackground(TeamSpeakStyle.shape(overlay, style.palette().card, 16));
        overlay.setTextColor(style.palette().accent);
        StringBuilder text = new StringBuilder("●  ");
        int count = 0;
        for (String name : talking.values()) {
            if (count == 2) break;
            if (count++ > 0) text.append("  ·  ");
            text.append(name);
        }
        if (talking.size() > 2) text.append("  +").append(talking.size() - 2);
        overlay.setText(text);
    }

    private void removeOverlay() {
        main.removeCallbacks(hide);
        if (overlay != null) {
            if (overlay.getParent() != null) service.getSystemService(WindowManager.class).removeView(overlay);
            overlay = null;
        }
    }
}
