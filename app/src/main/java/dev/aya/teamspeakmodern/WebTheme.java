package dev.aya.teamspeakmodern;

import android.webkit.WebView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

final class WebTheme {
    private static final String ASSET_URL = "file:///android_asset/";
    private static final String STYLE_ID = "teamspeak-modern-theme";
    private static final Pattern HEAD_END = Pattern.compile("</head>", Pattern.CASE_INSENSITIVE);
    private static final Pattern BODY_START = Pattern.compile("<body\\b", Pattern.CASE_INSENSITIVE);
    private static final Map<WebView, TrackedPage> TRACKED = new WeakHashMap<>();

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
                        if (html.contains("id=\"" + STYLE_ID + "\"")) {
                            return;
                        }
                        int id = view.getId();
                        if (id == Target.CHANNEL_DESCRIPTION || id == Target.LICENSE_PAGE) {
                            boolean channelDescription = id == Target.CHANNEL_DESCRIPTION;
                            TRACKED.put(view, new TrackedPage(
                                    (String) param.args[0], html, (String) param.args[4], channelDescription));
                            param.args[1] = themedHtml(html, style.palette(), channelDescription);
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
                TRACKED.put(view, new TrackedPage(url, html, url, false));
                view.loadDataWithBaseURL(url, themedHtml(html, style.palette(), false),
                        "text/html", "UTF-8", url);
                param.setResult(null);
            }
        });
    }

    static void refresh(ThemePalette palette) {
        for (Map.Entry<WebView, TrackedPage> entry : TRACKED.entrySet()) {
            WebView view = entry.getKey();
            TrackedPage page = entry.getValue();
            if (view == null || page == null) {
                continue;
            }
            final String css = buildCss(palette, page.channelDescription);
            final String script = buildUpdateScript(css);
            final String updatedHtml = themedHtml(page.rawHtml, palette, page.channelDescription);
            view.post(() -> {
                if (!view.isAttachedToWindow()) {
                    return;
                }
                try {
                    if (view.getSettings().getJavaScriptEnabled()) {
                        view.evaluateJavascript(script, null);
                    } else {
                        view.loadDataWithBaseURL(page.baseUrl, updatedHtml,
                                "text/html", "UTF-8", page.historyUrl);
                    }
                } catch (Throwable ignored) {
                    // Ignore detached or destroyed WebView instances.
                }
            });
        }
    }

    static String themedHtml(String html, ThemePalette palette, boolean channelDescription) {
        String styleTag = "<style id=\"" + STYLE_ID + "\">"
                + buildCss(palette, channelDescription) + "</style>";
        Matcher head = HEAD_END.matcher(html);
        if (head.find()) {
            int end = head.start();
            return html.substring(0, end) + styleTag + html.substring(end);
        }
        Matcher opening = BODY_START.matcher(html);
        if (opening.find()) {
            int body = opening.start();
            return html.substring(0, body) + "<head>" + styleTag + "</head>" + html.substring(body);
        }
        return styleTag + html;
    }

    static String buildCss(ThemePalette palette, boolean channelDescription) {
        String text = cssColor(palette.text);
        String secondary = cssColor(palette.secondary);
        String accent = cssColor(palette.accent);
        String card = cssColor(palette.card);
        String divider = cssColor(palette.divider);

        StringBuilder css = new StringBuilder();
        css.append("html{color-scheme:").append(palette.light ? "light" : "dark").append(";}");
        css.append("html,body{background-color:")
                .append(channelDescription ? "transparent" : cssColor(palette.surface))
                .append(" !important;color:").append(text)
                .append(" !important;font-family:system-ui,-apple-system,sans-serif;")
                .append("line-height:1.5;word-wrap:break-word;overflow-wrap:anywhere;}");
        css.append("a:any-link{color:").append(accent).append(" !important;}");
        css.append("img{max-width:100% !important;height:auto !important;border-radius:8px;}");
        css.append("hr{border:none !important;border-top:1px solid ").append(divider)
                .append(" !important;margin:12px 0 !important;}");
        css.append("pre,code{background-color:").append(card).append(" !important;color:")
                .append(text).append(" !important;border-radius:6px;padding:2px 5px;}");
        css.append("pre{padding:10px 12px !important;overflow-x:auto !important;}");
        css.append("blockquote{border-left:3px solid ").append(accent)
                .append(" !important;margin:8px 0 !important;padding:4px 12px !important;color:")
                .append(secondary).append(" !important;}");
        css.append("table{border-collapse:collapse !important;max-width:100% !important;}");
        css.append("th,td{border:1px solid ").append(divider)
                .append(" !important;padding:6px 8px !important;}");

        if (channelDescription) {
            css.append("#channeldescription{color:").append(text).append(" !important;}");
            if (!palette.light) {
                css.append("font[color='#000000' i],font[color='#000' i],font[color='black' i],")
                        .append("[style='color:#000000' i],[style='color:#000000;' i],")
                        .append("[style='color:#000' i],[style='color:#000;' i],")
                        .append("[style='color: #000000' i],[style='color: #000000;' i],")
                        .append("[style='color:black' i],[style='color:black;' i],")
                        .append("[style='color: black' i],[style='color: black;' i],")
                        .append("[style='color:rgb(0,0,0)' i],[style='color: rgb(0, 0, 0);' i]")
                        .append("{color:").append(text).append(" !important;}");
            } else {
                css.append("font[color='#ffffff' i],font[color='#fff' i],font[color='white' i],")
                        .append("[style='color:#ffffff' i],[style='color:#ffffff;' i],")
                        .append("[style='color:#fff' i],[style='color:#fff;' i],")
                        .append("[style='color: #ffffff' i],[style='color: #ffffff;' i],")
                        .append("[style='color:white' i],[style='color:white;' i],")
                        .append("[style='color: white' i],[style='color: white;' i]")
                        .append("{color:").append(text).append(" !important;}");
            }
        } else {
            css.append("body :where(p,span,td,th,li,pre,code,div,strong,b,h1,h2,h3,h4,h5,h6)")
                    .append("{color:").append(text).append(" !important;}");
        }
        return css.toString();
    }

    static String buildUpdateScript(String css) {
        return "(function(){var s=document.getElementById('" + STYLE_ID + "');"
                + "if(!s){s=document.createElement('style');s.id='" + STYLE_ID + "';"
                + "(document.head||document.documentElement).appendChild(s);}"
                + "s.textContent='" + escapeJs(css) + "';})();";
    }

    static String escapeJs(String raw) {
        StringBuilder out = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '\\':
                    out.append("\\\\");
                    break;
                case '\'':
                    out.append("\\'");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case 0x2028:
                    out.append("\\u2028");
                    break;
                case 0x2029:
                    out.append("\\u2029");
                    break;
                default:
                    out.append(c);
                    break;
            }
        }
        return out.toString();
    }

    private static String cssColor(int color) {
        return String.format(Locale.ROOT, "#%06x", color & 0x00ffffff);
    }

    private static final class TrackedPage {
        final String baseUrl;
        final String rawHtml;
        final String historyUrl;
        final boolean channelDescription;

        TrackedPage(String baseUrl, String rawHtml, String historyUrl, boolean channelDescription) {
            this.baseUrl = baseUrl;
            this.rawHtml = rawHtml;
            this.historyUrl = historyUrl;
            this.channelDescription = channelDescription;
        }
    }
}
