package dev.aya.teamspeakmodern;

import android.app.AlertDialog;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Map;

import static de.robv.android.xposed.XposedHelpers.callMethod;
import static de.robv.android.xposed.XposedHelpers.getObjectField;

final class ChannelNavigator {
    private final View list;
    private final TeamSpeakStyle style;
    private final Object adapter, session, tree;
    private final Map<?, ?> channels;
    private final String prefix;

    static void install(Menu menu, TeamSpeakStyle style) {
        for (String key : new String[]{"nav_search", "nav_me"}) {
            menu.add(style.strings().text(key)).setOnMenuItemClickListener(item -> {
                View list = style.visibleChild(Target.CONNECTION, Target.CHANNEL_LIST);
                if (list == null) return true;
                Object adapter = callMethod(list, "getAdapter");
                if (adapter == null) return true;
                ChannelNavigator nav = new ChannelNavigator(style, list, adapter);
                if ("nav_me".equals(key)) nav.locate((long) callMethod(nav.session, "I"), 0);
                else nav.show();
                return true;
            });
        }
    }

    private ChannelNavigator(TeamSpeakStyle style, View list, Object adapter) {
        this.style = style;
        this.list = list;
        this.adapter = adapter;
        session = getObjectField(adapter, "m");
        tree = callMethod(session, "A");
        channels = (Map<?, ?>) callMethod(tree, "m");
        prefix = "favorite." + callMethod(session, "X") + ".";
    }

    private void locate(long channel, int user) {
        Object target = channels.get(channel);
        if (target == null || callMethod(list, "getAdapter") != adapter) return;
        // Let the host expand ancestors and rebuild its own flattened position index.
        Object parent = channels.get(callMethod(target, "p"));
        if (user != 0) callMethod(tree, "i", target);
        else if (parent != null) callMethod(tree, "i", parent);
        scroll(channel, user, 0);
    }

    private void scroll(long channel, int user, int attempt) {
        list.postDelayed(() -> {
            if (!list.isAttachedToWindow() || callMethod(list, "getAdapter") != adapter) return;
            Object positions = getObjectField(adapter, "d");
            long key = user == 0 ? channel : (long) callMethod(getObjectField(adapter, "k"), "g", user);
            Integer pos = (Integer) callMethod(positions, "h", key);
            if (pos == null && attempt < 3) {
                scroll(channel, user, attempt + 1);
                return;
            }
            if (pos == null) pos = (Integer) callMethod(positions, "h", channel);
            if (pos != null) callMethod(list, "C1", pos);
        }, attempt == 0 ? 60 : 220);
    }

    private final class Row {
        final long channel;
        final int user;
        final String label, search;
        Row(long channel, int user, String label) {
            this.channel = channel;
            this.user = user;
            this.label = label;
            search = label.toLowerCase(Locale.ROOT);
        }
        boolean starred() {
            return user == 0 && style.preferences().getBoolean(prefix + channel, false);
        }
        @Override public String toString() {
            return user == 0 ? (starred() ? "★  " : "☆  ") + label : "@ " + label;
        }
    }

    private String path(Object channel) {
        String label = (String) callMethod(channel, "n");
        long parent = (long) callMethod(channel, "p");
        while (parent > 0) {
            channel = channels.get(parent);
            if (channel == null) break;
            label = callMethod(channel, "n") + "  /  " + label;
            parent = (long) callMethod(channel, "p");
        }
        return label;
    }

    private void show() {
        Context context = list.getContext();
        ModuleStrings strings = style.strings();
        List<Row> all = new ArrayList<>();
        for (Object ch : channels.values()) {
            long id = (long) callMethod(ch, "h");
            if (id <= 0) continue;
            all.add(new Row(id, 0, path(ch)));
        }
        Set<Long> occupied = new HashSet<>();
        Object clients = callMethod(session, "D");
        synchronized (clients) {
            for (Object user : ((Map<?, ?>) callMethod(clients, "e")).values()) {
                int id = (int) callMethod(user, "s");
                Long channel = (Long) callMethod(clients, "b", id);
                Object ch = channel == null ? null : channels.get(channel);
                if (ch == null) continue;
                occupied.add(channel);
                all.add(new Row(channel, id, callMethod(user, "h") + "  ·  " + path(ch)));
            }
        }
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, 0, pad, pad);
        EditText input = new EditText(context);
        input.setSingleLine();
        input.setHint(strings.text("nav_search"));
        box.addView(input);
        CheckBox active = new CheckBox(context);
        active.setText(strings.text("nav_active"));
        box.addView(active);
        TextView hint = new TextView(context);
        box.addView(hint);
        ListView results = new ListView(context);
        box.addView(results, new LinearLayout.LayoutParams(-1, 0, 1));
        ArrayAdapter<Row> rows = new ArrayAdapter<Row>(context, android.R.layout.simple_list_item_1) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setTextColor(style.palette().text);
                return view;
            }
        };
        results.setAdapter(rows);
        Runnable filter = () -> {
            String q = input.getText().toString().trim().toLowerCase(Locale.ROOT);
            rows.setNotifyOnChange(false);
            rows.clear();
            for (Row row : all) {
                if (active.isChecked() && (row.user != 0 || !occupied.contains(row.channel))) continue;
                if (row.search.contains(q)) rows.add(row);
            }
            rows.notifyDataSetChanged();
            hint.setText(strings.text(rows.isEmpty() ? "nav_empty" : "nav_hint"));
        };
        Runnable sort = () -> {
            all.sort(Comparator.comparingInt((Row row) -> row.starred() ? 0 : row.user == 0 ? 1 : 2)
                    .thenComparing(row -> row.search));
            filter.run();
        };
        active.setOnCheckedChangeListener((v, checked) -> filter.run());
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { filter.run(); }
        });
        AlertDialog dialog = new AlertDialog.Builder(context).setView(box).create();
        results.setOnItemClickListener((parent, view, position, id) -> {
            Row row = rows.getItem(position);
            dialog.dismiss();
            locate(row.channel, row.user);
        });
        results.setOnItemLongClickListener((parent, view, position, id) -> {
            Row row = rows.getItem(position);
            String key = prefix + row.channel;
            if (style.preferences().getBoolean(key, false)) style.preferences().edit().remove(key).apply();
            else style.preferences().edit().putBoolean(key, true).apply();
            sort.run();
            return true;
        });
        sort.run();
        dialog.show();
        box.setBackgroundColor(style.palette().dialog);
        active.setTextColor(style.palette().text);
        active.setButtonTintList(android.content.res.ColorStateList.valueOf(style.palette().accent));
        input.setTextColor(style.palette().text);
        input.setHintTextColor(style.palette().secondary);
        hint.setTextColor(style.palette().secondary);
        dialog.getWindow().setLayout(-1, (int) (context.getResources().getDisplayMetrics().heightPixels * .68));
    }
}
