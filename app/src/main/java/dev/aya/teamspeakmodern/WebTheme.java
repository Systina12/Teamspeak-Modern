package dev.aya.teamspeakmodern;

import android.webkit.WebView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

final class WebTheme {
    private static final String ASSET_URL = "file:///android_asset/";
    private static final Pattern HEAD_END = Pattern.compile("</head>", Pattern.CASE_INSENSITIVE);
    private static final Pattern BODY_START = Pattern.compile("<body\\b", Pattern.CASE_INSENSITIVE);

    private WebTheme() {}

    static void install(TeamSpeakStyle style) {
        XposedHelpers.findAndHookMethod(WebView.class, "loadDataWithBaseURL",
                String.class, String.class, String.class, String.class, String.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        WebView view = (WebView) param.thisObject;
                        String html = (String) param.args[1];
                        if (html == null || html.isEmpty() || !"text/html".equals(param.args[2])) {
                            return;
                        }
                        int id = view.getId();
                        if (id == Target.CHANNEL_DESCRIPTION || id == Target.LICENSE_PAGE) {
                            param.args[1] = themedHtml(html, style.palette(), id == Target.CHANNEL_DESCRIPTION);
                        }
                    }
                });

        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                if (url == null || !url.startsWith(ASSET_URL) || !url.endsWith(".html")) {
                    return;
                }
                String asset = url.substring(ASSET_URL.length());
                if (!asset.startsWith("copyright/") && !asset.startsWith("welcome_screen/")) {
                    return;
                }
                WebView view = (WebView) param.thisObject;
                String html;
                try (InputStream stream = view.getContext().getAssets().open(asset)) {
                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    byte[] bytes = new byte[4096];
                    int count;
                    while ((count = stream.read(bytes)) != -1) {
                        buffer.write(bytes, 0, count);
                    }
                    html = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
                } catch (IOException missingAsset) {
                    return;
                }
                view.loadDataWithBaseURL(url, themedHtml(html, style.palette(), false),
                        "text/html", "UTF-8", url);
                param.setResult(null);
            }
        });
    }

    static String themedHtml(String html, ThemePalette palette, boolean channelDescription) {
        String text = cssColor(palette.text);
        String accent = cssColor(palette.accent);
        String css = "<style id=\"teamspeak-modern-theme\">"
                + "html{color-scheme:" + (palette.light ? "light" : "dark") + ";}"
                + "html,body{background-color:"
                + (channelDescription ? "transparent" : cssColor(palette.surface))
                + " !important;color:" + text + " !important;}"
                + "a:any-link{color:" + accent + " !important;}"
                + (channelDescription
                        ? "#channeldescription{color:" + text + " !important;}"
                        : "body :where(p,span,td,li,pre,div,strong,b,h1,h2,h3,h4,h5,h6)"
                                + "{color:" + text + " !important;}")
                + "</style>";
        Matcher head = HEAD_END.matcher(html);
        if (head.find()) {
            int end = head.start();
            return html.substring(0, end) + css + html.substring(end);
        }
        Matcher opening = BODY_START.matcher(html);
        if (opening.find()) {
            int body = opening.start();
            return html.substring(0, body) + "<head>" + css + "</head>" + html.substring(body);
        }
        return css + html;
    }

    private static String cssColor(int color) {
        return String.format(Locale.ROOT, "#%06x", color & 0x00ffffff);
    }
}
