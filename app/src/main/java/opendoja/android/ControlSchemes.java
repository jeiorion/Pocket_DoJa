package opendoja.android;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Control schemes for the on-screen buttons. A scheme names a base layout
 * (the phone skin, the "classic" phone keypad or "console") plus the adjustments made in the
 * layout editor, kept separately for portrait and landscape. Two schemes are
 * built in; the rest are made by the user from the editor and stored as JSON.
 * Each game uses its own choice, or the default scheme when it has none.
 */
final class ControlSchemes {
    /** The phone casing drawn around the game, with its printed keypad. */
    static final String BASE_SKIN = "skin";
    static final String BASE_CLASSIC = "classic";
    static final String BASE_CONSOLE = "console";
    static final String ID_SKIN = "skin";
    static final String ID_CLASSIC = "classic";
    static final String ID_CONSOLE = "console";

    /** Sets: D-pad, number keys, soft keys and the game screen. */
    static final int GROUPS = 4;

    private static final String KEY_DEFAULT = "controlScheme";
    private static final String KEY_GAME_SUFFIX = "_controlScheme";
    private static final String KEY_CUSTOM = "controlSchemesJson";

    private ControlSchemes() {
    }

    /** Offset (fraction of the view), scale and visibility of one set. */
    static final class Transform {
        float dx;
        float dy;
        float scale = 1f;
        boolean hidden;

        Transform copy() {
            Transform t = new Transform();
            t.dx = dx;
            t.dy = dy;
            t.scale = scale;
            t.hidden = hidden;
            return t;
        }
    }

    static final class Scheme {
        final String id;
        String name;
        final String base;
        final boolean builtIn;
        final Transform[] portrait = newTransforms();
        final Transform[] landscape = newTransforms();

        Scheme(String id, String name, String base, boolean builtIn) {
            this.id = id;
            this.name = name;
            this.base = base;
            this.builtIn = builtIn;
        }

        Transform[] forOrientation(boolean landscapeView) {
            return landscapeView ? landscape : portrait;
        }
    }

    static Transform[] newTransforms() {
        Transform[] t = new Transform[GROUPS];
        for (int i = 0; i < GROUPS; i++) {
            t[i] = new Transform();
        }
        return t;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(DisplayActivity.PREFS_NAME, Context.MODE_PRIVATE);
    }

    static List<Scheme> all(Context context) {
        List<Scheme> list = new ArrayList<>();
        list.add(new Scheme(ID_SKIN, context.getString(R.string.scheme_skin), BASE_SKIN, true));
        list.add(new Scheme(ID_CLASSIC, context.getString(R.string.scheme_classic),
                BASE_CLASSIC, true));
        list.add(new Scheme(ID_CONSOLE, context.getString(R.string.scheme_console),
                BASE_CONSOLE, true));
        list.addAll(readCustom(context));
        return list;
    }

    static Scheme find(Context context, String id) {
        for (Scheme scheme : all(context)) {
            if (scheme.id.equals(id)) {
                return scheme;
            }
        }
        return null;
    }

    static String defaultId(Context context) {
        // The phone skin stays the default, so games look as before until a
        // scheme is chosen.
        String id = prefs(context).getString(KEY_DEFAULT, ID_SKIN);
        return find(context, id) != null ? id : ID_SKIN;
    }

    static void setDefault(Context context, String id) {
        prefs(context).edit().putString(KEY_DEFAULT, id).commit();
    }

    /** The game's own choice, or null when it follows the default. */
    static String gameChoice(Context context, String gameId) {
        if (gameId == null || gameId.isEmpty()) {
            return null;
        }
        String id = prefs(context).getString(gameId + KEY_GAME_SUFFIX, null);
        return id != null && find(context, id) != null ? id : null;
    }

    static void setForGame(Context context, String gameId, String id) {
        if (gameId == null || gameId.isEmpty()) {
            setDefault(context, id);
            return;
        }
        SharedPreferences.Editor editor = prefs(context).edit();
        if (id == null) {
            editor.remove(gameId + KEY_GAME_SUFFIX);
        } else {
            editor.putString(gameId + KEY_GAME_SUFFIX, id);
        }
        editor.commit();
    }

    static Scheme active(Context context, String gameId) {
        String id = gameChoice(context, gameId);
        Scheme scheme = find(context, id != null ? id : defaultId(context));
        return scheme != null ? scheme : all(context).get(0);
    }

    /** Copies {@code source} into a new user scheme with a free "My scheme N" name. */
    static Scheme createFrom(Context context, Scheme source) {
        List<Scheme> custom = readCustom(context);
        int n = 1;
        while (true) {
            String candidate = context.getString(R.string.scheme_custom_name, n);
            boolean taken = false;
            for (Scheme s : custom) {
                if (s.name.equals(candidate)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                break;
            }
            n++;
        }
        Scheme scheme = new Scheme("u" + System.currentTimeMillis(),
                context.getString(R.string.scheme_custom_name, n), source.base, false);
        for (int i = 0; i < GROUPS; i++) {
            scheme.portrait[i] = source.portrait[i].copy();
            scheme.landscape[i] = source.landscape[i].copy();
        }
        custom.add(scheme);
        writeCustom(context, custom);
        return scheme;
    }

    /** Stores a user scheme (new or changed). Built-in schemes are not stored. */
    static void save(Context context, Scheme scheme) {
        if (scheme.builtIn) {
            return;
        }
        List<Scheme> custom = readCustom(context);
        boolean replaced = false;
        for (int i = 0; i < custom.size(); i++) {
            if (custom.get(i).id.equals(scheme.id)) {
                custom.set(i, scheme);
                replaced = true;
            }
        }
        if (!replaced) {
            custom.add(scheme);
        }
        writeCustom(context, custom);
    }

    static void rename(Context context, String id, String name) {
        Scheme scheme = find(context, id);
        if (scheme != null && !scheme.builtIn && name != null && !name.trim().isEmpty()) {
            scheme.name = name.trim();
            save(context, scheme);
        }
    }

    /** Deletes a user scheme. Games and the default that used it go back to the default. */
    static void delete(Context context, String id) {
        List<Scheme> custom = readCustom(context);
        custom.removeIf(s -> s.id.equals(id));
        writeCustom(context, custom);
        SharedPreferences p = prefs(context);
        SharedPreferences.Editor editor = p.edit();
        if (id.equals(p.getString(KEY_DEFAULT, ID_SKIN))) {
            editor.remove(KEY_DEFAULT);
        }
        for (java.util.Map.Entry<String, ?> e : p.getAll().entrySet()) {
            if (e.getKey().endsWith(KEY_GAME_SUFFIX) && id.equals(e.getValue())) {
                editor.remove(e.getKey());
            }
        }
        editor.commit();
    }

    // ---- storage ----

    private static List<Scheme> readCustom(Context context) {
        List<Scheme> list = new ArrayList<>();
        String json = prefs(context).getString(KEY_CUSTOM, null);
        if (json == null) {
            return list;
        }
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                String base = o.optString("base", BASE_CLASSIC);
                if (!BASE_CONSOLE.equals(base) && !BASE_SKIN.equals(base)) {
                    base = BASE_CLASSIC;
                }
                Scheme scheme = new Scheme(o.getString("id"), o.optString("name", "?"),
                        base, false);
                readTransforms(o.optJSONArray("portrait"), scheme.portrait);
                readTransforms(o.optJSONArray("landscape"), scheme.landscape);
                list.add(scheme);
            }
        } catch (JSONException ignored) {
            // A damaged list is dropped rather than breaking the game screen.
        }
        return list;
    }

    private static void readTransforms(JSONArray array, Transform[] out) {
        if (array == null) {
            return;
        }
        for (int i = 0; i < Math.min(array.length(), out.length); i++) {
            JSONObject t = array.optJSONObject(i);
            if (t == null) {
                continue;
            }
            out[i].dx = (float) t.optDouble("dx", 0);
            out[i].dy = (float) t.optDouble("dy", 0);
            out[i].scale = (float) t.optDouble("scale", 1);
            out[i].hidden = t.optBoolean("hidden", false);
        }
    }

    private static void writeCustom(Context context, List<Scheme> list) {
        JSONArray array = new JSONArray();
        try {
            for (Scheme s : list) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("name", s.name);
                o.put("base", s.base);
                o.put("portrait", writeTransforms(s.portrait));
                o.put("landscape", writeTransforms(s.landscape));
                array.put(o);
            }
        } catch (JSONException e) {
            return;
        }
        prefs(context).edit().putString(KEY_CUSTOM, array.toString()).commit();
    }

    private static JSONArray writeTransforms(Transform[] transforms) throws JSONException {
        JSONArray array = new JSONArray();
        for (Transform t : transforms) {
            JSONObject o = new JSONObject();
            o.put("dx", t.dx);
            o.put("dy", t.dy);
            o.put("scale", t.scale);
            o.put("hidden", t.hidden);
            array.put(o);
        }
        return array;
    }
}
