package dev.aya.teamspeakmodern;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class ModuleStrings {
    private static final String ENGLISH = "en";
    private static final Pattern ASSET = Pattern.compile("assets/module-languages/([a-zA-Z0-9-]+)\\.xml");

    private final Map<String, Map<String, String>> languages = new HashMap<>();
    private String selectedTag = ENGLISH;

    void load(ZipFile apk) throws IOException, XmlPullParserException {
        for (ZipEntry entry : Collections.list(apk.entries())) {
            Matcher file = ASSET.matcher(entry.getName());
            if (!file.matches()) {
                continue;
            }
            Map<String, String> vocabulary = new HashMap<>();
            try (InputStream input = apk.getInputStream(entry)) {
                XmlPullParser parser = Xml.newPullParser();
                parser.setInput(input, "UTF-8");
                for (int event = parser.next(); event != XmlPullParser.END_DOCUMENT; event = parser.next()) {
                    if (event == XmlPullParser.START_TAG && "string".equals(parser.getName())) {
                        String key = parser.getAttributeValue(null, "name");
                        vocabulary.put(key, parser.nextText());
                    }
                }
            }
            languages.put(file.group(1), vocabulary);
        }
    }

    void select(String tag) {
        selectedTag = tag;
    }

    String text(String key, Object... args) {
        Map<String, String> english = languages.getOrDefault(ENGLISH, Collections.emptyMap());
        Map<String, String> selected = languages.getOrDefault(selectedTag, english);
        String value = selected.getOrDefault(key, english.getOrDefault(key, key));
        return args.length == 0 ? value : String.format(Locale.ROOT, value, args);
    }
}
