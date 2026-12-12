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
import java.util.HashMap;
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
    private final long connection;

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
        connection = (long) callMethod(session, "U");
        prefix = "favorite." + callMethod(session, "X") + ".";
    }

    private boolean connected() {
        return list.isAttachedToWindow() && callMethod(list, "getAdapter") == adapter
                && getObjectField(adapter, "m") == session && connection == (long) callMethod(session, "U")
                && tree == callMethod(session, "A");
    }

    private Long currentChannel(int id, Object expected) {
        Object clients = callMethod(session, "D");
        synchronized (clients) {
            if (callMethod(clients, "c", id) != expected) return null;
            return (Long) callMethod(clients, "b", id);
        }
    }

    private void locate(long channel, int user) {
        locate(channel, user, null);
    }

    private void locate(long channel, int user, Object member) {
        if (!connected()) return;
        if (user != 0) {
            Long current = currentChannel(user, member);
            if (current == null) return;
            channel = current;
        }
        Object target = channels.get(channel);
        if (target == null) return;
        // Let the host expand ancestors and rebuild its own flattened position index.
        Object parent = channels.get(callMethod(target, "p"));
        if (user != 0) callMethod(tree, "i", target);
        else if (parent != null) callMethod(tree, "i", parent);
        scroll(channel, user, member, 0);
    }

    private void scroll(long channel, int user, Object member, int attempt) {
        list.postDelayed(() -> {
            if (!connected() || !channels.containsKey(channel)) return;
            if (user != 0 && !Long.valueOf(channel).equals(currentChannel(user, member))) return;
            Object positions = getObjectField(adapter, "d");
            long key = user == 0 ? channel : (long) callMethod(getObjectField(adapter, "k"), "g", user);
            Integer pos = (Integer) callMethod(positions, "h", key);
            if (pos == null && attempt < 3) {
                scroll(channel, user, member, attempt + 1);
                return;
            }
            if (pos == null) pos = (Integer) callMethod(positions, "h", channel);
            if (pos != null) callMethod(list, "C1", pos);
        }, attempt == 0 ? 60 : 220);
    }

    private final class Row {
        final long channel;
        final int user;
        final Object member;
        final String label, search;
        Row(long channel, int user, Object member, String label) {
            this.member = member;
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
        Set<Long> visited = new HashSet<>();
        while (parent > 0 && visited.add(parent)) {
            channel = channels.get(parent);
            if (channel == null) break;
            label = callMethod(channel, "n") + "  /  " + label;
            parent = (long) callMethod(channel, "p");
        }
        return label;
    }

    @SuppressWarnings("unchecked")
    private void show() {
        Context context = list.getContext();
        ModuleStrings strings = style.strings();
        List<Row> all = new ArrayList<>();
        Map<Long, String> paths = new HashMap<>();
        for (Object ch : channels.values()) {
            long id = (long) callMethod(ch, "h");
            if (id <= 0) continue;
            String label = path(ch);
            paths.put(id, label);
            all.add(new Row(id, 0, null, label));
        }
        Set<Long> occupied = new HashSet<>();
        Object clients = callMethod(session, "D");
        Map<Integer, Object> members;
        Map<Integer, Long> locations = new HashMap<>();
        synchronized (clients) {
            members = new HashMap<>((Map<Integer, Object>) callMethod(clients, "e"));
            for (int id : members.keySet())
                locations.put(id, (Long) callMethod(clients, "b", id));
        }
        for (Map.Entry<Integer, Object> member : members.entrySet()) {
            int id = member.getKey();
            Long channel = locations.get(id);
            String label = paths.get(channel);
            if (label == null) continue;
            occupied.add(channel);
            Object user = member.getValue();
            all.add(new Row(channel, id, user, callMethod(user, "h") + "  ·  " + label));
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
            locate(row.channel, row.user, row.member);
        });
        results.setOnItemLongClickListener((parent, view, position, id) -> {
            Row row = rows.getItem(position);
            if (!connected()) return true;
            Long channel = row.user == 0 ? Long.valueOf(row.channel) : currentChannel(row.user, row.member);
            if (channel == null || !channels.containsKey(channel)) return true;
            String key = prefix + channel;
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
