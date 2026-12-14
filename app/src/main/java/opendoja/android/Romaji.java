package opendoja.android;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Turns Japanese game names into Latin letters (Hepburn style, no macrons,
 * long vowels written out: "トウキョウ" -> "toukyou", "ゲーム" -> "geemu").
 * Kana is handled here with a table; kanji stays as written. Games from
 * Keitai Archive's collection get the archive's own titles instead
 * (see {@link KeitaiTitles}).
 */
final class Romaji {
    private static final Map<String, String> TABLE = new HashMap<>();

    static {
        String[] basic = {
                "ア", "a", "イ", "i", "ウ", "u", "エ", "e", "オ", "o",
                "カ", "ka", "キ", "ki", "ク", "ku", "ケ", "ke", "コ", "ko",
                "ガ", "ga", "ギ", "gi", "グ", "gu", "ゲ", "ge", "ゴ", "go",
                "サ", "sa", "シ", "shi", "ス", "su", "セ", "se", "ソ", "so",
                "ザ", "za", "ジ", "ji", "ズ", "zu", "ゼ", "ze", "ゾ", "zo",
                "タ", "ta", "チ", "chi", "ツ", "tsu", "テ", "te", "ト", "to",
                "ダ", "da", "ヂ", "ji", "ヅ", "zu", "デ", "de", "ド", "do",
                "ナ", "na", "ニ", "ni", "ヌ", "nu", "ネ", "ne", "ノ", "no",
                "ハ", "ha", "ヒ", "hi", "フ", "fu", "ヘ", "he", "ホ", "ho",
                "バ", "ba", "ビ", "bi", "ブ", "bu", "ベ", "be", "ボ", "bo",
                "パ", "pa", "ピ", "pi", "プ", "pu", "ペ", "pe", "ポ", "po",
                "マ", "ma", "ミ", "mi", "ム", "mu", "メ", "me", "モ", "mo",
                "ヤ", "ya", "ユ", "yu", "ヨ", "yo",
                "ラ", "ra", "リ", "ri", "ル", "ru", "レ", "re", "ロ", "ro",
                "ワ", "wa", "ヰ", "i", "ヱ", "e", "ヲ", "o", "ン", "n", "ヴ", "vu",
                "ァ", "a", "ィ", "i", "ゥ", "u", "ェ", "e", "ォ", "o",
                "ャ", "ya", "ュ", "yu", "ョ", "yo", "ヮ", "wa", "ヵ", "ka", "ヶ", "ke",
                // Combinations used for foreign words.
                "ファ", "fa", "フィ", "fi", "フェ", "fe", "フォ", "fo", "フュ", "fyu",
                "ティ", "ti", "ディ", "di", "トゥ", "tu", "ドゥ", "du", "テュ", "tyu", "デュ", "dyu",
                "ウィ", "wi", "ウェ", "we", "ウォ", "wo", "イェ", "ye",
                "ヴァ", "va", "ヴィ", "vi", "ヴェ", "ve", "ヴォ", "vo", "ヴュ", "vyu",
                "シェ", "she", "ジェ", "je", "チェ", "che",
                "ツァ", "tsa", "ツィ", "tsi", "ツェ", "tse", "ツォ", "tso",
                "クァ", "kwa", "グァ", "gwa",
        };
        for (int i = 0; i < basic.length; i += 2) {
            TABLE.put(basic[i], basic[i + 1]);
        }
        // Contracted sounds: キャ kya, シャ sha, チャ cha, ジャ ja...
        String iColumn = "キギシジチヂニヒビピミリ";
        String[][] small = {{"ャ", "a"}, {"ュ", "u"}, {"ョ", "o"}};
        for (int i = 0; i < iColumn.length(); i++) {
            String kana = String.valueOf(iColumn.charAt(i));
            String base = TABLE.get(kana);
            String stem = base.endsWith("hi") && !base.equals("hi") ? base.substring(0, base.length() - 1)
                    : base.equals("ji") ? "j"
                    : base.substring(0, base.length() - 1) + "y";
            for (String[] s : small) {
                TABLE.put(kana + s[0], stem + s[1]);
            }
        }
    }

    private Romaji() {
    }

    /** Full-width letters to ASCII, half-width katakana to full width. */
    static String normalize(String text) {
        String s = Normalizer.normalize(text, Normalizer.Form.NFKC);
        return s.replace('・', ' ').replace('　', ' ');
    }

    static boolean isKana(char c) {
        return (c >= 0x3041 && c <= 0x3096) || (c >= 0x30A1 && c <= 0x30FA) || c == 0x30FC;
    }

    static boolean isKanji(char c) {
        return (c >= 0x4E00 && c <= 0x9FFF) || (c >= 0x3400 && c <= 0x4DBF) || c == 0x3005;
    }

    static boolean hasJapanese(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (isKana(c) || isKanji(c)) {
                return true;
            }
        }
        return false;
    }

    /** Converts the kana in {@code text} to lowercase romaji; anything else is kept. */
    static String kana(String text) {
        StringBuilder out = new StringBuilder(text.length() * 2);
        boolean doubleNext = false;
        int i = 0;
        while (i < text.length()) {
            char c = toKatakana(text.charAt(i));
            if (c == 'ッ') { // small tsu: doubles the next consonant
                doubleNext = true;
                i++;
                continue;
            }
            if (c == 'ー') { // long vowel mark: repeat the previous vowel
                int len = out.length();
                if (len > 0 && "aiueo".indexOf(out.charAt(len - 1)) >= 0) {
                    out.append(out.charAt(len - 1));
                }
                i++;
                continue;
            }
            String romaji = null;
            int used = 1;
            if (i + 1 < text.length()) {
                romaji = TABLE.get("" + c + toKatakana(text.charAt(i + 1)));
                used = 2;
            }
            if (romaji == null) {
                romaji = TABLE.get(String.valueOf(c));
                used = 1;
            }
            if (romaji == null) {
                out.append(text.charAt(i));
                doubleNext = false;
                i++;
                continue;
            }
            if (doubleNext) {
                if (romaji.startsWith("ch")) {
                    out.append('t');
                } else if ("aiueon".indexOf(romaji.charAt(0)) < 0) {
                    out.append(romaji.charAt(0));
                }
                doubleNext = false;
            }
            out.append(romaji);
            i += used;
        }
        return out.toString();
    }

    private static char toKatakana(char c) {
        return c >= 0x3041 && c <= 0x3096 ? (char) (c + 0x60) : c;
    }

    /**
     * Romaji for a name using only the kana table: each run of kana becomes
     * a capitalized word, kept apart from Latin letters and kanji by a space.
     */
    static String kanaOnly(String name) {
        String s = normalize(name);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (isKana(c)) {
                int start = i;
                while (i < s.length() && isKana(s.charAt(i))) {
                    i++;
                }
                appendWord(out, capitalize(kana(s.substring(start, i))));
            } else {
                int start = i;
                while (i < s.length() && !isKana(s.charAt(i))) {
                    i++;
                }
                appendWord(out, s.substring(start, i));
            }
        }
        return tidy(out.toString());
    }

    /** Joins two pieces with one space unless punctuation or spacing already separates them. */
    static void appendWord(StringBuilder out, String piece) {
        if (piece.isEmpty()) {
            return;
        }
        int len = out.length();
        if (len > 0) {
            char last = out.charAt(len - 1);
            char first = piece.charAt(0);
            if (!Character.isWhitespace(last) && !Character.isWhitespace(first)
                    && "([{「『【<\"'-~/".indexOf(last) < 0
                    && ")]}」』】>\"'!?.,:;-~/".indexOf(first) < 0) {
                out.append(' ');
            }
        }
        out.append(piece);
    }

    static String capitalize(String word) {
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (Character.isLetter(c)) {
                return Character.isLowerCase(c)
                        ? word.substring(0, i) + Character.toUpperCase(c) + word.substring(i + 1)
                        : word;
            }
        }
        return word;
    }



    static String tidy(String s) {
        return s.replaceAll("\\s+", " ").trim();
    }

    /**
     * Search key: lowercase, letters and digits only, long vowels folded, so
     * "toukyou", "tokyo" and "Tōkyō" all match.
     */
    static String fold(String text) {
        if (text == null) {
            return "";
        }
        // NFKC keeps kana with their voicing marks; macrons are dropped by hand.
        String s = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('\u0101', 'a').replace('\u012B', 'i').replace('\u016B', 'u')
                .replace('\u0113', 'e').replace('\u014D', 'o').replace('\u00F4', 'o');
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                int len = out.length();
                char prev = len > 0 ? out.charAt(len - 1) : 0;
                // ou/oo -> o, uu -> u, aa -> a, ii -> i, ee -> e
                if ((c == 'u' && (prev == 'o' || prev == 'u'))
                        || (c == 'o' && prev == 'o')
                        || (c == 'a' && prev == 'a')
                        || (c == 'i' && prev == 'i')
                        || (c == 'e' && prev == 'e')) {
                    continue;
                }
                out.append(c);
            }
        }
        return out.toString();
    }

}
