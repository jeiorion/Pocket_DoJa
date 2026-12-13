package opendoja.android;

import android.content.Context;

import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import opendoja.host.DoJaProfile;

/**
 * Groups games by the handset generation they were made for, so the library
 * can be listed "by phone".
 *
 * <p>The group comes from, in order: the {@code ProfileVer} of the game's JAM
 * (e.g. DoJa-5.1), a handset model in {@code TargetDevice} or
 * {@code PackageURL} (e.g. N905i), or a model in the name of the folder the
 * game was imported from. Handset series map to profiles as documented by NTT
 * DoCoMo (see {@link DoJaProfile#fromDocumentedDeviceIdentity}). The user can
 * also pick the group by hand.</p>
 */
final class PhoneSeries {
    static final String DOJA_1 = "doja1";
    static final String DOJA_2 = "doja2";
    static final String DOJA_30 = "doja30";
    static final String DOJA_35 = "doja35";
    static final String DOJA_40 = "doja40";
    static final String DOJA_41 = "doja41";
    static final String DOJA_50 = "doja50";
    static final String DOJA_51 = "doja51";
    static final String STAR = "star";
    static final String UNKNOWN = "unknown";

    /** Library order: oldest handsets first, unidentified games last. */
    static final String[] ORDER = {DOJA_1, DOJA_2, DOJA_30, DOJA_35, DOJA_40, DOJA_41,
            DOJA_50, DOJA_51, STAR, UNKNOWN};

    /** A handset model inside a folder name: "N905i", "SH903iTV", "p506ic"... */
    private static final Pattern MODEL_IN_PATH = Pattern.compile(
            "(?i)(?<![0-9])(503|504|505|900|901|902|903|904|905|906)i");

    private static final Pattern PROFILE = Pattern.compile("(?i)doja\\D{0,2}(\\d+)\\.(\\d+)");

    private PhoneSeries() {
    }

    static int rank(String key) {
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i].equals(key)) {
                return i;
            }
        }
        return ORDER.length - 1;
    }

    static boolean isKnownKey(String key) {
        if (key == null) {
            return false;
        }
        for (String k : ORDER) {
            if (k.equals(key)) {
                return true;
            }
        }
        return false;
    }

    /** "DoJa 5.1 · 905i / 906i"; the unidentified group uses a translated name. */
    static String label(Context context, String key) {
        switch (key == null ? UNKNOWN : key) {
            case DOJA_1: return "DoJa 1 · 503i";
            case DOJA_2: return "DoJa 2 · 504i";
            case DOJA_30: return "DoJa 3.0 · 505i";
            case DOJA_35: return "DoJa 3.5 · 900i";
            case DOJA_40: return "DoJa 4.0 · 901i";
            case DOJA_41: return "DoJa 4.1 · 902i";
            case DOJA_50: return "DoJa 5.0 · 903i / 904i";
            case DOJA_51: return "DoJa 5.1 · 905i / 906i";
            case STAR: return "i-appli Star";
            default: return context.getString(R.string.phone_unknown);
        }
    }

    /**
     * Works out the group of one game.
     *
     * @param jam        the game's JAM properties (may be null)
     * @param sourcePath the folder it was imported from (may be null)
     */
    static String detect(Properties jam, String sourcePath) {
        if (jam != null) {
            String profileVer = jam.getProperty("ProfileVer");
            if (profileVer != null && profileVer.trim().toLowerCase(Locale.ROOT).startsWith("star")) {
                return STAR;
            }
            String key = keyFor(parseProfile(profileVer));
            if (!UNKNOWN.equals(key)) {
                return key;
            }
            for (String field : new String[]{"TargetDevice", "PackageURL"}) {
                String value = jam.getProperty(field);
                if (value != null && !value.isBlank()) {
                    key = keyFor(DoJaProfile.fromDocumentedDeviceIdentity(value));
                    if (!UNKNOWN.equals(key)) {
                        return key;
                    }
                }
            }
        }
        if (sourcePath != null && !sourcePath.isEmpty()) {
            Matcher m = MODEL_IN_PATH.matcher(sourcePath);
            String found = null;
            // The deepest folder wins: ".../N905i/Game" beats ".../903i pack/...".
            while (m.find()) {
                found = m.group();
            }
            if (found != null) {
                return keyFor(DoJaProfile.fromDocumentedDeviceIdentity(found));
            }
        }
        return UNKNOWN;
    }

    /** "DoJa-4.0LE", "DoJa 5.1" and similar spellings, read as major.minor. */
    private static DoJaProfile parseProfile(String raw) {
        if (raw == null) {
            return DoJaProfile.UNKNOWN;
        }
        Matcher m = PROFILE.matcher(raw);
        return m.find() ? DoJaProfile.parse("DoJa-" + m.group(1) + "." + m.group(2))
                : DoJaProfile.UNKNOWN;
    }

    private static String keyFor(DoJaProfile profile) {
        if (profile == null || !profile.isKnown()) {
            return UNKNOWN;
        }
        int major = profile.major();
        int minor = profile.minor();
        switch (major) {
            case 1: return DOJA_1;
            case 2: return DOJA_2;
            case 3: return minor >= 5 ? DOJA_35 : DOJA_30;
            case 4: return minor >= 1 ? DOJA_41 : DOJA_40;
            case 5: return minor >= 1 ? DOJA_51 : DOJA_50;
            default: return UNKNOWN;
        }
    }
}
