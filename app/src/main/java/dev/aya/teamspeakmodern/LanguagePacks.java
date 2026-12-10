package dev.aya.teamspeakmodern;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;

import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

final class LanguagePacks {
    private static final Pattern ASSET = Pattern.compile("assets/languages/([a-zA-Z0-9-]+)\\.xml");
    private static final Pattern NAME = Pattern.compile("<lng>([^<]+)</lng>");

    private final Map<String, Pack> packs;
    private final ModuleStrings strings;
    private String selectedTag;

    private LanguagePacks(Map<String, Pack> packs, ModuleStrings strings) {
        this.packs = packs;
        this.strings = strings;
    }

    static ModuleStrings install(ClassLoader loader, String modulePath) {
        ModuleStrings strings = new ModuleStrings();
        Map<String, Pack> packs = readPacks(modulePath, strings);
        new LanguagePacks(packs, strings).hook(loader);
        return strings;
    }

    private static Map<String, Pack> readPacks(String modulePath, ModuleStrings strings) {
        Map<String, Pack> packs = new TreeMap<>();
        try (ZipFile apk = new ZipFile(modulePath)) {
            strings.load(apk);
            for (ZipEntry entry : Collections.list(apk.entries())) {
                Matcher file = ASSET.matcher(entry.getName());
                if (!file.matches()) {
                    continue;
                }

                StringBuilder xml = new StringBuilder();
                try (InputStreamReader reader = new InputStreamReader(
                        apk.getInputStream(entry), StandardCharsets.UTF_8)) {
                    char[] buffer = new char[4096];
                    int count;
                    while ((count = reader.read(buffer)) != -1) {
                        xml.append(buffer, 0, count);
                    }
                }
                Matcher name = NAME.matcher(xml);
                if (name.find()) {
                    packs.put(file.group(1), new Pack(name.group(1), xml.toString()));
                }
            }
        } catch (IOException | XmlPullParserException error) {
            XposedBridge.log("TeamSpeak Modern: could not read language packs: " + error);
        }
        return packs;
    }

    private void hook(ClassLoader loader) {
        XposedHelpers.findAndHookMethod("b5.c", loader, "l", Context.class, String.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String tag = (String) param.args[1];
                        Pack pack = packs.get(tag);
                        // TeamSpeak loads English first, then overlays the selected language.
                        selectedTag = pack == null ? null : tag;
                        strings.select(tag);
                        if (pack != null) {
                            param.setResult(pack.xml);
                        }
                    }
                });

        XposedHelpers.findAndHookMethod(Target.PACKAGE + ".settings.t0", loader, "k3",
                LayoutInflater.class, ViewGroup.class, Bundle.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if ("lang_tag".equals(XposedHelpers.getObjectField(param.thisObject, "a1"))) {
                            addOptions(param.thisObject, (LinearLayout) param.getResult());
                        }
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private void addOptions(Object dialog, LinearLayout content) {
        if (packs.isEmpty()) {
            return;
        }
        Spinner spinner = (Spinner) content.getChildAt(0);
        ArrayAdapter<String> labels = (ArrayAdapter<String>) spinner.getAdapter();
        // The original Save listener reads this map to resolve the selected label.
        Map<String, String> tags = (Map<String, String>) XposedHelpers.getObjectField(dialog, "e1");
        for (Map.Entry<String, Pack> entry : packs.entrySet()) {
            String name = entry.getValue().name;
            tags.put(name, entry.getKey());
            labels.add(name);
            if (entry.getKey().equals(selectedTag)) {
                spinner.setSelection(labels.getPosition(name));
            }
        }
    }

    private static final class Pack {
        final String name;
        final String xml;

        Pack(String name, String xml) {
            this.name = name;
            this.xml = xml;
        }
    }
}
