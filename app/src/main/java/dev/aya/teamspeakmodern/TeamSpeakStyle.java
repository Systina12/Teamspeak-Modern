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
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XposedHelpers;

final class TeamSpeakStyle {
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private final Context context;
    private final SharedPreferences preferences;
    private final ModuleStrings strings;
    private final AudioProcessing audioProcessing;
    private final PttButton pttButton = new PttButton();
    private final PttLayout pttLayout = new PttLayout();
    private final Map<View, Integer> layouts = new WeakHashMap<>();
    private final Map<View, Integer> boundBackgrounds = new WeakHashMap<>();
    private final Map<TextView, Integer> clientDefaults = new WeakHashMap<>();
    private final Map<SettingsDialog.Entry, Boolean> entries = new WeakHashMap<>();
    private final Set<View> pressedPttButtons = Collections.newSetFromMap(new WeakHashMap<>());
    private WeakReference<SettingsDialog> dialog = new WeakReference<>(null);
    private WeakReference<Window> window = new WeakReference<>(null);
    private Appearance appearance;
    private PttSettings pttSettings;
    private ThemePalette palette;
    private NativeSurfaces surfaces;
    CallControls calls;
    private final Set<NetworkStrip> strips = Collections.newSetFromMap(new WeakHashMap<>());
    private boolean speaking, muted, keyDown;
    private final Paint indicator = new Paint(Paint.ANTI_ALIAS_FLAG);

    TeamSpeakStyle(Context context, ModuleStrings strings) {
        this.context = context;
        this.strings = strings;
        preferences = context.getSharedPreferences(Appearance.PREFERENCES, Context.MODE_PRIVATE);
        audioProcessing = new AudioProcessing(preferences);
        appearance = Appearance.from(preferences);
        pttSettings = PttSettings.from(preferences);
        palette = makePalette();
    }

    Appearance appearance() {
        return appearance;
    }

    ModuleStrings strings() {
        return strings;
    }

    AudioProcessing audioProcessing() {
        return audioProcessing;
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
        for (Map.Entry<View, Integer> item : layouts.entrySet()) {
            View root = item.getKey();
            if (root == null) continue;
            if (item.getValue() == Target.CONNECTION) pttLayout.applyConnection(root, selection);
            if (item.getValue() == Target.BOOKMARKS) pttLayout.applyBookmarks(root, selection.barSize);
        }
        surfaces.refreshPtt();
        for (SettingsDialog.Entry entry : entries.keySet()) entry.update(this);
        if (dialog.get() != null) dialog.get().refresh();
    }

    void reloadPreferences() {
        appearance = Appearance.from(preferences);
        pttSettings = PttSettings.from(preferences);
        audioProcessing.applyProfile();
        refresh();
        surfaces.refreshPtt();
        calls.refresh();
    }

    SharedPreferences preferences() { return preferences; }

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
        if (surfaces != null) {
            surfaces.refresh();
        }
        WebTheme.refresh(palette);
        updateStrips();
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
        return ThemePalette.create(context, appearance,
                appearance.effectiveMode(context.getResources().getConfiguration()));
    }

    void applyLayout(int layout, View root) {
        if (layout == Target.CONNECTION) strips.add(new NetworkStrip(root, this));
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
                setBackgroundPreservingPadding(root, barBackground(root, palette.surface, false, true));
                break;
            case Target.CONNECTION:
                styleConnection(root);
                break;
            case Target.SPACER_CENTER:
            case Target.SPACER_LEFT:
            case Target.SPACER_FILL:
            case Target.SPACER_RIGHT:
                text(root.findViewById(Target.SPACER_NAME), palette.secondary, 13, true);
                tintImage(root, Target.SPACER_ARROW, palette.secondary);
                break;
            case Target.CHANNEL:
                root.setBackground(ripple(root, Color.TRANSPARENT, Math.max(8, palette.radius - 5)));
                text(root.findViewById(Target.CHANNEL_NAME), palette.text,
                        15 + appearance.density.textDelta, true);
                tintImage(root, Target.CHANNEL_INDICATOR, palette.secondary);
                break;
            case Target.CLIENT:
                styleClient(root.findViewById(Target.CLIENT_NAME));
                break;
            case Target.CHAT_LIST:
                root.setBackgroundColor(palette.background);
                padList(root.findViewById(Target.CHATS), 12, appearance.density.scaleDp(6));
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
        setBackgroundPreservingPadding(toolbar, barBackground(toolbar, palette.surface, false, true));
        toolbar.setMinimumHeight(dp(toolbar, 60));
        XposedHelpers.callMethod(toolbar, "setTitleTextColor", palette.text);
        XposedHelpers.callMethod(toolbar, "setSubtitleTextColor", palette.secondary);
        root.findViewById(Target.FRAGMENT_CONTAINER).setBackgroundColor(palette.background);
    }

    private void styleBookmarks(View root) {
        pttLayout.applyBookmarks(root, pttSettings.barSize);
        root.setBackgroundColor(palette.background);
        padList(root.findViewById(Target.BOOKMARK_LIST), 12, appearance.density.scaleDp(8));
        View bottom = root.findViewById(Target.BOTTOM_BAR);
        setBackgroundPreservingPadding(bottom, barBackground(bottom, palette.surface, true, false));
        invalidateChildren((ViewGroup) bottom);
        View refresh = root.findViewById(Target.SWIPE_REFRESH);
        XposedHelpers.callMethod(refresh, "setProgressBackgroundColorSchemeColor", palette.card);
        XposedHelpers.callMethod(refresh, "setColorSchemeColors", new int[]{palette.accent});
    }

    private void styleBookmark(View root, boolean folder) {
        View container = root.findViewById(Target.BOOKMARK_CONTAINER);
        container.setBackground(bookmarkCard(container, folder ? palette.control : palette.card));
        int labelSp = 16 + appearance.density.textDelta;
        text(root.findViewById(Target.BOOKMARK_LABEL), palette.text, labelSp, true);
        ((ImageView) root.findViewById(folder ? Target.FOLDER_ICON : Target.BOOKMARK_ICON))
                .setImageTintList(ColorStateList.valueOf(palette.accent));
        ViewGroup.LayoutParams size = root.getLayoutParams();
        int baseMin = appearance.density.scaleDp(58);
        int basePad = appearance.density.scaleDp(40);
        size.height = Math.max(dp(root, baseMin), dp(root, basePad) + sp(root, labelSp));
        root.setLayoutParams(size);
    }

    private void styleConnection(View root) {
        pttLayout.applyConnection(root, pttSettings);
        root.setBackgroundColor(palette.background);
        padList(root.findViewById(Target.CHANNEL_LIST), 8, appearance.density.scaleDp(6));
        View bottom = root.findViewById(Target.BOTTOM_BAR);
        setBackgroundPreservingPadding(bottom, barBackground(bottom, palette.surface, true, false));
        invalidateChildren((ViewGroup) bottom);
    }

    private void styleChatListItem(View root) {
        int space = dp(root, 3);
        root.setBackground(new InsetDrawable(
                cardRipple(root, palette.card, palette.radius), 0, space, 0, space));
        root.setMinimumHeight(dp(root, appearance.density.scaleDp(64)));
        ((LinearLayout) root).setGravity(Gravity.CENTER_VERTICAL);
        pad(root, 12, appearance.density.scaleDp(9));
        text(root.findViewById(Target.CHAT_TITLE), palette.text,
                16 + appearance.density.textDelta, true);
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
        setBackgroundPreservingPadding(composer, barBackground(composer, palette.surface, true, false));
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

        styleChatFormatButton(root.findViewById(Target.CHAT_BOLD));
        styleChatFormatButton(root.findViewById(Target.CHAT_ITALIC));
        styleChatFormatButton(root.findViewById(Target.CHAT_UNDERLINE));
    }

    private void styleChatFormatButton(View view) {
        if (!(view instanceof ImageView)) {
            return;
        }
        ImageView icon = (ImageView) view;
        icon.setImageTintList(ColorStateList.valueOf(palette.secondary));
        icon.setMinimumWidth(dp(icon, 44));
        icon.setMinimumHeight(dp(icon, 44));
        icon.setBackground(ripple(icon, Color.TRANSPARENT, Math.max(8, palette.radius - 6)));
    }

    private void styleMessage(View root) {
        float scale = appearance.chatTextScale / 100f;
        float authorSp = 14f * Math.min(1.15f, Math.max(0.9f, scale));
        float messageSp = 14f * scale;
        TextView author = root.findViewById(Target.MESSAGE_AUTHOR);
        author.setTextColor(palette.accent);
        author.setTextSize(authorSp);
        author.setTypeface(MEDIUM);

        TextView message = root.findViewById(Target.MESSAGE_TEXT);
        message.setTextColor(palette.text);
        message.setTextSize(messageSp);
        message.setLinkTextColor(palette.accent);

        text(root.findViewById(Target.MESSAGE_TIME), palette.secondary, 11, false);
        pad(root.findViewById(Target.MESSAGE_BUBBLE),
                appearance.density.scaleDp(10), appearance.density.scaleDp(7));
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
            if (resource != Target.INCOMING && resource != Target.OUTGOING
                    && resource != Target.SYSTEM_MESSAGE) {
                return false;
            }
            view.setBackground(messageBubble(view, palette, appearance.bubbleStyle, resource));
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

    static GradientDrawable messageBubble(View view, ThemePalette p,
                                          Appearance.BubbleStyle style, int resource) {
        GradientDrawable drawable = new GradientDrawable();
        if (style == Appearance.BubbleStyle.FLAT) {
            int fill = resource == Target.OUTGOING ? p.control
                    : (resource == Target.SYSTEM_MESSAGE ? p.surface : Color.TRANSPARENT);
            int stroke = resource == Target.OUTGOING ? p.accent : p.outline;
            drawable.setColor(fill);
            drawable.setStroke(dp(view, 1), stroke);
        } else {
            int fill;
            if (resource == Target.OUTGOING) {
                fill = p.outgoing;
            } else if (resource == Target.SYSTEM_MESSAGE) {
                fill = p.surface;
            } else {
                fill = p.card;
            }
            drawable.setColor(fill);
            if (p.oled && p.oledBorders) {
                drawable.setStroke(dp(view, 1), p.dialogOutline);
            }
        }

        float full = dp(view, p.radius);
        if (style == Appearance.BubbleStyle.MODERN && resource != Target.SYSTEM_MESSAGE) {
            float tail = dp(view, Math.max(4, Math.min(6, p.radius / 3)));
            if (resource == Target.OUTGOING) {
                drawable.setCornerRadii(new float[]{full, full, full, full, tail, tail, full, full});
            } else {
                drawable.setCornerRadii(new float[]{full, full, full, full, full, full, tail, tail});
            }
        } else if (resource == Target.SYSTEM_MESSAGE) {
            drawable.setCornerRadius(dp(view, Math.max(8, p.radius - 4)));
        } else {
            drawable.setCornerRadius(full);
        }
        return drawable;
    }

    void applyVoiceControl(Paint overlay, Paint base, Paint glyph, boolean pressed, boolean attention) {
        // Keep the app's original halo for controls that are drawing attention.
        overlay.setColorFilter(pressed ? palette.pressedFilter : palette.controlFilter);
        overlay.clearShadowLayer();
        glyph.setColorFilter(palette.glyphFilter);
        if (!attention) {
            base.clearShadowLayer();
        }
    }

    boolean overlayPressed(boolean touch) {
        return !muted && (keyDown || touch);
    }

    boolean isPttPressed(View button) {
        return overlayPressed(pressedPttButtons.contains(button));
    }

    void setPttPressed(View button, boolean pressed) {
        boolean changed = pressed ? pressedPttButtons.add(button) : pressedPttButtons.remove(button);
        if (!changed) {
            return;
        }
        button.invalidate();
        if (pttSettings.hapticFeedback) {
            performPttHaptic(button, pressed);
        }
    }

    static void performPttHaptic(View view, boolean active) {
        if (active) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        } else if (Build.VERSION.SDK_INT >= 27) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE);
        }
    }

    boolean drawConfiguredPtt(View button, Canvas canvas, boolean pressed) {
        if (pttSettings.style == PttButton.Style.CURRENT) {
            return false;
        }
        pttButton.draw(canvas, button.getWidth(), button.getHeight(), pttSettings.style,
                palette, pressed, 255, null);
        return true;
    }

    void updatePttOverlay(ImageView button) {
        Drawable icon = button.getDrawable();
        PttButton.Overlay overlay = null;
        if (icon != null) {
            if (icon instanceof PttButton.Overlay) {
                overlay = (PttButton.Overlay) icon;
            } else {
                overlay = new PttButton.Overlay(icon, pttButton, this);
                button.setImageDrawable(overlay);
            }
            overlay.configure(pttSettings.style, palette, pttSettings.idleOpacity);
        }
        boolean current = pttSettings.style == PttButton.Style.CURRENT;
        if (current) {
            GradientDrawable bg = shape(button, palette.control, palette.radius);
            if (palette.oled && palette.oledBorders) {
                bg.setStroke(dp(button, 1), palette.dialogOutline);
            }
            if (overlay != null) {
                bg.setAlpha(overlay.effectiveAlpha());
            }
            button.setBackground(bg);
        } else {
            button.setBackground(null);
        }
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

    private Drawable barBackground(View view, int fill, boolean borderTop, boolean borderBottom) {
        if ((palette.oled && !palette.oledBorders) || (!borderTop && !borderBottom)) {
            return new ColorDrawable(fill);
        }
        int line = Math.max(1, dp(view, 1));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{
                new ColorDrawable(palette.divider),
                new ColorDrawable(fill)
        });
        layers.setLayerInset(1, 0, borderTop ? line : 0, 0, borderBottom ? line : 0);
        layers.setPadding(0, 0, 0, 0);
        return layers;
    }

    private static void setBackgroundPreservingPadding(View view, Drawable background) {
        int start = view.getPaddingStart();
        int top = view.getPaddingTop();
        int end = view.getPaddingEnd();
        int bottom = view.getPaddingBottom();
        view.setBackground(background);
        view.setPaddingRelative(start, top, end, bottom);
    }

    private InsetDrawable bookmarkCard(View view, int fill) {
        int space = dp(view, 3);
        return new InsetDrawable(cardRipple(view, fill, palette.radius), 0, space, 0, space);
    }

    RippleDrawable cardRipple(View view, int fill, int radius) {
        GradientDrawable content = shape(view, fill, radius);
        if (palette.oled && palette.oledBorders) {
            content.setStroke(dp(view, 1), palette.dialogOutline);
        }
        return new RippleDrawable(palette.ripple, content, shape(view, Color.WHITE, radius));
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
        label.setTextSize(14 + appearance.density.textDelta);
    }

    void updateBoundClient(View item, ColorStateList originalColors) {
        TextView label = item.findViewById(Target.CLIENT_NAME);
        if (label.getCurrentTextColor() == originalColors.getDefaultColor()) {
            label.setTextColor(palette.secondary);
        }
    }

    void resetCall() {
        pressedPttButtons.clear();
        surfaces.clearOverlayPress();
        callState(false, false, false);
        updateStrips();
    }

    void callState(boolean talking, boolean micMuted, boolean hardware) {
        speaking = talking;
        muted = micMuted;
        keyDown = hardware;
        for (Map.Entry<View, Integer> item : layouts.entrySet()) {
            View view = item.getKey();
            if (view != null && item.getValue() == Target.CONNECTION)
                view.findViewById(Target.PTT).invalidate();
        }
        surfaces.refreshPtt();
    }

    void drawCallState(Canvas canvas, int width, int height) {
        if (!speaking && !muted) return;
        float size = Math.min(width, height);
        indicator.setStyle(Paint.Style.STROKE);
        indicator.setStrokeWidth(size * .045f);
        indicator.setColor(muted ? 0xffef5350 : 0xff36cd86);
        if (muted) canvas.drawLine(width/2f-size*.25f, height/2f-size*.25f,
                width/2f+size*.25f, height/2f+size*.25f, indicator);
        else canvas.drawCircle(width/2f, height/2f, size*.465f, indicator);
    }

    void updateStrips() {
        for (NetworkStrip strip : strips) strip.update();
    }

    void onStats(long id, int user) {
        for (NetworkStrip strip : strips) strip.receive(id, user);
    }

    View visibleChild(int layout, int id) {
        for (Map.Entry<View, Integer> item : layouts.entrySet()) {
            View root = item.getKey();
            if (item.getValue() == layout && root != null && root.isShown()) {
                return root.findViewById(id);
            }
        }
        return null;
    }
}
