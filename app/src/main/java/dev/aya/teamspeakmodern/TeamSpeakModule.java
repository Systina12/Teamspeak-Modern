package dev.aya.teamspeakmodern;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.IXposedHookZygoteInit;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class TeamSpeakModule implements IXposedHookLoadPackage, IXposedHookZygoteInit {
    static final String VERSION_NAME = "1.0.0";
    private static final String PTT_CANCEL_EVENT = "teamspeakModernPttCancelEvent";

    private String modulePath;

    @Override
    public void initZygote(StartupParam startup) {
        modulePath = startup.modulePath;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam pkg) {
        if (!Target.PACKAGE.equals(pkg.packageName) || !Target.PACKAGE.equals(pkg.processName)) {
            return;
        }

        XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Context context = (Context) param.args[0];
                        PackageInfo info = context.getPackageManager()
                                .getPackageInfo(Target.PACKAGE, 0);
                        long version = Build.VERSION.SDK_INT >= 28
                                ? info.getLongVersionCode() : info.versionCode;
                        if (version == Target.VERSION) {
                            ModuleStrings strings = LanguagePacks.install(pkg.classLoader, modulePath);
                            TeamSpeakStyle style = new TeamSpeakStyle(context, strings);
                            install(pkg.classLoader, style);
                            ((Application) param.thisObject).registerComponentCallbacks(new ComponentCallbacks() {
                                @Override
                                public void onConfigurationChanged(Configuration next) {
                                    style.refresh();
                                }

                                @Override
                                public void onLowMemory() {}
                            });
                            XposedBridge.log("TeamSpeak Modern " + VERSION_NAME + ": UI hooks loaded for 3.4.9");
                        } else {
                            XposedBridge.log("TeamSpeak Modern " + VERSION_NAME + ": unsupported TeamSpeak build "
                                    + version + " (expected " + Target.VERSION + ")");
                        }
                    }
                });
    }

    private static void install(ClassLoader loader, TeamSpeakStyle style) {
        NativeSurfaces nativeSurfaces = style.initSurfaces(XposedHelpers.findClass(
                Target.PACKAGE + ".settings.j2", loader));
        XposedHelpers.findAndHookMethod(LayoutInflater.class, "inflate", int.class,
                ViewGroup.class, boolean.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        int layout = (int) param.args[0];
                        if (layout < Target.CHAT || layout > Target.MAIN
                                || !(param.getResult() instanceof View)) {
                            return;
                        }

                        View root = (View) param.getResult();
                        // For attachToRoot, inflate returns the parent. These layouts have one root.
                        if ((boolean) param.args[2] && root == param.args[1]) {
                            ViewGroup parent = (ViewGroup) root;
                            root = parent.getChildAt(parent.getChildCount() - 1);
                        }
                        if (root != null && Target.PACKAGE.equals(
                                root.getResources().getResourcePackageName(layout))) {
                            style.applyLayout(layout, root);
                        }
                    }
                });

        XposedHelpers.findAndHookMethod(View.class, "setBackgroundResource", int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (style.applyBoundBackground((View) param.thisObject, (int) param.args[0])) {
                            param.setResult(null);
                        }
                    }
                });

        XposedHelpers.findAndHookMethod(Target.ACTIVITY, loader, "onCreate", Bundle.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Activity activity = (Activity) param.thisObject;
                        View toolbar = activity.findViewById(Target.TOOLBAR);
                        if (toolbar != null) {
                            style.applyWindow(activity.getWindow());
                            style.tintToolbar(toolbar);
                            ViewGroup content = activity.findViewById(android.R.id.content);
                            for (int i = 0; i < content.getChildCount(); i++) {
                                nativeSurfaces.attach(content.getChildAt(i), NativeSurfaces.Surface.PAGE);
                            }
                        }
                    }
                });

        SettingsBackup.install(loader, style);
        hookSettings(loader, style);
        hookNativeWindows(loader, nativeSurfaces, style.pttLayout());
        WebTheme.install(style);
        hookToolbar(loader, style);
        hookChannelRowDefaults(loader);
        ChatTools.install(loader);
        XposedHelpers.findAndHookMethod("r4.h", loader, "r0", "r4.w", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                View bubble = (View) XposedHelpers.getObjectField(p.thisObject, "h0");
                if (p.args[0] == null) return;
                ChatTools.bind(bubble, p.args[0], style);
                if (bubble.getBackground() != null) return;
                int resource = (boolean) XposedHelpers.callMethod(p.args[0], "g")
                        ? Target.SYSTEM_MESSAGE : (boolean) XposedHelpers.callMethod(p.args[0], "f")
                        ? Target.OUTGOING : Target.INCOMING;
                style.applyBoundBackground(bubble, resource);
            }
        });
        hookClientText(loader, style);
        hookVoiceControls(loader, style);
        hookPttTouch(loader, Target.PACKAGE + ".p0", false, style);
        hookPttTouch(loader, "t4.n", true, style);
        XposedHelpers.findAndHookMethod("t4.m", loader, "onReceive", Context.class,
                android.content.Intent.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object owner = XposedHelpers.getObjectField(p.thisObject, "a");
                ImageView view = (ImageView) XposedHelpers.getObjectField(owner, "i");
                if (view.getDrawable() instanceof PttButton.Overlay) {
                    PttButton.Overlay icon = (PttButton.Overlay) view.getDrawable();
                    icon.setActive(XposedHelpers.getBooleanField(owner, "f"));
                    if (view.getBackground() != null) view.getBackground().setAlpha(icon.effectiveAlpha());
                }
            }
        });
        style.audioProcessing().install(loader);
        style.calls = new CallControls(loader, style);
        style.calls.install();
    }

    private static void hookSettings(ClassLoader loader, TeamSpeakStyle style) {
        XposedHelpers.findAndHookMethod(Target.SETTINGS, loader, "j3", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                LinearLayout list = (LinearLayout) XposedHelpers.getObjectField(param.thisObject, "a1");
                Context context = list.getContext();
                ModuleStrings strings = style.strings();
                SettingsDialog.Entry appearance = new SettingsDialog.Entry(context,
                        strings.text("appearance.title"),
                        () -> style.appearance().summary(context.getResources().getConfiguration(), strings),
                        () -> new AppearanceDialog(context, style).show());
                SettingsDialog.Entry ptt = new SettingsDialog.Entry(context,
                        strings.text("ptt.title"),
                        () -> PttSettingsDialog.summary(strings, style.pttSettings()),
                        () -> new PttSettingsDialog(context, style).show());
                SettingsDialog.Entry audio = new SettingsDialog.Entry(context,
                        strings.text("audio.title"),
                        () -> strings.text("audio.summary"),
                        () -> new AudioProcessingDialog(context, style).show());

                addSettingsEntry(list, style, appearance, 0, 12, 4);
                addSettingsEntry(list, style, ptt, 1, 4, 4);
                addSettingsEntry(list, style, audio, 2, 4, 4);
                addSettingsEntry(list, style, new SettingsDialog.Entry(context, strings.text("extras.title"),
                        () -> strings.text("extras.summary"), () -> new ExtrasDialog(context, style).show()),
                        3, 4, 12);
            }
        });
    }

    private static void addSettingsEntry(LinearLayout list, TeamSpeakStyle style,
                                         SettingsDialog.Entry entry, int index, int top, int bottom) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        size.setMargins(0, TeamSpeakStyle.dp(list, top), 0, TeamSpeakStyle.dp(list, bottom));
        list.addView(entry, index, size);
        style.addEntry(entry);
    }

    private static void hookNativeWindows(ClassLoader loader, NativeSurfaces nativeSurfaces,
                                          PttLayout pttLayout) {
        Class<?> fragmentClass = XposedHelpers.findClass("androidx.fragment.app.n", loader);
        Class<?> dialogFragment = XposedHelpers.findClass("androidx.fragment.app.d", loader);
        XposedHelpers.findAndHookMethod(fragmentClass, "D1",
                LayoutInflater.class, ViewGroup.class, Bundle.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object fragment = param.thisObject;
                        if (param.hasThrowable() || (dialogFragment.isInstance(fragment)
                                && XposedHelpers.callMethod(fragment, "Q2") != null)) {
                            return;
                        }
                        View root = (View) XposedHelpers.callMethod(fragment, "v0");
                        boolean settings = fragment.getClass().getName().equals(Target.SETTINGS);
                        nativeSurfaces.attach(root, settings ? NativeSurfaces.Surface.SETTINGS
                                : NativeSurfaces.Surface.PAGE);
                    }
                });

        XposedHelpers.findAndHookMethod(Dialog.class, "show", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Dialog dialog = (Dialog) param.thisObject;
                if (!param.hasThrowable() && Target.PACKAGE.equals(dialog.getContext().getPackageName())) {
                    nativeSurfaces.attachDialog(dialog);
                }
            }
        });

        XposedHelpers.findAndHookMethod(fragmentClass, "S1", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object fragment = param.thisObject;
                if (!param.hasThrowable() && dialogFragment.isInstance(fragment)) {
                    Dialog dialog = (Dialog) XposedHelpers.callMethod(fragment, "Q2");
                    if (dialog != null && dialog.isShowing()) {
                        nativeSurfaces.attachDialog(dialog);
                    }
                }
            }
        });

        XC_MethodHook popup = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                nativeSurfaces.attachPopup((PopupWindow) param.thisObject);
            }
        };
        XposedHelpers.findAndHookMethod(PopupWindow.class, "showAsDropDown",
                View.class, int.class, int.class, int.class, popup);
        XposedHelpers.findAndHookMethod(PopupWindow.class, "showAtLocation",
                View.class, int.class, int.class, int.class, popup);

        Class<?> session = XposedHelpers.findClass("u4.w", loader);
        XposedHelpers.findAndHookConstructor("t4.o", loader, Context.class, session,
                SharedPreferences.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object owner = param.thisObject;
                        ImageView overlay = (ImageView) XposedHelpers.getObjectField(owner, "i");
                        WindowManager manager = (WindowManager) XposedHelpers.getObjectField(owner, "h");
                        WindowManager.LayoutParams params =
                                (WindowManager.LayoutParams) XposedHelpers.getObjectField(owner, "j");
                        pttLayout.trackOverlay(overlay, manager, params);
                        nativeSurfaces.attach(overlay, NativeSurfaces.Surface.PTT_OVERLAY);
                    }
                });
    }

    private static void hookToolbar(ClassLoader loader, TeamSpeakStyle style) {
        XposedHelpers.findAndHookMethod("androidx.appcompat.widget.Toolbar", loader,
                "setNavigationIcon", Drawable.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        View view = (View) param.thisObject;
                        if (view.getId() == Target.TOOLBAR) {
                            style.tintToolbarIcon((Drawable) param.args[0]);
                        }
                    }
                });
        XposedHelpers.findAndHookMethod("e5.o", loader, "b", Menu.class, int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if ((int) param.args[1] == 2) {
                            ChannelNavigator.install((Menu) param.args[0], style);
                        }
                        MenuItem settings = ((Menu) param.args[0]).findItem(10001);
                        if (settings != null) {
                            style.tintToolbarIcon(settings.getIcon());
                        }
                    }
                });
    }

    private static void hookClientText(ClassLoader loader, TeamSpeakStyle style) {
        Class<?> channel = XposedHelpers.findClass("u4.b", loader);
        Class<?> client = XposedHelpers.findClass("u4.j", loader);
        XposedHelpers.findAndHookMethod("v4.l", loader, "r0", channel, client,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object holder = param.thisObject;
                        View item = (View) XposedHelpers.getObjectField(holder, "r");
                        ColorStateList initial = (ColorStateList)
                                XposedHelpers.getObjectField(holder, "e0");
                        style.updateBoundClient(item, initial);
                    }
                });
    }

    private static void hookChannelRowDefaults(ClassLoader loader) {
        XposedHelpers.findAndHookMethod(Target.PACKAGE + ".settings.o0", loader, "i3",
                String.class, String.class, int.class, int.class, int.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if ("client_height".equals(p.args[1])) p.args[2] = 36;
                if ("channel_height".equals(p.args[1])) p.args[2] = 40;
            }
        });
        Class<?> adapter = XposedHelpers.findClass("v4.u", loader);
        Class<?> session = XposedHelpers.findClass("u4.w", loader);
        Class<?> tree = XposedHelpers.findClass("v4.c", loader);
        XposedHelpers.findAndHookConstructor(adapter, session, tree, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object instance = param.thisObject;
                SharedPreferences preferences = (SharedPreferences)
                        XposedHelpers.getObjectField(instance, "h");
                if (!preferences.contains("client_height")) {
                    XposedHelpers.setIntField(instance, "o", 36);
                }
                if (!preferences.contains("channel_height")) {
                    XposedHelpers.setIntField(instance, "p", 40);
                }
            }
        });
    }

    private static void hookVoiceControls(ClassLoader loader, TeamSpeakStyle style) {
        Class<?> buttonClass = XposedHelpers.findClass(Target.FLOATING_BUTTON, loader);
        XC_MethodHook rememberIcon = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                View button = (View) param.thisObject;
                Bitmap bitmap = (Bitmap) XposedHelpers.getObjectField(button, "v");
                style.pttLayout().rememberIcon(button, bitmap);
            }
        };
        XposedHelpers.findAndHookMethod(buttonClass, "setDrawable", Drawable.class, rememberIcon);
        XposedHelpers.findAndHookMethod(buttonClass, "setBitmap", Bitmap.class, rememberIcon);
        XposedHelpers.findAndHookMethod(buttonClass, "onDraw", Canvas.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        View button = (View) param.thisObject;
                        boolean attention = XposedHelpers.getBooleanField(button, "x");
                        boolean ptt = button.getId() == Target.PTT;
                        boolean pttPressed = ptt && style.isPttPressed(button);
                        if (ptt && !attention
                                && style.drawConfiguredPtt(button, (Canvas) param.args[0], pttPressed)) {
                            param.setResult(null);
                            return;
                        }
                        Paint overlay = (Paint) XposedHelpers.getObjectField(button, "r");
                        Paint base = (Paint) XposedHelpers.getObjectField(button, "w");
                        Paint glyph = (Paint) XposedHelpers.getObjectField(button, "s");
                        boolean pressed = ptt ? pttPressed
                                : (button.isPressed() || overlay.getColor() == 0xff111111);
                        style.applyVoiceControl(overlay, base, glyph, pressed, attention);
                    }
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        View button = (View) param.thisObject;
                        if (button.getId() == Target.PTT)
                            style.drawCallState((Canvas) param.args[0], button.getWidth(), button.getHeight());
                    }
                });
    }

    private static void hookPttTouch(ClassLoader loader, String listener, boolean overlay, TeamSpeakStyle style) {
        XposedHelpers.findAndHookMethod(listener, loader, "onTouch", View.class, MotionEvent.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        MotionEvent event = (MotionEvent) param.args[1];
                        if (overlay && event.getActionMasked() == MotionEvent.ACTION_DOWN
                                && style.preferences().getBoolean("lock_overlay", false)) {
                            Object owner = XposedHelpers.getObjectField(param.thisObject, "A");
                            XposedHelpers.setLongField(owner, "d", 0);
                        }
                        if (event.getActionMasked() != MotionEvent.ACTION_CANCEL) {
                            return;
                        }
                        if (overlay) {
                            Object controller = XposedHelpers.getObjectField(param.thisObject, "A");
                            if (!XposedHelpers.getBooleanField(controller, "f")
                                    && !XposedHelpers.getBooleanField(controller, "e")) {
                                return;
                            }
                        }
                        // The stock listener releases transmission and ends a drag on ACTION_UP.
                        MotionEvent release = MotionEvent.obtain(event);
                        release.setAction(MotionEvent.ACTION_UP);
                        param.setObjectExtra(PTT_CANCEL_EVENT, event);
                        param.args[1] = release;
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        MotionEvent event = (MotionEvent) param.args[1];
                        int action = event.getActionMasked();
                        MotionEvent cancel = (MotionEvent) param.getObjectExtra(PTT_CANCEL_EVENT);
                        if (cancel != null) {
                            param.args[1] = cancel;
                            event.recycle();
                        }
                        if (param.hasThrowable()) {
                            return;
                        }
                        if (action != MotionEvent.ACTION_DOWN
                                && action != MotionEvent.ACTION_UP
                                && action != MotionEvent.ACTION_CANCEL) {
                            return;
                        }
                        View view = (View) param.args[0];
                        if (!overlay) {
                            if (view.getId() == Target.PTT) {
                                style.setPttPressed(view, action == MotionEvent.ACTION_DOWN);
                            }
                            return;
                        }
                        ImageView button = (ImageView) view;
                        if (button.getDrawable() instanceof PttButton.Overlay) {
                            Object controller = XposedHelpers.getObjectField(param.thisObject, "A");
                            boolean active = XposedHelpers.getBooleanField(controller, "f");
                            PttButton.Overlay drawable = (PttButton.Overlay) button.getDrawable();
                            boolean changed = drawable.setActive(active);
                            Drawable bg = button.getBackground();
                            if (bg != null) {
                                bg.setAlpha(drawable.effectiveAlpha());
                            }
                            if (changed && style.pttSettings().hapticFeedback) {
                                TeamSpeakStyle.performPttHaptic(button, active);
                            }
                        }
                    }
                });
    }
}
