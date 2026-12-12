package dev.aya.teamspeakmodern;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import static de.robv.android.xposed.XposedHelpers.callMethod;

final class NetworkStrip extends TextView implements Runnable {
    private final TeamSpeakStyle style;
    private static final long POLL_MS = 3000;
    private final Runnable expire = () -> setText("");
    private Object requestedSession;
    private long requested = -1;
    private int client;

    NetworkStrip(View root, TeamSpeakStyle style) {
        super(root.getContext());
        this.style = style;
        setTextSize(13);
        setGravity(android.view.Gravity.CENTER);
        TeamSpeakStyle.pad(this, 8, 6);
        LinearLayout column = (LinearLayout) root.findViewById(Target.CHANNEL_LIST).getParent();
        column.addView(this, 0, new LinearLayout.LayoutParams(-1, -2));
        update();
    }

    void update() {
        stop();
        setTextColor(style.palette().secondary);
        setBackgroundColor(style.palette().surface);
        setVisibility(style.preferences().getBoolean("call.network", false) ? VISIBLE : GONE);
        schedule();
    }

    private boolean active() {
        return isAttachedToWindow() && isShown() && hasWindowFocus() && style.calls.session() != null;
    }

    private void stop() {
        removeCallbacks(this);
        removeCallbacks(expire);
        requestedSession = null;
        requested = -1;
        setText("");
    }

    private void schedule() {
        removeCallbacks(this);
        if (active()) post(this);
        else stop();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (style == null) return;
        if (focused) schedule();
        else stop();
    }

    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (style != null) schedule();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        update();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override public void run() {
        if (!active()) {
            stop();
            return;
        }
        Object session = style.calls.session();
        long id = (long) callMethod(session, "U");
        int user = (int) callMethod(session, "O");
        if (session != requestedSession || id != requested || user != client) stop();
        requestedSession = session;
        requested = id;
        client = user;
        if ((int) callMethod(callMethod(session, "L"), "ts3client_requestConnectionInfo", id, user, "") != 0)
            stop();
        postDelayed(this, POLL_MS);
    }

    void receive(long id, int user) {
        Object session = style.calls.session();
        if (!active() || session != requestedSession || id != requested || user != client
                || id != (long) callMethod(session, "U") || user != (int) callMethod(session, "O")) return;
        removeCallbacks(expire);
        postDelayed(expire, POLL_MS * 2);
        Object jni = callMethod(session, "L");
        long ping = (long) callMethod(jni, "ts3client_getConnectionVariableAsUInt64", id, user, 0);
        double deviation = metric(jni, 1);
        double down = metric(jni, 28);
        double up = metric(jni, 32);
        setText(String.format(Locale.ROOT, "%d ± %.1f ms     ↑ %.2f%%     ↓ %.2f%%", ping, deviation, up, down));
    }

    private double metric(Object jni, int key) {
        double value = (double) callMethod(jni, "ts3client_getConnectionVariableAsDouble", requested, client, key);
        return key == 1 ? value : value * 100;
    }
}
