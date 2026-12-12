package dev.aya.teamspeakmodern;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import static de.robv.android.xposed.XposedHelpers.callMethod;

final class NetworkStrip extends TextView implements Runnable {
    private final TeamSpeakStyle style;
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
        removeCallbacks(this);
        setTextColor(style.palette().secondary);
        setBackgroundColor(style.palette().surface);
        setVisibility(style.preferences().getBoolean("call.network", false) ? VISIBLE : GONE);
        if (isAttachedToWindow() && getVisibility() == VISIBLE) post(this);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        update();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(this);
        super.onDetachedFromWindow();
    }

    @Override public void run() {
        Object session = style.calls.session();
        if (session != null && isShown() && hasWindowFocus()) {
            requested = (long) callMethod(session, "U");
            client = (int) callMethod(session, "O");
            callMethod(callMethod(session, "L"), "ts3client_requestConnectionInfo", requested, client, "");
        }
        postDelayed(this, 3000);
    }

    void receive(long id, int user) {
        Object session = style.calls.session();
        if (getVisibility() != VISIBLE || session == null || id != requested || user != client
                || id != (long) callMethod(session, "U")) return;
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
