package opendoja.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Japanese names: kana to romaji and the search key of the library. */
public class RomajiTest {

    @Test
    public void searchFoldsLongVowelsAndCase() {
        String tokyo = Romaji.fold("tokyo");
        assertEquals(tokyo, Romaji.fold("toukyou"));
        assertEquals(tokyo, Romaji.fold("Tōkyō"));
        assertEquals(tokyo, Romaji.fold("TOKYO"));
    }

    @Test
    public void searchKeepsOnlyLettersAndDigits() {
        assertEquals("ridgeracers2", Romaji.fold("Ridge Racers-2!"));
        assertEquals("", Romaji.fold(null));
    }

    @Test
    public void normalizesHalfWidthAndFullWidthText() {
        assertEquals("タイトル", Romaji.normalize("ﾀｲﾄﾙ"));
        assertEquals("ABC 1", Romaji.normalize("ＡＢＣ・１"));
    }

    @Test
    public void detectsJapanese() {
        assertTrue(Romaji.hasJapanese("塊魂くん"));
        // Half-width katakana counts once normalized, as GameLibrary does.
        assertTrue(Romaji.hasJapanese(Romaji.normalize("ﾃﾄﾘｽ")));
        assertFalse(Romaji.hasJapanese("Tetris DX"));
    }

    @Test
    public void turnsKanaIntoCapitalizedWords() {
        assertEquals("Tetorisu", Romaji.kanaOnly("テトリス"));
        assertEquals("Puyopuyo", Romaji.kanaOnly("ぷよぷよ"));
    }

    @Test
    public void keepsLatinTextBesideKana() {
        String name = Romaji.kanaOnly("テトリスDX");
        assertTrue(name, name.startsWith("Tetorisu"));
        assertTrue(name, name.endsWith("DX"));
    }
}
