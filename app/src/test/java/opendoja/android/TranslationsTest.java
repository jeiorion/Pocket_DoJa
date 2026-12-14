package opendoja.android;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Every language has the same strings as English, with the same format
 * placeholders, so no screen shows a missing text or crashes formatting one.
 */
public class TranslationsTest {

    private static final File RES = new File("src/main/res");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z%]");

    /** name -> text of each translatable string in one values folder. */
    private static Map<String, String> strings(File folder) throws Exception {
        Map<String, String> out = new TreeMap<>();
        File file = new File(folder, "strings.xml");
        if (!file.isFile()) {
            return out;
        }
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                .getElementsByTagName("string");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            if ("false".equals(e.getAttribute("translatable"))) {
                continue;
            }
            out.put(e.getAttribute("name"), e.getTextContent());
        }
        return out;
    }

    private static Set<String> placeholders(String text) {
        Set<String> out = new TreeSet<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) {
            if (!m.group().equals("%%")) {
                out.add(m.group());
            }
        }
        return out;
    }

    private static List<File> localeFolders() {
        List<File> out = new ArrayList<>();
        File[] all = RES.listFiles((dir, name) -> name.startsWith("values-")
                && new File(dir, name + "/strings.xml").isFile());
        if (all != null) {
            for (File f : all) {
                out.add(f);
            }
        }
        return out;
    }

    @Test
    public void allFourteenTranslationsArePresent() {
        assertTrue("found " + localeFolders().size(), localeFolders().size() >= 14);
    }

    @Test
    public void everyLanguageHasEveryString() throws Exception {
        Map<String, String> english = strings(new File(RES, "values"));
        assertTrue(english.size() > 100);
        List<String> problems = new ArrayList<>();
        for (File folder : localeFolders()) {
            Map<String, String> local = strings(folder);
            for (String name : english.keySet()) {
                if (!local.containsKey(name)) {
                    problems.add(folder.getName() + ": missing " + name);
                }
            }
            for (String name : local.keySet()) {
                if (!english.containsKey(name)) {
                    problems.add(folder.getName() + ": " + name + " is not in values/");
                }
            }
        }
        assertTrue(String.join("\n", problems), problems.isEmpty());
    }

    @Test
    public void placeholdersMatchEnglish() throws Exception {
        Map<String, String> english = strings(new File(RES, "values"));
        List<String> problems = new ArrayList<>();
        for (File folder : localeFolders()) {
            for (Map.Entry<String, String> entry : strings(folder).entrySet()) {
                String source = english.get(entry.getKey());
                if (source == null) {
                    continue;
                }
                Set<String> expected = placeholders(source);
                Set<String> actual = placeholders(entry.getValue());
                if (!expected.equals(actual)) {
                    problems.add(folder.getName() + "/" + entry.getKey() + ": " + actual
                            + " instead of " + expected);
                }
            }
        }
        assertTrue(String.join("\n", problems), problems.isEmpty());
    }
}
