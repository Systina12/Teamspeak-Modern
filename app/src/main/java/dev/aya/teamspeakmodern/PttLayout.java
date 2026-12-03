package dev.aya.teamspeakmodern;

import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;

import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.XposedHelpers;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;

final class PttLayout {
    private final Map<View, Boolean> observedConnections = new WeakHashMap<>();
    private final Map<View, Bitmap> stockIcons = new WeakHashMap<>();
    private final Map<ImageView, FloatingWindow> floatingWindows = new WeakHashMap<>();

    void rememberIcon(View button, Bitmap bitmap) {
        stockIcons.put(button, bitmap);
    }

    void applyBookmarks(View root, int percent) {
        int size = PttSettings.scale(dp(root, 48), percent);
        resize(root.findViewById(Target.ADD_BOOKMARK), size);
        resize(root.findViewById(Target.ADD_FOLDER), size);
    }

    void applyConnection(View root, PttSettings settings) {
        View bar = root.findViewById(Target.BOTTOM_BAR);
        View ptt = root.findViewById(Target.PTT);
        View chat = root.findViewById(Target.VOICE_CHAT);
        View mic = root.findViewById(Target.MIC_MUTE);
        View sound = root.findViewById(Target.SOUND_MUTE);
        View subscribe = root.findViewById(Target.SUBSCRIBE);

        int size = PttSettings.scale(dp(root, 48), settings.barSize);
        int availableDp = root.getResources().getConfiguration().screenWidthDp;
        if (availableDp > 32) {
            size = Math.max(2, Math.min(size, dp(root, availableDp - 32) / 4));
        }
        resize(chat, size);
        resize(mic, size);
        resize(sound, size);
        resize(subscribe, size);
        resize(ptt, PttSettings.scale(dp(root, 85), settings.floatingSize));

        if (observedConnections.put(root, Boolean.TRUE) == null) {
            View.OnLayoutChangeListener position = (view, left, top, right, bottom, oldLeft,
                    oldTop, oldRight, oldBottom) -> placeFloatingButton(bar, mic, sound, ptt);
            bar.addOnLayoutChangeListener(position);
            mic.addOnLayoutChangeListener(position);
            sound.addOnLayoutChangeListener(position);
            ptt.addOnLayoutChangeListener(position);
        }
        placeFloatingButton(bar, mic, sound, ptt);
    }

    private void resize(View button, int size) {
        ViewGroup.LayoutParams params = button.getLayoutParams();
        if (params.width != size || params.height != size) {
            Bitmap stock = stockIcons.get(button);
            if (stock != null) {
                XposedHelpers.setObjectField(button, "v", stock);
            }
            params.width = size;
            params.height = size;
            button.setLayoutParams(params);
        }
        button.invalidate();
    }

    private static void placeFloatingButton(View bar, View mic, View sound, View ptt) {
        int translation = 0;
        if (bar.getWidth() > 0 && ptt.getWidth() > 0) {
            View left = mic.getLeft() < sound.getLeft() ? mic : sound;
            View right = left == mic ? sound : mic;
            View column = (View) bar.getParent();
            int offset = column.getLeft() + bar.getLeft();
            int gapStart = offset + left.getRight();
            int gapEnd = offset + right.getLeft();
            if (ptt.getLeft() < gapStart || ptt.getRight() > gapEnd) {
                int barTop = column.getTop() + bar.getTop();
                translation = Math.min(0, barTop - ptt.getBottom() - dp(ptt, 4));
            }
        }
        if (ptt.getTranslationY() != translation) {
            ptt.setTranslationY(translation);
        }
    }

    void trackOverlay(ImageView view, WindowManager manager, WindowManager.LayoutParams params) {
        floatingWindows.put(view, new FloatingWindow(manager, params));
    }

    void resizeOverlay(ImageView view, int percent) {
        FloatingWindow window = floatingWindows.get(view);
        if (window == null || view.getDrawable() == null) {
            return;
        }
        int width = percent == PttSettings.DEFAULT_SIZE ? window.originalWidth
                : Math.max(1, PttSettings.scale(view.getDrawable().getIntrinsicWidth(), percent));
        int height = percent == PttSettings.DEFAULT_SIZE ? window.originalHeight
                : Math.max(1, PttSettings.scale(view.getDrawable().getIntrinsicHeight(), percent));
        if (width == window.params.width && height == window.params.height) {
            return;
        }
        window.params.width = width;
        window.params.height = height;
        if (view.isAttachedToWindow()) {
            window.manager.updateViewLayout(view, window.params);
        }
    }

    private static final class FloatingWindow {
        final WindowManager manager;
        final WindowManager.LayoutParams params;
        final int originalWidth;
        final int originalHeight;

        FloatingWindow(WindowManager manager, WindowManager.LayoutParams params) {
            this.manager = manager;
            this.params = params;
            originalWidth = params.width;
            originalHeight = params.height;
        }
    }
}
