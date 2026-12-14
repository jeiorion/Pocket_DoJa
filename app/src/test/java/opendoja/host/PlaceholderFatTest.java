package opendoja.host;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * JamLauncher.isPlaceholderFat decides whether a game's fat.bin is the
 * placeholder table Tekken 2 uses. Reading another game's table that way made
 * the emulator write gigabytes of filler files (fixed in 1.3.0a-mod.5).
 */
public class PlaceholderFatTest {

    private static final int HEADER = 16;
    private static final int RECORD = 36;

    /** A table with one record per name, each with the given size. */
    private static byte[] table(String[] names, int[] sizes) {
        byte[] data = new byte[HEADER + names.length * RECORD];
        for (int i = 0; i < names.length; i++) {
            int rec = HEADER + i * RECORD;
            byte[] name = names[i].getBytes(StandardCharsets.ISO_8859_1);
            System.arraycopy(name, 0, data, rec + 9, Math.min(name.length, 15));
            int size = sizes[i];
            data[rec + 32] = (byte) (size >>> 24);
            data[rec + 33] = (byte) (size >>> 16);
            data[rec + 34] = (byte) (size >>> 8);
            data[rec + 35] = (byte) size;
        }
        return data;
    }

    @Test
    public void acceptsAPlaceholderTable() {
        assertTrue(JamLauncher.isPlaceholderFat(table(
                new String[]{"stage_01.dat", "SOUND-2.bin", "a"},
                new int[]{4096, 120_000, 1})));
    }

    @Test
    public void skipsRecordsWithoutAName() {
        assertTrue(JamLauncher.isPlaceholderFat(table(
                new String[]{"", "data.bin", ""},
                new int[]{0, 2048, 0})));
    }

    @Test
    public void rejectsMissingOrTooShortData() {
        assertFalse(JamLauncher.isPlaceholderFat(null));
        assertFalse(JamLauncher.isPlaceholderFat(new byte[HEADER + RECORD - 1]));
    }

    @Test
    public void rejectsATableWithNoNamedRecord() {
        assertFalse(JamLauncher.isPlaceholderFat(new byte[HEADER + 4 * RECORD]));
    }

    @Test
    public void rejectsNamesThatAreNotPlainFileNames() {
        byte[] data = table(new String[]{"ok.bin", "xx"}, new int[]{10, 10});
        // A Shift_JIS byte where a name should be: another game's table layout.
        data[HEADER + RECORD + 9] = (byte) 0x83;
        assertFalse(JamLauncher.isPlaceholderFat(data));
    }

    @Test
    public void rejectsAFileOver16MB() {
        assertFalse(JamLauncher.isPlaceholderFat(table(
                new String[]{"big.bin"}, new int[]{16 * 1024 * 1024 + 1})));
    }

    @Test
    public void rejectsANegativeSize() {
        assertFalse(JamLauncher.isPlaceholderFat(table(
                new String[]{"bad.bin"}, new int[]{-5})));
    }

    @Test
    public void rejectsATotalOver128MB() {
        String[] names = new String[9];
        int[] sizes = new int[9];
        for (int i = 0; i < names.length; i++) {
            names[i] = "part" + i + ".bin";
            sizes[i] = 15 * 1024 * 1024;
        }
        assertFalse(JamLauncher.isPlaceholderFat(table(names, sizes)));
    }

    /** Gigabytes of filler came from bytes like these being read as sizes. */
    @Test
    public void rejectsTextReadAsSizes() {
        byte[] data = table(new String[]{"menu.txt"}, new int[]{0});
        byte[] text = "ABCD".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(text, 0, data, HEADER + 32, 4);
        assertFalse(JamLauncher.isPlaceholderFat(data));
    }
}
