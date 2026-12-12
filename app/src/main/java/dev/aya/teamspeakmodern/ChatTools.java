package dev.aya.teamspeakmodern;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import de.robv.android.xposed.XC_MethodHook;
import static de.robv.android.xposed.XposedHelpers.*;

final class ChatTools {
    private static final String EDITOR = "modern.editor", CHANNEL = "modern.channel";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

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
                Object window = p.thisObject;
                Object chat = getObjectField(window, "l1");
                EditText input = (EditText) getObjectField(window, "n1");
                if (chat == null || input == null) return;
                Editor editor = (Editor) getAdditionalInstanceField(chat, EDITOR);
                if (editor == null) {
                    editor = new Editor();
                    setAdditionalInstanceField(chat, EDITOR, editor);
                }
                // The host reuses one CHANNEL chat and one EditText across moves.
                // A saved view hierarchy has no destination and could overwrite the right draft.
                input.setSaveEnabled(false);
                setAdditionalInstanceField(window, EDITOR, editor);
                editor.attach(window, input);
                if ("CHANNEL".equals(callMethod(chat, "b"))) {
                    Object session = callMethod(window, "v3");
                    if (session != null) setAdditionalInstanceField(session, CHANNEL, new WeakReference<>(editor));
                }
            }
        });
        findAndHookMethod("u4.w", loader, "L0", long.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                WeakReference<?> ref = (WeakReference<?>) getAdditionalInstanceField(p.thisObject, CHANNEL);
                Editor editor = ref == null ? null : (Editor) ref.get();
                if (editor != null) {
                    if (Looper.myLooper() == Looper.getMainLooper()) editor.sync();
                    else MAIN.post(editor::sync);
                }
            }
        });
        findAndHookMethod("r4.u", loader, "m1", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                Editor editor = editor(p.thisObject);
                if (editor != null && editor.owner.get() == p.thisObject) editor.save();
            }
        });
        findAndHookMethod("r4.u", loader, "H3", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                Object window = p.thisObject;
                Editor editor = editor(window);
                if (editor == null || editor.owner.get() != window) return;
                EditText input = editor.input.get();
                if (input == null || input.length() == 0) return;
                if (editor.sync() || editor.address == null) {
                    // The move arrived before the UI callback. Never submit the previous draft.
                    p.setResult(null);
                    return;
                }
                sending.set(new Send(editor, (long) callMethod(window, "w3"), input.getText().toString()));
            }

            @Override protected void afterHookedMethod(MethodHookParam p) {
                Send sent = sending.get();
                sending.remove();
                if (sent != null) MAIN.post(sent.editor::sync);
            }
        });
        installReceipts(loader);
    }

    private static Editor editor(Object window) {
        return (Editor) getAdditionalInstanceField(window, EDITOR);
    }

    private static String destination(Object window) {
        Object chat = getObjectField(window, "l1");
        Object session = callMethod(window, "v3");
        if (chat == null || session == null) return null;
        String prefix = callMethod(window, "w3") + ":";
        Object kind = callMethod(chat, "b");
        if ("CHANNEL".equals(kind)) return prefix + "channel:" + callMethod(session, "I");
        if ("SERVER".equals(kind)) return prefix + "server";
        Object user = callMethod(chat, "i");
        return user == null ? null : prefix + "user:" + callMethod(user, "m");
    }

    static final class Editor {
        final Map<String, String> drafts = new HashMap<>();
        final Map<String, ArrayDeque<String>> failed = new HashMap<>();
        WeakReference<Object> owner = new WeakReference<>(null);
        WeakReference<EditText> input = new WeakReference<>(null);
        String address;
        volatile Send retry;

        void attach(Object window, EditText view) {
            save();
            owner = new WeakReference<>(window);
            input = new WeakReference<>(view);
            address = null;
            sync();
        }

        void save() {
            EditText view = input.get();
            if (view == null || address == null) return;
            if (view.length() == 0) drafts.remove(address);
            else drafts.put(address, view.getText().toString());
        }

        boolean sync() {
            Object window = owner.get();
            EditText view = input.get();
            if (window == null || view == null) return false;
            String next = destination(window);
            boolean moved = !TextUtils.equals(next, address);
            if (moved) {
                save();
                address = next;
                view.setText(drafts.remove(next));
                view.setSelection(view.length());
            }
            ArrayDeque<String> queue = failed.get(address);
            if (queue != null && view.length() == 0) {
                view.setText(queue.remove());
                view.setSelection(view.length());
                if (queue.isEmpty()) failed.remove(address);
                save();
            }
            return moved;
        }
    }

    // The stock return codes are constant, including when two messages are in flight.
    // Correlate each native request, then put the stock code back before event dispatch.
    static final class Send {
        final Editor editor;
        final long connection;
        final String address, text;
        String wireText;
        volatile boolean retried, resolved;
        private boolean failed;

        Send(Editor editor, long connection, String text) {
            this.editor = editor;
            this.connection = connection;
            this.address = editor.address;
            this.text = text;
        }

        void fail() {
            MAIN.post(() -> {
                if (failed) return;
                failed = true;
                if (editor.retry == this) editor.retry = null;
                editor.failed.computeIfAbsent(address, k -> new ArrayDeque<>()).add(text);
                editor.sync();
            });
        }
    }

    private static final class Request {
        final Send send;
        final String code;

        Request(Send send, String code) {
            this.send = send;
            this.code = code;
        }
    }

    private static final ThreadLocal<Send> sending = new ThreadLocal<>();
    private static final Map<String, Request> pending = new ConcurrentHashMap<>();
    private static final AtomicLong serial = new AtomicLong();

    private static void installReceipts(ClassLoader loader) {
        String jni = Target.PACKAGE + ".jni.Ts3Jni";
        String events = Target.PACKAGE + ".jni.events.";
        XC_MethodHook tag = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                Send send = sending.get();
                if (send == null) return;
                if (send.connection != (long) p.args[0]) {
                    p.setResult(1);
                    send.fail();
                    return;
                }
                int last = p.args.length - 1;
                String code = (String) p.args[last];
                if ("Send Message to Channel".equals(code)
                        && !send.address.equals(send.connection + ":channel:" + p.args[2])) {
                    p.setResult(1);
                    send.fail();
                    return;
                }
                if (!"returncodeRequestClientid".equals(code)) send.wireText = (String) p.args[1];
                String token = "tsm" + Long.toHexString(serial.incrementAndGet());
                pending.put(token, new Request(send, code));
                p.setObjectExtra(EDITOR, token);
                p.args[last] = token;
                // Only the token, not the chat or message, survives a completed request.
                MAIN.postDelayed(() -> pending.remove(token), 120000);
            }
            @Override protected void afterHookedMethod(MethodHookParam p) {
                String token = (String) p.getObjectExtra(EDITOR);
                if (token == null || Integer.valueOf(0).equals(p.getResult())) return;
                Request request = pending.remove(token);
                if (request != null) request.send.fail();
            }
        };
        findAndHookMethod(jni, loader, "ts3client_requestSendChannelTextMsg", long.class,
                String.class, long.class, String.class, tag);
        findAndHookMethod(jni, loader, "ts3client_requestSendServerTextMsg", long.class,
                String.class, String.class, tag);
        findAndHookMethod(jni, loader, "ts3client_requestSendPrivateTextMsg", long.class,
                String.class, int.class, String.class, tag);
        findAndHookMethod(jni, loader, "ts3client_requestClientIDs", long.class,
                String.class, String.class, tag);
        findAndHookConstructor(events + "ServerError", loader, long.class, String.class,
                int.class, String.class, String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                String token = (String) p.args[3];
                if (token == null || !token.startsWith("tsm")) return;
                Request request = pending.get(token);
                if (request == null || request.send.connection != (long) p.args[0]
                        || !pending.remove(token, request)) return;
                p.args[3] = request.code;
                if ((int) p.args[2] == 0) return;
                if (request.code.startsWith("Send Message to Client ")
                        && "invalid clientID".equals(p.args[1])) {
                    setAdditionalInstanceField(p.thisObject, EDITOR, request.send);
                } else request.send.fail();
            }
        });

        // A stale private ID causes the host to look up the UID and retry via G3.
        // Its t1 field is shared by all sends, so pin the original wire text to this retry.
        findAndHookMethod("r4.u", loader, "onServerError", events + "ServerError", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                Send send = (Send) getAdditionalInstanceField(p.args[0], EDITOR);
                if (send == null) return;
                if (send.editor != editor(p.thisObject) || !send.address.equals(destination(p.thisObject))) {
                    p.setResult(null);
                    return;
                }
                if (send.retried || send.editor.retry != null) {
                    send.fail();
                    p.setResult(null);
                    return;
                }
                send.editor.retry = send;
                sending.set(send);
            }
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Send send = sending.get();
                if (send == null) return;
                sending.remove();
                if (p.hasThrowable() || getBooleanField(p.thisObject, "v1")) send.fail();
            }
        });
        findAndHookMethod("r4.u", loader, "onClientIDs", events + "ClientIDs", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Editor editor = editor(p.thisObject);
                Send send = editor == null ? null : editor.retry;
                if (send == null) return;
                Object result = p.args[0];
                if (send.connection == (long) callMethod(result, "getServerConnectionHandlerID")
                        && send.address.equals(send.connection + ":user:" + callMethod(result, "getUniqueClientIdentifier")))
                    send.resolved = true;
            }
        });
        findAndHookMethod("r4.u", loader, "onClientIDsFinished", events + "ClientIDsFinished", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                Editor editor = editor(p.thisObject);
                if (editor == null) return;
                Send send = editor.retry;
                if (send == null || send.connection != (long) callMethod(p.args[0], "getServerConnectionHandlerID")) {
                    p.setResult(null);
                    return;
                }
                editor.retry = null;
                if (!send.resolved || !send.address.equals(destination(p.thisObject))) {
                    send.fail();
                    p.setResult(null);
                    return;
                }
                send.retried = true;
                sending.set(send);
                setObjectField(p.thisObject, "t1", send.wireText);
            }
            @Override protected void afterHookedMethod(MethodHookParam p) {
                sending.remove();
            }
        });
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
