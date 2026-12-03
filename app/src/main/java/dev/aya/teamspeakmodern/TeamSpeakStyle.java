package dev.aya.teamspeakmodern;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.XposedHelpers;

final class TeamSpeakStyle {
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private final Context context;
    private final SharedPreferences preferences;
    private final PttButton pttButton = new PttButton();
    private final PttLayout pttLayout = new PttLayout();
    private final Map<View, Integer> layouts = new WeakHashMap<>();
    private final Map<View, Integer> boundBackgrounds = new WeakHashMap<>();
    private final Map<TextView, Integer> clientDefaults = new WeakHashMap<>();
    private final Map<SettingsDialog.Entry, Boolean> entries = new WeakHashMap<>();
    private WeakReference<SettingsDialog> dialog = new WeakReference<>(null);
    private WeakReference<Window> window = new WeakReference<>(null);
    private Appearance appearance;
    private PttSettings pttSettings;
    private ThemePalette palette;
    private NativeSurfaces surfaces;

    TeamSpeakStyle(Context context) {
        this.context = context;
        preferences = context.getSharedPreferences(Appearance.PREFERENCES, Context.MODE_PRIVATE);
        appearance = Appearance.from(preferences);
        pttSettings = PttSettings.from(preferences);
        palette = makePalette();
    }

    Appearance appearance() {
        return appearance;
    }

    PttSettings pttSettings() {
        return pttSettings;
    }

    PttLayout pttLayout() {
        return pttLayout;
    }

    ThemePalette palette() {
        return palette;
    }

    NativeSurfaces initSurfaces(Class<?> preferenceRow) {
        surfaces = new NativeSurfaces(this, preferenceRow);
        return surfaces;
    }

    void setAppearance(Appearance selection) {
        appearance = selection;
        selection.save(preferences);
        refresh();
    }

    void setPttSettings(PttSettings selection) {
        pttSettings = selection;
        selection.save(preferences);
        refresh();
    }

    void refresh() {
        palette = makePalette();
        for (Map.Entry<View, Integer> layout : layouts.entrySet()) {
            View root = layout.getKey();
            if (root != null) {
                render(layout.getValue(), root);
            }
        }
        for (Map.Entry<View, Integer> entry : boundBackgrounds.entrySet()) {
            View view = entry.getKey();
            if (view != null && view.getBackground() != null) {
                renderBoundBackground(view, entry.getValue());
            }
        }
        for (SettingsDialog.Entry entry : entries.keySet()) {
            if (entry != null) {
                entry.update(this);
            }
        }
        surfaces.refresh();
        SettingsDialog currentDialog = dialog.get();
        if (currentDialog != null) {
            currentDialog.refresh();
        }
        Window currentWindow = window.get();
        if (currentWindow != null) {
            applyWindow(currentWindow);
            View toolbar = currentWindow.findViewById(Target.TOOLBAR);
            if (toolbar != null) {
                tintToolbar(toolbar);
            }
        }
    }

    void addEntry(SettingsDialog.Entry entry) {
        entries.put(entry, Boolean.TRUE);
        entry.update(this);
    }

    void attachSettingsDialog(SettingsDialog dialog) {
        this.dialog = new WeakReference<>(dialog);
    }

    boolean isSettingsWindow(Window window) {
        SettingsDialog current = dialog.get();
        return current != null && current.window() == window;
    }

    boolean hasOwnLayout(View root) {
        return layouts.containsKey(root);
    }

    private ThemePalette makePalette() {
        return ThemePalette.create(context, appearance.theme,
                appearance.effectiveMode(context.getResources().getConfiguration()));
    }

    void applyLayout(int layout, View root) {
        if (render(layout, root)) {
            layouts.put(root, layout);
        }
    }

    private boolean render(int layout, View root) {
        switch (layout) {
            case Target.MAIN:
                styleMain(root);
                break;
            case Target.BOOKMARKS:
                styleBookmarks(root);
                break;
            case Target.BOOKMARK:
            case Target.FOLDER:
                styleBookmark(root, layout == Target.FOLDER);
                break;
            case Target.BOOKMARK_SECTION:
                text((TextView) root, palette.accent, 13, true);
                root.setBackgroundColor(palette.surface);
                break;
            case Target.CONNECTION:
                styleConnection(root);
                break;
            case Target.CHANNEL:
                root.setBackground(ripple(root, Color.TRANSPARENT, Math.max(8, palette.radius - 5)));
                text(root.findViewById(Target.CHANNEL_NAME), palette.text, 15, true);
                tintImage(root, Target.CHANNEL_INDICATOR, palette.secondary);
                break;
            case Target.CLIENT:
                styleClient(root.findViewById(Target.CLIENT_NAME));
                break;
            case Target.CHAT_LIST:
                root.setBackgroundColor(palette.background);
                padList(root.findViewById(Target.CHATS), 12, 6);
                break;
            case Target.CHAT_LIST_ITEM:
                styleChatListItem(root);
                break;
            case Target.CHAT:
                styleChat(root);
                break;
            case Target.CHAT_MESSAGE:
                styleMessage(root);
                break;
            default:
                return false;
        }
        return true;
    }

    private void styleMain(View root) {
        root.setBackgroundColor(palette.background);
        View toolbar = root.findViewById(Target.TOOLBAR);
        toolbar.setBackgroundColor(palette.surface);
        toolbar.setMinimumHeight(dp(toolbar, 60));
        XposedHelpers.callMethod(toolbar, "setTitleTextColor", palette.text);
        XposedHelpers.callMethod(toolbar, "setSubtitleTextColor", palette.secondary);
        root.findViewById(Target.FRAGMENT_CONTAINER).setBackgroundColor(palette.background);
    }

    private void styleBookmarks(View root) {
        pttLayout.applyBookmarks(root, pttSettings.barSize);
        root.setBackgroundColor(palette.background);
        padList(root.findViewById(Target.BOOKMARK_LIST), 12, 8);
        View bottom = root.findViewById(Target.BOTTOM_BAR);
        bottom.setBackgroundColor(palette.surface);
        invalidateChildren((ViewGroup) bottom);
        View refresh = root.findViewById(Target.SWIPE_REFRESH);
        XposedHelpers.callMethod(refresh, "setProgressBackgroundColorSchemeColor", palette.card);
        XposedHelpers.callMethod(refresh, "setColorSchemeColors", new int[]{palette.accent});
    }

    private void styleBookmark(View root, boolean folder) {
        View container = root.findViewById(Target.BOOKMARK_CONTAINER);
        container.setBackground(bookmarkCard(container, folder ? palette.control : palette.card));
        text(root.findViewById(Target.BOOKMARK_LABEL), palette.text, 16, true);
        ((ImageView) root.findViewById(folder ? Target.FOLDER_ICON : Target.BOOKMARK_ICON))
                .setImageTintList(ColorStateList.valueOf(palette.accent));
        ViewGroup.LayoutParams size = root.getLayoutParams();
        size.height = Math.max(dp(root, 58), dp(root, 40) + sp(root, 16));
        root.setLayoutParams(size);
    }

    private void styleConnection(View root) {
        pttLayout.applyConnection(root, pttSettings);
        root.setBackgroundColor(palette.background);
        padList(root.findViewById(Target.CHANNEL_LIST), 8, 6);
        View bottom = root.findViewById(Target.BOTTOM_BAR);
        bottom.setBackgroundColor(palette.surface);
        invalidateChildren((ViewGroup) bottom);
    }

    private void styleChatListItem(View root) {
        int space = dp(root, 3);
        root.setBackground(new InsetDrawable(ripple(root, palette.card, palette.radius), 0, space, 0, space));
        root.setMinimumHeight(dp(root, 64));
        ((LinearLayout) root).setGravity(Gravity.CENTER_VERTICAL);
        pad(root, 12, 9);
        text(root.findViewById(Target.CHAT_TITLE), palette.text, 16, true);
        text(root.findViewById(Target.CHAT_LAST_MESSAGE), palette.secondary, 12, false);
        text(root.findViewById(Target.CHAT_UNREAD), palette.accent, 12, true);
        View close = root.findViewById(Target.CHAT_CLOSE);
        tintImage(root, Target.CHAT_CLOSE, palette.secondary);
        close.setMinimumHeight(dp(close, 44));
        close.setMinimumWidth(dp(close, 44));
    }

    private void styleChat(View root) {
        root.setBackgroundColor(palette.background);
        TextView partner = root.findViewById(Target.CHAT_PARTNER);
        text(partner, palette.text, 16, true);
        pad(partner, 16, 9);

        View composer = root.findViewById(Target.CHAT_COMPOSER);
        composer.setBackgroundColor(palette.surface);
        TextView input = root.findViewById(Target.CHAT_INPUT);
        input.setBackgroundTintList(null);
        StateListDrawable inputBackground = new StateListDrawable();
        GradientDrawable focused = shape(input, palette.card, palette.radius);
        focused.setStroke(dp(input, 1), palette.accent);
        GradientDrawable rest = shape(input, palette.card, palette.radius);
        rest.setStroke(dp(input, 1), palette.outline);
        inputBackground.addState(new int[]{android.R.attr.state_focused}, focused);
        inputBackground.addState(new int[0], rest);
        input.setBackground(inputBackground);
        input.setMinimumHeight(dp(input, 44));
        pad(input, 12, 8);
        input.setTextColor(palette.text);
        input.setHintTextColor(palette.secondary);

        ImageView send = root.findViewById(Target.CHAT_SEND);
        send.setBackground(ripple(send, palette.control, palette.radius));
        send.setImageTintList(ColorStateList.valueOf(palette.accent));
        send.setMinimumWidth(dp(send, 48));
        send.setMinimumHeight(dp(send, 44));
        pad(send, 12, 8);
        LinearLayout.LayoutParams sendLayout = (LinearLayout.LayoutParams) send.getLayoutParams();
        sendLayout.gravity = Gravity.BOTTOM;
        sendLayout.setMarginStart(dp(send, 8));
        sendLayout.setMarginEnd(dp(send, 8));
        tintImage(root, Target.CHAT_BOLD, palette.secondary);
        tintImage(root, Target.CHAT_ITALIC, palette.secondary);
        tintImage(root, Target.CHAT_UNDERLINE, palette.secondary);
    }

    private void styleMessage(View root) {
        text(root.findViewById(Target.MESSAGE_AUTHOR), palette.accent, 14, true);
        TextView message = root.findViewById(Target.MESSAGE_TEXT);
        text(message, palette.text, 14, false);
        message.setLinkTextColor(palette.accent);
        text(root.findViewById(Target.MESSAGE_TIME), palette.secondary, 11, false);
        pad(root.findViewById(Target.MESSAGE_BUBBLE), 10, 7);
    }

    boolean applyBoundBackground(View view, int resource) {
        if (renderBoundBackground(view, resource)) {
            boundBackgrounds.put(view, resource);
            return true;
        }
        return false;
    }

    private boolean renderBoundBackground(View view, int resource) {
        if (view.getId() == Target.MESSAGE_BUBBLE) {
            int fill;
            switch (resource) {
                case Target.INCOMING:
                    fill = palette.card;
                    break;
                case Target.OUTGOING:
                    fill = palette.outgoing;
                    break;
                case Target.SYSTEM_MESSAGE:
                    fill = palette.surface;
                    break;
                default:
                    return false;
            }
            view.setBackground(shape(view, fill, palette.radius));
            return true;
        }

        if (view.getId() == Target.BOOKMARK_CONTAINER
                && (resource == Target.TRANSPARENT || resource == Target.BOOKMARK_DRAG
                    || resource == Target.BOOKMARK_SWIPE)) {
            boolean folder = view.findViewById(Target.FOLDER_ICON) != null;
            if (!folder && view.findViewById(Target.BOOKMARK_ICON) == null) {
                return false;
            }
            int fill = resource == Target.TRANSPARENT ? (folder ? palette.control : palette.card) : palette.outgoing;
            view.setBackground(bookmarkCard(view, fill));
            return true;
        }
        return false;
    }

    void applyVoiceControl(Paint overlay, Paint base, Paint glyph, boolean pressed, boolean attention) {
        // Keep the app's original halo for controls that are drawing attention.
        overlay.setColorFilter(pressed || overlay.getColor() == 0xff111111
                ? palette.pressedFilter : palette.controlFilter);
        overlay.clearShadowLayer();
        glyph.setColorFilter(palette.glyphFilter);
        if (!attention) {
            base.clearShadowLayer();
        }
    }

    boolean drawConfiguredPtt(View button, Canvas canvas) {
        if (pttSettings.style == PttButton.Style.CURRENT) {
            return false;
        }
        pttButton.draw(canvas, button.getWidth(), button.getHeight(), pttSettings.style,
                palette, button.isPressed(), 255, null);
        return true;
    }

    void updatePttOverlay(ImageView button) {
        Drawable icon = button.getDrawable();
        if (icon != null) {
            PttButton.Overlay overlay;
            if (icon instanceof PttButton.Overlay) {
                overlay = (PttButton.Overlay) icon;
            } else {
                overlay = new PttButton.Overlay(icon, pttButton);
                button.setImageDrawable(overlay);
            }
            overlay.configure(pttSettings.style, palette);
        }
        boolean current = pttSettings.style == PttButton.Style.CURRENT;
        button.setBackground(current ? shape(button, palette.control, palette.radius) : null);
        button.setColorFilter(current ? palette.glyphFilter : null);
        pttLayout.resizeOverlay(button, pttSettings.floatingSize);
    }

    @SuppressWarnings("deprecation")
    void applyWindow(Window window) {
        this.window = new WeakReference<>(window);
        if (Build.VERSION.SDK_INT >= 29) {
            window.getDecorView().setForceDarkAllowed(false);
        }
        window.setBackgroundDrawable(new ColorDrawable(palette.background));
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(palette.surface);
        }
        applyBarAppearance(window);
    }

    @SuppressWarnings("deprecation")
    void applyBarAppearance(Window window) {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(palette.light ? bars : 0, bars);
            }
        } else {
            View decor = window.getDecorView();
            int bars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                bars |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility((decor.getSystemUiVisibility() & ~bars)
                    | (palette.light ? bars : 0));
        }
    }

    private InsetDrawable bookmarkCard(View view, int fill) {
        int space = dp(view, 3);
        return new InsetDrawable(ripple(view, fill, palette.radius), 0, space, 0, space);
    }

    RippleDrawable ripple(View view, int fill, int radius) {
        return new RippleDrawable(palette.ripple, shape(view, fill, radius), shape(view, Color.WHITE, radius));
    }

    static GradientDrawable shape(View view, int fill, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(view, radius));
        return drawable;
    }

    static void pad(View view, int horizontal, int vertical) {
        int x = dp(view, horizontal);
        int y = dp(view, vertical);
        view.setPaddingRelative(x, y, x, y);
    }

    private static void padList(View view, int horizontal, int vertical) {
        pad(view, horizontal, vertical);
        ((ViewGroup) view).setClipToPadding(false);
    }

    static void text(TextView view, int color, int size, boolean medium) {
        view.setTextColor(color);
        view.setTextSize(size);
        if (medium) {
            view.setTypeface(MEDIUM);
        }
    }

    static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    private static int sp(View view, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, value, view.getResources().getDisplayMetrics()));
    }

    void tintToolbar(View toolbar) {
        tintToolbarIcon((Drawable) XposedHelpers.callMethod(toolbar, "getNavigationIcon"));
        tintToolbarIcon((Drawable) XposedHelpers.callMethod(toolbar, "getOverflowIcon"));
    }

    void tintToolbarIcon(Drawable icon) {
        if (icon != null) {
            icon.mutate().setTint(palette.text);
        }
    }

    private static void tintImage(View root, int id, int color) {
        ImageView icon = root.findViewById(id);
        icon.setImageTintList(ColorStateList.valueOf(color));
    }

    private static void invalidateChildren(ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            child.invalidate();
            if (child instanceof ViewGroup) {
                invalidateChildren((ViewGroup) child);
            }
        }
    }

    private void styleClient(TextView label) {
        Integer previous = clientDefaults.put(label, palette.secondary);
        if (previous == null || previous == label.getCurrentTextColor()) {
            label.setTextColor(palette.secondary);
        }
        label.setTextSize(14);
    }

    void updateBoundClient(View item, ColorStateList originalColors) {
        TextView label = item.findViewById(Target.CLIENT_NAME);
        if (label.getCurrentTextColor() == originalColors.getDefaultColor()) {
            label.setTextColor(palette.secondary);
        }
    }
}
