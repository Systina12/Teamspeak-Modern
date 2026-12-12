package dev.aya.teamspeakmodern;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.webkit.WebView;
import android.widget.AbsListView;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Map;
import java.util.WeakHashMap;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.shape;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.text;

final class NativeSurfaces {
    enum Surface {
        PAGE, SETTINGS, DIALOG, POPUP, PTT_OVERLAY
    }

    private final TeamSpeakStyle style;
    private final Class<?> preferenceRow;
    private final Map<View, Surface> roots = new WeakHashMap<>();
    private final Map<View, ThemePalette> painted = new WeakHashMap<>();
    private final Map<TextView, Integer> originalTextColors = new WeakHashMap<>();
    private final Map<Window, Rect> dialogs = new WeakHashMap<>();
    private final Map<PopupWindow, Rect> popups = new WeakHashMap<>();

    NativeSurfaces(TeamSpeakStyle style, Class<?> preferenceRow) {
        this.style = style;
        this.preferenceRow = preferenceRow;
    }

    void attach(View root, Surface surface) {
        if (root == null || style.hasOwnLayout(root)) {
            return;
        }
        if (roots.put(root, surface) == null) {
            ViewObserver observer = new ViewObserver(root);
            root.addOnAttachStateChangeListener(observer);
            if (root.isAttachedToWindow()) {
                observer.onViewAttachedToWindow(root);
            }
        }
        renderRoot(root, surface);
    }

    void attachDialog(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null || style.isSettingsWindow(window)) {
            return;
        }
        dialogs.computeIfAbsent(window, current -> current.isFloating()
                ? DialogChrome.paddingOf(current.getDecorView().getBackground()) : new Rect());
        paintDialog(window);
        attach(window.getDecorView(), Surface.DIALOG);
    }

    void attachPopup(PopupWindow popup) {
        View root = popup.getContentView();
        if (root == null || !Target.PACKAGE.equals(root.getContext().getPackageName())) {
            return;
        }
        popups.computeIfAbsent(popup, current -> DialogChrome.paddingOf(current.getBackground()));
        paintPopup(popup);
        attach(root, Surface.POPUP);
    }

    void refresh() {
        for (Window window : dialogs.keySet()) {
            if (window != null) {
                paintDialog(window);
            }
        }
        for (PopupWindow popup : popups.keySet()) {
            if (popup != null) {
                paintPopup(popup);
            }
        }
        for (Map.Entry<View, Surface> entry : roots.entrySet()) {
            View root = entry.getKey();
            if (root != null) {
                renderRoot(root, entry.getValue());
            }
        }
    }

    private void paintDialog(Window window) {
        View decor = window.getDecorView();
        if (Build.VERSION.SDK_INT >= 29) {
            decor.setForceDarkAllowed(false);
        }
        // Install the frame on the Window so the original theme cannot supply its panel color.
        window.setBackgroundDrawable(DialogChrome.panel(
                decor, style.palette(), dialogs.get(window), window.isFloating()));
        style.applyBarAppearance(window);
    }

    private void paintPopup(PopupWindow popup) {
        View root = popup.getContentView();
        if (root == null) {
            return;
        }
        Drawable frame = DialogChrome.panel(root, style.palette(), popups.get(popup), true);
        popup.setBackgroundDrawable(frame);
        if (popup.isShowing() && root.getParent() instanceof View) {
            setBackground((View) root.getParent(), frame);
        }
    }

    private void renderRoot(View root, Surface surface) {
        if (painted.get(root) != style.palette()) {
            ThemePalette p = style.palette();
            if (surface == Surface.PAGE || surface == Surface.SETTINGS) {
                root.setBackgroundColor(p.background);
            }
            if (surface == Surface.SETTINGS && root instanceof ScrollView) {
                View list = ((ScrollView) root).getChildAt(0);
                TeamSpeakStyle.pad(list, 12, 0);
            }
            if (surface == Surface.PTT_OVERLAY) {
                style.updatePttOverlay((ImageView) root);
            }
        }
        walk(root, surface);
    }

    private void walk(View view, Surface surface) {
        if (style.hasOwnLayout(view) || view instanceof SettingsDialog.Entry) {
            return;
        }
        if (painted.get(view) != style.palette()) {
            paint(view, surface);
            painted.put(view, style.palette());
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                Surface childSurface = roots.get(child);
                if (childSurface == null) {
                    walk(child, surface);
                }
            }
        }
    }

    private void paint(View view, Surface surface) {
        ThemePalette p = style.palette();
        if (surface == Surface.DIALOG && view instanceof ViewGroup
                && DialogChrome.isContainer(view.getId())) {
            setBackground(view, null);
        }

        int id = view.getId();
        if (surface == Surface.DIALOG && id == Target.AUDIO_SCROLL && view instanceof ScrollView) {
            DialogChrome.styleAudioBody((ScrollView) view);
        } else if (surface == Surface.DIALOG && id >= Target.AUDIO_ROWS_FIRST
                && id <= Target.AUDIO_ROWS_LAST && view instanceof LinearLayout) {
            DialogChrome.styleAudioRow((LinearLayout) view);
        }

        if (view instanceof TextView) {
            paintText((TextView) view, surface, p);
        } else if (view instanceof SeekBar) {
            SeekBar seek = (SeekBar) view;
            seek.setProgressTintList(ColorStateList.valueOf(p.accent));
            seek.setThumbTintList(ColorStateList.valueOf(p.accent));
            seek.setProgressBackgroundTintList(ColorStateList.valueOf(p.outline));
        } else if (view instanceof ProgressBar) {
            ProgressBar progress = (ProgressBar) view;
            progress.setIndeterminateTintList(ColorStateList.valueOf(p.accent));
            progress.setProgressTintList(ColorStateList.valueOf(p.accent));
        } else if (view instanceof Spinner) {
            DialogChrome.styleSpinner((Spinner) view, p);
        } else if (view instanceof ImageButton) {
            ((ImageButton) view).setColorFilter(p.glyphFilter);
            setBackground(view, style.ripple(view, Color.TRANSPARENT, p.radius));
        } else if (view instanceof ImageView && surface == Surface.POPUP) {
            ((ImageView) view).setColorFilter(p.glyphFilter);
        } else if (view instanceof AbsListView) {
            if (surface == Surface.DIALOG || surface == Surface.POPUP) {
                setBackground(view, null);
            }
            ((AbsListView) view).setSelector(style.ripple(view, Color.TRANSPARENT, p.radius));
        } else if (view instanceof WebView) {
            view.setBackgroundColor(surface == Surface.DIALOG ? p.dialog : p.background);
        } else if (view instanceof ViewGroup && isSettingRow((ViewGroup) view)) {
            paintSettingRow((ViewGroup) view, p);
        } else if (!roots.containsKey(view)) {
            paintNeutralBackground(view, surface, p);
        }
    }

    private void paintText(TextView view, Surface surface, ThemePalette p) {
        if (view.getClass().getName().equals(Target.PACKAGE + ".settings.s")) {
            view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT);
            view.setBackgroundColor(Color.TRANSPARENT);
            view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            view.setPaddingRelative(dp(view, 12), dp(view, 16), dp(view, 12), dp(view, 7));
            text(view, p.accent, 13, true);
            if (Build.VERSION.SDK_INT >= 28) {
                view.setAccessibilityHeading(true);
            }
            return;
        }

        int original = originalTextColors.computeIfAbsent(view,
                label -> label.getTextColors().getDefaultColor());
        int foreground = p.text;
        if (Color.red(original) > Color.green(original) + 40
                && Color.red(original) > Color.blue(original) + 35) {
            foreground = p.light ? 0xffa41919 : 0xffffb4ab;
        }
        if (isDialogTitle(view, surface)) {
            text(view, p.text, 20, true);
            if (view.getId() == Target.CUSTOM_ALERT_TITLE) {
                view.setPaddingRelative(dp(view, 20), dp(view, 20), dp(view, 20), dp(view, 12));
            }
            return;
        }

        int id = view.getId();
        if (surface == Surface.DIALOG && id >= Target.AUDIO_LABEL_FIRST && id <= Target.AUDIO_LABEL_LAST) {
            text(view, p.secondary, 13, true);
            return;
        }

        view.setTextColor(tint(foreground, p));
        view.setLinkTextColor(p.accent);

        if (view instanceof EditText) {
            view.setHintTextColor(p.secondary);
            paintInput(view, p);
        } else if (view instanceof CompoundButton) {
            CompoundButton button = (CompoundButton) view;
            button.setButtonTintList(checkTint(p));
            if (button instanceof Switch) {
                Switch toggle = (Switch) button;
                toggle.setThumbTintList(checkTint(p));
                toggle.setTrackTintList(ColorStateList.valueOf(p.control));
            }
        } else if (view instanceof Button) {
            view.setAllCaps(false);
            view.setMinHeight(dp(view, 44));
            view.setBackgroundTintList(null);
            boolean dismiss = "tag_cancel_button".equals(view.getTag()) || view.getId() == android.R.id.button2;
            int fill = surface == Surface.DIALOG && dismiss ? p.dialog : p.control;
            setBackground(view, new InsetDrawable(style.ripple(view, fill, p.radius),
                    0, dp(view, 2), 0, dp(view, 2)));
            if (surface == Surface.DIALOG) {
                DialogChrome.spaceAction(view);
                if (dismiss) {
                    view.setTextColor(tint(p.accent, p));
                }
            }
            tintCompoundIcons(view, p);
        } else if (view instanceof CheckedTextView) {
            ((CheckedTextView) view).setCheckMarkTintList(checkTint(p));
        }

        if (view.getParent() instanceof Spinner) {
            DialogChrome.styleSelection(view);
        }
        if (surface == Surface.POPUP && !(view instanceof EditText)) {
            view.setMinHeight(dp(view, 44));
        }
    }

    private boolean isSettingRow(ViewGroup row) {
        if (preferenceRow.isInstance(row)) {
            return true;
        }
        String name = row.getClass().getName();
        return name.equals(Target.PACKAGE + ".settings.CustomElementCheckBox")
                || name.equals(Target.PACKAGE + ".settings.t")
                || name.equals(Target.PACKAGE + ".settings.badges.x");
    }

    private void paintSettingRow(ViewGroup row, ThemePalette p) {
        Appearance.Density density = style.appearance().density;
        int space = dp(row, 2);
        setBackground(row, new InsetDrawable(style.cardRipple(row, p.card, p.radius), 0, space, 0, space));
        row.setMinimumHeight(dp(row, density.scaleDp(54)));
        if (preferenceRow.isInstance(row)
                || row.getClass().getName().equals(Target.PACKAGE + ".settings.CustomElementCheckBox")
                || row.getClass().getName().equals(Target.PACKAGE + ".settings.t")) {
            TeamSpeakStyle.pad(row, 14, density.scaleDp(10));
        }
        int trailingControl = moveCheckboxToEnd(row);
        boolean first = true;
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (child instanceof TextView && !(child instanceof Button)) {
                TextView label = (TextView) child;
                if (trailingControl != View.NO_ID) {
                    RelativeLayout.LayoutParams size = (RelativeLayout.LayoutParams) label.getLayoutParams();
                    int gap = dp(row, 12);
                    if (size.getRule(RelativeLayout.START_OF) != trailingControl
                            || size.getRule(RelativeLayout.ALIGN_PARENT_START) == 0
                            || size.getMarginEnd() != gap) {
                        size.addRule(RelativeLayout.ALIGN_PARENT_START);
                        size.addRule(RelativeLayout.START_OF, trailingControl);
                        size.setMarginEnd(gap);
                        label.setLayoutParams(size);
                    }
                    label.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                    label.setGravity(Gravity.START | (label.getGravity() & Gravity.VERTICAL_GRAVITY_MASK));
                }
                originalTextColors.putIfAbsent(label, label.getTextColors().getDefaultColor());
                text(label, first ? p.text : p.secondary,
                        first ? 16 + density.textDelta : 13, first);
                if (!first) {
                    label.setTypeface(Typeface.DEFAULT);
                }
                painted.put(label, p);
                if (isWarning(label)) {
                    label.setTextColor(p.light ? 0xffa41919 : 0xffffb4ab);
                }
                first = false;
            }
        }
    }

    private static int moveCheckboxToEnd(ViewGroup row) {
        if (!row.getClass().getName().equals(Target.PACKAGE + ".settings.CustomElementCheckBox")) {
            return View.NO_ID;
        }
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (child instanceof CompoundButton) {
                if (child.getId() == View.NO_ID) {
                    child.setId(View.generateViewId());
                }
                RelativeLayout.LayoutParams size = (RelativeLayout.LayoutParams) child.getLayoutParams();
                if (size.getRule(RelativeLayout.ALIGN_PARENT_END) == 0) {
                    size.removeRule(RelativeLayout.ALIGN_PARENT_RIGHT);
                    size.addRule(RelativeLayout.ALIGN_PARENT_END);
                    size.addRule(RelativeLayout.CENTER_VERTICAL);
                    child.setLayoutParams(size);
                }
                return child.getId();
            }
        }
        return View.NO_ID;
    }

    private boolean isWarning(TextView label) {
        Integer color = originalTextColors.get(label);
        return color != null && Color.red(color) > Color.green(color) + 40
                && Color.red(color) > Color.blue(color) + 35;
    }

    private static boolean isDialogTitle(TextView view, Surface surface) {
        return view.getId() == Target.ALERT_TITLE || view.getId() == Target.CUSTOM_ALERT_TITLE
                || surface == Surface.DIALOG && view.getId() == android.R.id.title;
    }

    private static void paintInput(TextView input, ThemePalette p) {
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focus = shape(input, p.card, p.radius);
        focus.setStroke(dp(input, 1), p.accent);
        GradientDrawable rest = shape(input, p.card, p.radius);
        rest.setStroke(dp(input, 1), p.outline);
        states.addState(new int[]{android.R.attr.state_focused}, focus);
        states.addState(new int[0], rest);
        input.setBackgroundTintList(null);
        setBackground(input, states);
        input.setMinHeight(dp(input, 44));
        TeamSpeakStyle.pad(input, 12, 8);
    }

    private static void paintNeutralBackground(View view, Surface surface, ThemePalette p) {
        Drawable background = view.getBackground();
        if (!(background instanceof ColorDrawable)) {
            return;
        }
        int color = ((ColorDrawable) background).getColor();
        int max = Math.max(Color.red(color), Math.max(Color.green(color), Color.blue(color)));
        int min = Math.min(Color.red(color), Math.min(Color.green(color), Color.blue(color)));
        if (Color.alpha(color) == 0 || max - min > 30) {
            return;
        }
        boolean thin = view.getLayoutParams() != null && view.getLayoutParams().height > 0
                && view.getLayoutParams().height <= dp(view, 2);
        if (thin || view instanceof ViewGroup) {
            int fill = surface == Surface.DIALOG || surface == Surface.POPUP ? p.dialog : p.surface;
            background.mutate().setTint(thin ? p.outline : fill);
        }
    }

    private static void tintCompoundIcons(TextView view, ThemePalette p) {
        for (Drawable drawable : view.getCompoundDrawablesRelative()) {
            if (drawable != null) {
                drawable.mutate().setColorFilter(p.glyphFilter);
            }
        }
    }

    private static ColorStateList tint(int foreground, ThemePalette p) {
        return new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{p.outline, foreground});
    }

    private static ColorStateList checkTint(ThemePalette p) {
        return new ColorStateList(new int[][]{
                {-android.R.attr.state_enabled}, {android.R.attr.state_checked}, {}
        }, new int[]{p.outline, p.accent, p.secondary});
    }

    private static void setBackground(View view, Drawable background) {
        int start = view.getPaddingStart();
        int top = view.getPaddingTop();
        int end = view.getPaddingEnd();
        int bottom = view.getPaddingBottom();
        view.setBackground(background);
        view.setPaddingRelative(start, top, end, bottom);
    }

    private final class ViewObserver implements View.OnAttachStateChangeListener,
            ViewTreeObserver.OnGlobalLayoutListener {
        private final View root;
        private ViewTreeObserver observer;

        ViewObserver(View root) {
            this.root = root;
        }

        @Override
        public void onViewAttachedToWindow(View ignored) {
            observer = root.getViewTreeObserver();
            observer.addOnGlobalLayoutListener(this);
        }

        @Override
        public void onViewDetachedFromWindow(View ignored) {
            if (observer != null && observer.isAlive()) {
                observer.removeOnGlobalLayoutListener(this);
            }
            observer = null;
        }

        @Override
        public void onGlobalLayout() {
            Surface surface = roots.get(root);
            if (surface != null) {
                renderRoot(root, surface);
            }
        }
    }

    void clearOverlayPress() {
        for (Map.Entry<View, Surface> item : roots.entrySet()) {
            View view = item.getKey();
            if (item.getValue() != Surface.PTT_OVERLAY || !(view instanceof ImageView)) continue;
            android.graphics.drawable.Drawable icon = ((ImageView) view).getDrawable();
            if (icon instanceof PttButton.Overlay) ((PttButton.Overlay) icon).setActive(false);
        }
    }

    void refreshPtt() {
        for (Map.Entry<View, Surface> item : roots.entrySet()) {
            if (item.getValue() == Surface.PTT_OVERLAY && item.getKey() != null)
                style.updatePttOverlay((ImageView) item.getKey());
        }
    }
}
