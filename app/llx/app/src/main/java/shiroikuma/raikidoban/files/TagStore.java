package shiroikuma.raikidoban.files;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import shiroikuma.raikidoban.RkUi;

/**
 * What the file dialog remembers. Order, looks and hidden ones are kept beside the UI page's settings
 * and travel in its export; the directories used last and the path of the tag list belong to this
 * phone and stay in a file of their own.
 */
public final class TagStore {

    private static final String PREFS = "rkd_file_dialog";
    private static final String KEY_USED = "used";
    private static final String KEY_TAGS = "tag_list";
    static final int USED_MOST = 6;

    private static List<TagNames.Tag> tags = Collections.emptyList();
    private static String tagsKey = "";

    private TagStore() {
    }

    private static SharedPreferences own(@NonNull Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SharedPreferences ui(@NonNull Context c) {
        return c.getApplicationContext().getSharedPreferences(RkUi.PREFS, Context.MODE_PRIVATE);
    }

    // ---- the tag list ----------------------------------------------------------------------------

    @Nullable
    public static String path(@NonNull Context c) {
        String p = own(c).getString(KEY_TAGS, null);
        return p == null || p.isEmpty() ? null : p;
    }

    public static void setPath(@NonNull Context c, @NonNull String path) {
        own(c).edit().putString(KEY_TAGS, path).apply();
    }

    /** The tag list of the setting, read again only when the file has changed; empty without one. */
    static List<TagNames.Tag> tags(@NonNull Context c) {
        String path = path(c);
        String key = path == null ? "" : path + "@" + new File(path).lastModified();
        if (!key.equals(tagsKey)) {
            tags = path == null ? Collections.<TagNames.Tag>emptyList() : read(new File(path));
            tagsKey = key;
        }
        return tags;
    }

    private static List<TagNames.Tag> read(File f) {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return TagNames.parseList(out.toString("UTF-8"));
        } catch (IOException e) {
            // an unreadable list is no list: the search still works on the words of the names
            return Collections.emptyList();
        }
    }

    // ---- order, look, hidden ones ----------------------------------------------------------------

    static String order(@NonNull Context c) {
        return ui(c).getString("fd_order", "name");
    }

    static void setOrder(@NonNull Context c, @NonNull String order) {
        ui(c).edit().putString("fd_order", order).apply();
    }

    static boolean hidden(@NonNull Context c) {
        return ui(c).getBoolean("fd_hidden", false);
    }

    static void setHidden(@NonNull Context c, boolean shown) {
        ui(c).edit().putBoolean("fd_hidden", shown).apply();
    }

    static String look(@NonNull Context c, @NonNull String use) {
        return ui(c).getString("fd_look_" + use, "pictures".equals(use) ? "tiles" : "columns");
    }

    static void setLook(@NonNull Context c, @NonNull String use, @NonNull String look) {
        ui(c).edit().putString("fd_look_" + use, look).apply();
    }

    // ---- the directories used last ----------------------------------------------------------------

    /** The directories the dialog was finished in, the newest first, without those that are gone. */
    static List<File> used(@NonNull Context c) {
        List<File> out = new ArrayList<>();
        for (String p : own(c).getString(KEY_USED, "").split("\n")) {
            if (!p.isEmpty() && new File(p).isDirectory()) out.add(new File(p));
        }
        return out;
    }

    static void addUsed(@NonNull Context c, @NonNull File dir) {
        List<String> all = new ArrayList<>();
        all.add(dir.getAbsolutePath());
        for (String p : own(c).getString(KEY_USED, "").split("\n")) {
            // one more than is shown, for the one that is open is left out of the menu
            if (!p.isEmpty() && !all.contains(p) && all.size() <= USED_MOST) all.add(p);
        }
        own(c).edit().putString(KEY_USED, android.text.TextUtils.join("\n", all)).apply();
    }
}
