package opendoja.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Properties;

import org.junit.Test;

/** Grouping games by handset generation for the "By phone" tab. */
public class PhoneSeriesTest {

    private static Properties jam(String... pairs) {
        Properties p = new Properties();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            p.setProperty(pairs[i], pairs[i + 1]);
        }
        return p;
    }

    @Test
    public void readsTheProfileVersion() {
        assertEquals(PhoneSeries.DOJA_51, PhoneSeries.detect(jam("ProfileVer", "DoJa-5.1"), null));
        assertEquals(PhoneSeries.DOJA_40, PhoneSeries.detect(jam("ProfileVer", "DoJa-4.0LE"), null));
        assertEquals(PhoneSeries.DOJA_35, PhoneSeries.detect(jam("ProfileVer", "DoJa 3.5"), null));
        assertEquals(PhoneSeries.DOJA_1, PhoneSeries.detect(jam("ProfileVer", "DoJa-1.0"), null));
    }

    @Test
    public void recognisesStarGames() {
        assertEquals(PhoneSeries.STAR, PhoneSeries.detect(jam("ProfileVer", "Star-1.5"), null));
    }

    @Test
    public void fallsBackToTheTargetDevice() {
        assertEquals(PhoneSeries.DOJA_41, PhoneSeries.detect(jam("TargetDevice", "P902i"), null));
    }

    @Test
    public void fallsBackToTheFolderName() {
        assertEquals(PhoneSeries.DOJA_51,
                PhoneSeries.detect(null, "/storage/emulated/0/Download/N905i/Game"));
        assertEquals(PhoneSeries.DOJA_50, PhoneSeries.detect(jam(), "games/sh903itv/x"));
    }

    @Test
    public void theDeepestFolderWins() {
        assertEquals(PhoneSeries.DOJA_41, PhoneSeries.detect(null, "903i pack/N902i/game"));
    }

    @Test
    public void doesNotReadAModelOutOfALongerNumber() {
        assertEquals(PhoneSeries.UNKNOWN, PhoneSeries.detect(null, "backup/2905i/game"));
    }

    @Test
    public void unknownWithoutClues() {
        assertEquals(PhoneSeries.UNKNOWN, PhoneSeries.detect(null, null));
        assertEquals(PhoneSeries.UNKNOWN, PhoneSeries.detect(jam("ProfileVer", "MIDP-2.0"), "games"));
    }

    @Test
    public void ordersGroupsOldestFirstWithUnknownLast() {
        assertTrue(PhoneSeries.rank(PhoneSeries.DOJA_1) < PhoneSeries.rank(PhoneSeries.DOJA_51));
        assertTrue(PhoneSeries.rank(PhoneSeries.DOJA_51) < PhoneSeries.rank(PhoneSeries.STAR));
        assertEquals(PhoneSeries.ORDER.length - 1, PhoneSeries.rank(PhoneSeries.UNKNOWN));
        assertEquals(PhoneSeries.ORDER.length - 1, PhoneSeries.rank("something-else"));
        assertTrue(PhoneSeries.isKnownKey(PhoneSeries.DOJA_30));
        assertFalse(PhoneSeries.isKnownKey("doja99"));
        assertFalse(PhoneSeries.isKnownKey(null));
    }
}
