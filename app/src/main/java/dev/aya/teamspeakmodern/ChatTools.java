package dev.aya.teamspeakmodern;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import static de.robv.android.xposed.XposedHelpers.*;

final class ChatTools {
    private static final String DRAFT = "modern.draft";
    private static final String SENT = "modern.pending";

    static void install(ClassLoader loader) {
        findAndHookMethod("r4.e", loader, "r0", "r4.a", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object chat = p.args[0];
                if (chat == null) return;
                List<?> history = (List<?>) callMethod(chat, "e");
                int count = history.size();
                int unread = count - (int) callMethod(chat, "g");
                TextView badge = (TextView) getObjectField(p.thisObject, "d0");
                badge.setText(unread > 0 ? String.valueOf(unread) : "");
                if (count == 0) return;
                Object last = history.get(count - 1);
                if (last == null) return;
                TextView preview = (TextView) getObjectField(p.thisObject, "c0");
                preview.setSingleLine(true);
                preview.setEllipsize(TextUtils.TruncateAt.END);
                String sender = (String) callMethod(last, "b");
                String text = String.valueOf(callMethod(last, "a")).replace('\n', ' ');
                preview.setText(preview.getText() + "  ·  "
                        + (TextUtils.isEmpty(sender) ? "" : sender + "  ") + text);
            }
        });
        findAndHookMethod("r4.u", loader, "k3", LayoutInflater.class, ViewGroup.class,
                Bundle.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                draft(p.thisObject, true);
            }
        });
        findAndHookMethod("r4.u", loader, "m1", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                draft(p.thisObject, false);
            }
        });
        findAndHookMethod("r4.u", loader, "H3", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                EditText editor = (EditText) getObjectField(p.thisObject, "n1");
                if (editor.length() > 0)
                    setAdditionalInstanceField(p.thisObject, SENT, editor.getText().toString());
            }
        });
        findAndHookMethod("r4.u", loader, "onServerError", Target.PACKAGE + ".jni.events.ServerError",
                new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object window = p.thisObject;
                Object error = p.args[0];
                Object chat = getObjectField(window, "l1");
                if (chat == null || getAdditionalInstanceField(window, SENT) == null
                        || !callMethod(window, "w3").equals(callMethod(error, "getServerConnectionHandlerID"))) return;
                String code = (String) callMethod(error, "getReturnCode");
                Object kind = callMethod(chat, "b");
                if ("SERVER".equals(kind)) {
                    if (!"Send Message to Server".equals(code)) return;
                } else if ("CHANNEL".equals(kind)) {
                    if (!"Send Message to Channel".equals(code)) return;
                } else {
                    Object contact = callMethod(chat, "i");
                    if (contact == null) return;
                    boolean terminal = getBooleanField(window, "v1");
                    if (!("Send Message to Client " + callMethod(contact, "s")).equals(code)
                            && !(terminal && "returncodeRequestClientid".equals(code))) return;
                    // The host retries a stale private client ID on its own.
                    if (!terminal && "invalid clientID".equals(callMethod(error, "getErrorMessage"))) return;
                }
                String sent = (String) removeAdditionalInstanceField(window, SENT);
                EditText input = (EditText) getObjectField(window, "n1");
                if ((int) callMethod(error, "getError") != 0 && sent != null && input != null)
                    input.post(() -> restore(input, sent));
            }
        });
    }

    private static void draft(Object window, boolean reading) {
        Object chat = getObjectField(window, "l1");
        EditText input = (EditText) getObjectField(window, "n1");
        if (chat == null || input == null) return;
        String key = DRAFT;
        if ("CHANNEL".equals(callMethod(chat, "b"))) {
            Object session = callMethod(window, "v3");
            if (session == null) return;
            key += "." + callMethod(session, "I");
        }
        if (reading) restore(input, (String) getAdditionalInstanceField(chat, key));
        else if (input.length() == 0) removeAdditionalInstanceField(chat, key);
        else setAdditionalInstanceField(chat, key, input.getText().toString());
    }

    private static void restore(EditText input, String text) {
        if (input.length() == 0 && !TextUtils.isEmpty(text)) {
            input.setText(text);
            input.setSelection(input.length());
        }
    }

    static void bind(View bubble, Object message, TeamSpeakStyle style) {
        TextView body = bubble.findViewById(Target.MESSAGE_TEXT);
        if (body == null) return;
        View.OnLongClickListener actions = v -> {
            Context context = v.getContext();
            String text = body.getText().toString();
            String name = (String) callMethod(message, "b");
            String[] choices = {style.strings().text("chat_copy"), style.strings().text("chat_quote")};
            new AlertDialog.Builder(context).setItems(choices, (dialog, which) -> {
                if (which == 0) {
                    ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
                    clipboard.setPrimaryClip(ClipData.newPlainText("TeamSpeak", text));
                } else {
                    EditText input = (EditText) style.visibleChild(Target.CHAT, Target.CHAT_INPUT);
                    if (input == null) return;
                    String author = TextUtils.isEmpty(name) ? "" : name + "  ";
                    input.getText().insert(0, "> " + author + text.replace("\n", "\n> ") + "\n");
                    input.setSelection(input.length());
                    input.requestFocus();
                }
            }).show();
            return true;
        };
        bubble.setOnLongClickListener(actions);
        body.setOnLongClickListener(actions);
    }
}
