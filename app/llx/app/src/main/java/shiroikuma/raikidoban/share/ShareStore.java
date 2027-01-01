package shiroikuma.raikidoban.share;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import shiroikuma.raikidoban.LOG;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import shiroikuma.raikidoban.RkUi;

/**
 * What the share dialog remembers: the order of its pills, the direct targets, the hidden apps and what
 * was changed on a pill. It lies beside the UI page's settings and so travels in their export; the
 * page's reset leaves it alone.
 */
final class ShareStore {

    private static final String LINKS = "share_links";
    private static final String HIDDEN = "share_hidden";
    private static final String ORDER = "share_order";
    private static final String EDITS = "share_edits";

    private ShareStore() {
    }

    /** A direct target: a destination inside another app. Name and picture are those it was chosen with. */
    static final class Link {
        final String app;
        final String destination;
        final String name;
        /** A PNG in Base64, or null. */
        @Nullable
        final String picture;

        Link(@NonNull String app, @NonNull String destination, @NonNull String name, @Nullable String picture) {
            this.app = app;
            this.destination = destination;
            this.name = name;
            this.picture = picture;
        }

        String key() {
            return "link:" + app + ":" + destination;
        }
    }

    /** Only what differs from the pill as it is by itself; null means its own. */
    static final class Edit {
        @Nullable
        final String name;
        /** A key of {@link SharePill#GLYPHS}. */
        @Nullable
        final String icon;
        @Nullable
        final Integer color;
        final boolean frame;
        final boolean text;
        /** In the place of {@link #icon}: a PNG in Base64 ({@link SharePicture}), of an app's icon or of a picture of one's own. */
        @Nullable
        final String picture;
        final boolean appIcon;

        Edit(@Nullable String name, @Nullable String icon, @Nullable Integer color, boolean frame, boolean text,
             @Nullable String picture, boolean appIcon) {
            this.name = name;
            this.icon = icon;
            this.color = color;
            this.frame = frame;
            this.text = text;
            this.picture = picture;
            this.appIcon = appIcon;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(RkUi.PREFS, Context.MODE_PRIVATE);
    }

    // ---- direct targets --------------------------------------------------------------------------

    static List<Link> links(@NonNull Context c) {
        List<Link> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(LINKS, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Link(o.getString("app"), o.getString("destination"), o.optString("name"),
                        o.has("picture") ? o.getString("picture") : null));
            }
        } catch (JSONException e) {
            LOG.e(e);
        }
        return out;
    }

    private static String write(List<Link> links) throws JSONException {
        JSONArray a = new JSONArray();
        for (Link l : links) {
            a.put(new JSONObject().put("app", l.app).put("destination", l.destination).put("name", l.name)
                    .putOpt("picture", l.picture));
        }
        return a.toString();
    }

    static boolean has(@NonNull Context c, @NonNull String key) {
        for (Link l : links(c)) if (l.key().equals(key)) return true;
        return false;
    }

    /**
     * Puts the link in the place of the one with the old key, or before all others when that is null.
     * With another destination the key is another one: its place in the order and its edits go along, all
     * in one write. False, and nothing is written, when another pill has the destination already.
     */
    static boolean saveLink(@NonNull Context c, @Nullable String oldKey, @NonNull Link link, @Nullable Edit edit) {
        String key = link.key();
        List<Link> links = links(c);
        int at = -1;
        for (int i = 0; i < links.size(); i++) {
            String k = links.get(i).key();
            if (k.equals(oldKey)) at = i;
            else if (k.equals(key)) return false;
        }
        if (at < 0) links.add(link);
        else links.set(at, link);
        List<String> order = order(c);
        if (oldKey == null) {
            order.remove(key);
            order.add(0, key);
        } else if (!oldKey.equals(key)) {
            order.remove(key);
            int place = order.indexOf(oldKey);
            if (place >= 0) order.set(place, key);
        }
        Map<String, Edit> edits = edits(c);
        edits.remove(oldKey);
        edits.remove(key);
        if (edit != null) edits.put(key, edit);
        try {
            prefs(c).edit().putString(LINKS, write(links)).putString(ORDER, new JSONArray(order).toString())
                    .putString(EDITS, write(edits)).apply();
        } catch (JSONException e) {
            LOG.e(e);
            return false;
        }
        return true;
    }

    static void removeLink(@NonNull Context c, @NonNull String key) {
        List<Link> links = links(c);
        for (int i = links.size() - 1; i >= 0; i--) if (links.get(i).key().equals(key)) links.remove(i);
        List<String> order = order(c);
        order.remove(key);
        Map<String, Edit> edits = edits(c);
        edits.remove(key);
        try {
            SharedPreferences.Editor e = prefs(c).edit().putString(LINKS, write(links)).putString(EDITS, write(edits));
            if (order.isEmpty()) e.remove(ORDER);
            else e.putString(ORDER, new JSONArray(order).toString());
            e.apply();
        } catch (JSONException e) {
            LOG.e(e);
        }
    }

    // ---- the order -------------------------------------------------------------------------------

    static List<String> order(@NonNull Context c) {
        return strings(c, ORDER);
    }

    static void clearOrder(@NonNull Context c) {
        prefs(c).edit().remove(ORDER).apply();
    }

    /**
     * Keeps the order of the pills that are shown. The dialog shows only the apps for the kind of thing
     * being shared: those not on it stay behind the one they used to follow.
     */
    static void saveOrder(@NonNull Context c, @NonNull List<String> shown) {
        prefs(c).edit().putString(ORDER, new JSONArray(merge(order(c), shown)).toString()).apply();
    }

    static List<String> merge(List<String> before, List<String> shown) {
        List<String> merged = new ArrayList<>();
        Map<String, List<String>> behind = new HashMap<>();
        String last = null;
        for (String key : before) {
            if (shown.contains(key)) {
                last = key;
            } else if (last == null) {
                merged.add(key);
            } else {
                List<String> after = behind.get(last);
                if (after == null) behind.put(last, after = new ArrayList<>());
                after.add(key);
            }
        }
        for (String key : shown) {
            merged.add(key);
            List<String> after = behind.get(key);
            if (after != null) merged.addAll(after);
        }
        return merged;
    }

    private static List<String> strings(Context c, String key) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (JSONException e) {
            LOG.e(e);
            out.clear();
        }
        return out;
    }

    // ---- what was changed on a pill ----------------------------------------------------------------

    /** By the key of the pill. That of an app that is gone stays: it may come back. */
    static Map<String, Edit> edits(@NonNull Context c) {
        Map<String, Edit> out = new LinkedHashMap<>();
        try {
            JSONObject all = new JSONObject(prefs(c).getString(EDITS, "{}"));
            for (Iterator<String> i = all.keys(); i.hasNext(); ) {
                String key = i.next();
                JSONObject o = all.getJSONObject(key);
                out.put(key, new Edit(o.has("name") ? o.getString("name") : null,
                        o.has("icon") ? o.getString("icon") : null,
                        o.has("color") ? (Integer) o.getInt("color") : null,
                        o.optBoolean("frame"), o.optBoolean("text"),
                        o.has("picture") ? o.getString("picture") : null, o.optBoolean("appIcon")));
            }
        } catch (JSONException e) {
            LOG.e(e);
        }
        return out;
    }

    private static String write(Map<String, Edit> edits) throws JSONException {
        JSONObject all = new JSONObject();
        for (Map.Entry<String, Edit> each : edits.entrySet()) {
            Edit e = each.getValue();
            JSONObject o = new JSONObject().putOpt("name", e.name).putOpt("icon", e.icon).putOpt("color", e.color);
            if (e.frame) o.put("frame", true);
            if (e.text) o.put("text", true);
            o.putOpt("picture", e.picture);
            if (e.picture != null && e.appIcon) o.put("appIcon", true);
            all.put(each.getKey(), o);
        }
        return all.toString();
    }

    static void setEdit(@NonNull Context c, @NonNull String key, @Nullable Edit edit) {
        Map<String, Edit> edits = edits(c);
        if (edit == null) edits.remove(key);
        else edits.put(key, edit);
        try {
            prefs(c).edit().putString(EDITS, write(edits)).apply();
        } catch (JSONException e) {
            LOG.e(e);
        }
    }

    // ---- hidden apps -----------------------------------------------------------------------------

    static List<String> hidden(@NonNull Context c) {
        return strings(c, HIDDEN);
    }

    static void setHidden(@NonNull Context c, @NonNull String key, boolean hide) {
        List<String> list = hidden(c);
        list.remove(key);
        if (hide) list.add(key);
        prefs(c).edit().putString(HIDDEN, new JSONArray((Collection<?>) list).toString()).apply();
    }
}
