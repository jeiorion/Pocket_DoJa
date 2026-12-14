package opendoja.android;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Translates the soft-key captions games set (終了, 戻る, ﾒﾆｭｰ...) into the
 * app's language, from assets/soft_labels.tsv. The table holds the captions
 * found most often in real games; anything else is shown as the game wrote
 * it. Half-width katakana is matched as full-width, and ♪ marks around a
 * caption are kept (♪ｵﾌ becomes ♪Off).
 */
final class SoftLabels {

    private static final String ASSET = "soft_labels.tsv";

    /** key -> one value per language column of the table. */
    private static Map<String, String[]> table;
    private static String[] columns;

    /** raw caption + column -> result, so drawing does not normalise every frame. */
    private static final Map<String, String> cache = new HashMap<>();

    private SoftLabels() {
    }

    /** The caption in the app's language, or the caption itself. */
    static String translate(Context context, String caption) {
        if (caption == null || caption.isEmpty()) {
            return caption;
        }
        Locale locale = context.getResources().getConfiguration().locale;
        String column = columnFor(locale);
        if (column == null) {
            return caption;
        }
        synchronized (SoftLabels.class) {
            String cacheKey = column + '\u0000' + caption;
            String cached = cache.get(cacheKey);
            if (cached != null) {
                return cached;
            }
            ensureLoaded(context);
            String result = lookup(caption, column);
            if (cache.size() > 256) {
                cache.clear();
            }
            cache.put(cacheKey, result);
            return result;
        }
    }

    /** The table column for a locale; null for Japanese, which keeps the original. */
    static String columnFor(Locale locale) {
        String lang = locale == null ? "en" : locale.getLanguage();
        switch (lang) {
            case "ja":
                return null;
            case "tl":
            case "fil":
                return "fil";
            case "in":
            case "id":
                return "ms";
            case "zh": {
                String script = locale.getScript();
                String country = locale.getCountry();
                boolean traditional = "Hant".equals(script) || "TW".equals(country)
                        || "HK".equals(country) || "MO".equals(country);
                return traditional ? "zh-TW" : "zh-CN";
            }
            case "es": case "fr": case "ko": case "ms": case "pl": case "pt":
            case "ru": case "ta": case "th": case "vi":
                return lang;
            default:
                return "en";
        }
    }

    /** The caption in {@code column}'s language, or the caption itself; needs the table loaded. */
    static String lookup(String caption, String column) {
        int col = indexOf(column);
        if (col < 0) {
            return caption;
        }
        String norm = Normalizer.normalize(caption, Normalizer.Form.NFKC).trim();
        // Keep ♪ marks (and spaces next to them) around the word: ♪ｵﾌ, ON♪.
        int start = 0;
        int end = norm.length();
        while (start < end && (norm.charAt(start) == '♪' || norm.charAt(start) == ' ')) {
            start++;
        }
        while (end > start && (norm.charAt(end - 1) == '♪' || norm.charAt(end - 1) == ' ')) {
            end--;
        }
        String core = norm.substring(start, end);
        String translated = resolve(core, col);
        if (translated == null) {
            return caption;
        }
        return norm.substring(0, start) + translated + norm.substring(end);
    }

    private static String resolve(String key, int col) {
        for (int hops = 0; hops < 4; hops++) {
            String[] row = table.get(key);
            if (row == null) {
                return null;
            }
            if (row.length > 0 && row[0].startsWith("=")) {
                key = row[0].substring(1);
                continue;
            }
            return col < row.length && !row[col].isEmpty() ? row[col] : null;
        }
        return null;
    }

    private static int indexOf(String column) {
        if (columns == null) {
            return -1;
        }
        for (int i = 0; i < columns.length; i++) {
            if (columns[i].equals(column)) {
                return i;
            }
        }
        return -1;
    }

    private static void ensureLoaded(Context context) {
        if (table != null) {
            return;
        }
        try (InputStream input = context.getAssets().open(ASSET)) {
            load(input);
        } catch (Exception e) {
            opendoja.host.OpenDoJaLog.warn(SoftLabels.class,
                    "soft_labels.tsv could not be read: " + e);
            table = new HashMap<>();
        }
    }

    /** Reads the table (the asset's format) and replaces any loaded one. */
    static synchronized void load(InputStream input) throws IOException {
        Map<String, String[]> map = new HashMap<>();
        String[] header = null;
        BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            String[] values = new String[parts.length - 1];
            System.arraycopy(parts, 1, values, 0, values.length);
            if ("key".equals(parts[0])) {
                header = values;
            } else {
                map.put(Normalizer.normalize(parts[0], Normalizer.Form.NFKC), values);
            }
        }
        columns = header;
        table = map;
        cache.clear();
    }
}
