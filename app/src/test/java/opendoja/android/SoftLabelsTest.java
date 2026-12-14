package opendoja.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

/** The soft-key caption translation and its table, assets/soft_labels.tsv. */
public class SoftLabelsTest {

    private static final Path TABLE = Paths.get("src/main/assets/soft_labels.tsv");

    @BeforeClass
    public static void loadTable() throws IOException {
        try (InputStream input = new FileInputStream(TABLE.toFile())) {
            SoftLabels.load(input);
        }
    }

    @Test
    public void picksTheColumnForEachLanguage() {
        assertNull(SoftLabels.columnFor(Locale.JAPANESE));
        assertEquals("es", SoftLabels.columnFor(new Locale("es", "MX")));
        assertEquals("pt", SoftLabels.columnFor(new Locale("pt", "BR")));
        assertEquals("fil", SoftLabels.columnFor(new Locale("fil")));
        assertEquals("fil", SoftLabels.columnFor(new Locale("tl")));
        assertEquals("ms", SoftLabels.columnFor(new Locale("in")));
        assertEquals("zh-CN", SoftLabels.columnFor(Locale.SIMPLIFIED_CHINESE));
        assertEquals("zh-TW", SoftLabels.columnFor(Locale.TRADITIONAL_CHINESE));
        assertEquals("zh-TW", SoftLabels.columnFor(new Locale("zh", "HK")));
        assertEquals("zh-TW", SoftLabels.columnFor(Locale.forLanguageTag("zh-Hant")));
        assertEquals("en", SoftLabels.columnFor(Locale.ENGLISH));
        assertEquals("en", SoftLabels.columnFor(Locale.GERMAN));
        assertEquals("en", SoftLabels.columnFor(null));
    }

    @Test
    public void translatesCommonCaptions() {
        assertEquals("Salir", SoftLabels.lookup("終了", "es"));
        assertEquals("Exit", SoftLabels.lookup("終了", "en"));
        assertEquals("Atrás", SoftLabels.lookup("戻る", "es"));
    }

    @Test
    public void matchesHalfWidthKatakana() {
        assertEquals(SoftLabels.lookup("タイトル", "es"), SoftLabels.lookup("ﾀｲﾄﾙ", "es"));
        assertEquals("Título", SoftLabels.lookup("ﾀｲﾄﾙ", "es"));
    }

    @Test
    public void keepsMusicNotesAroundTheCaption() {
        assertEquals("♪" + SoftLabels.lookup("オフ", "en"), SoftLabels.lookup("♪ｵﾌ", "en"));
    }

    @Test
    public void leavesUnknownCaptionsAsTheGameWroteThem() {
        assertEquals("MENU", SoftLabels.lookup("MENU", "es"));
        assertEquals("足跡", SoftLabels.lookup("足跡", "es"));
        assertEquals("", SoftLabels.lookup("", "es"));
    }

    @Test
    public void leavesCaptionsAloneForAnUnknownColumn() {
        assertEquals("終了", SoftLabels.lookup("終了", "de"));
    }

    @Test
    public void everyRowHasAValueForEveryLanguage() throws IOException {
        List<String> lines = Files.readAllLines(TABLE, StandardCharsets.UTF_8);
        String[] header = null;
        Map<String, String[]> rows = new HashMap<>();
        for (String line : lines) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            if ("key".equals(parts[0])) {
                header = parts;
                continue;
            }
            assertNotNull("header must come first", header);
            String key = Normalizer.normalize(parts[0], Normalizer.Form.NFKC);
            assertFalse("duplicate key " + key, rows.containsKey(key));
            rows.put(key, parts);
            if (parts[1].startsWith("=")) {
                continue;
            }
            assertEquals("columns of " + key, header.length, parts.length);
            for (int i = 1; i < parts.length; i++) {
                if (parts[i].trim().isEmpty()) {
                    fail("empty " + header[i] + " value for " + key);
                }
            }
        }
        assertNotNull(header);
        assertTrue("the table should not be nearly empty", rows.size() > 50);
        // Aliases (=key) must lead to a real row within a few steps.
        for (Map.Entry<String, String[]> entry : rows.entrySet()) {
            String key = entry.getKey();
            String[] row = entry.getValue();
            int hops = 0;
            while (row[1].startsWith("=")) {
                String target = Normalizer.normalize(row[1].substring(1), Normalizer.Form.NFKC);
                row = rows.get(target);
                assertNotNull("alias " + key + " points to missing " + target, row);
                assertTrue("alias loop at " + key, ++hops < 4);
            }
        }
    }
}
