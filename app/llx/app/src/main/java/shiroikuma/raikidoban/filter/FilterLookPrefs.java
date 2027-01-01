package shiroikuma.raikidoban.filter;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import shiroikuma.raikidoban.RkUi;

/**
 * shiroikuma-raikidoban (白い熊, 2026-12-20; ported from 白い熊 応用管理, 2026-12-15): what the filter look
 * remembers per screen — whether the fold-under is open and in which size, the order of the group
 * lines, the order of the chips inside each group, the pins of the row (in their row order) and the
 * chosen state. Kept in the UI page's own file ({@link RkUi#PREFS}), so it travels in the
 * export's “ui” category; “Reset filter order” in Maintenance clears the orders and pins.
 *
 * <p>Keys: {@code fl_<screen>.open}, {@code .wide}, {@code .state}, {@code .groups},
 * {@code .chips.<group>}, {@code .pins}. Lists are joined with U+001F, a pin is
 * {@code <group>U+001E<chip>}. A screen key and a group or chip id are stored: never rename.
 */
public final class FilterLookPrefs {
    private FilterLookPrefs() {
    }

    /** Every key of this class starts so: {@link RkUi#reset()} clears them with the page. */
    public static final String PREFIX = "fl_";
    private static final String SEP = "\u001F";
    public static final String PIN_SEP = "\u001E";

    @NonNull
    private static SharedPreferences sp(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(RkUi.PREFS, Context.MODE_PRIVATE);
    }

    @NonNull
    private static String k(@NonNull String screen, @NonNull String what) {
        return PREFIX + screen + "." + what;
    }

    public static boolean isOpen(@NonNull Context context, @NonNull String screen) {
        return sp(context).getBoolean(k(screen, "open"), false);
    }

    public static void setOpen(@NonNull Context context, @NonNull String screen, boolean open) {
        sp(context).edit().putBoolean(k(screen, "open"), open).apply();
    }

    public static boolean isWide(@NonNull Context context, @NonNull String screen) {
        return sp(context).getBoolean(k(screen, "wide"), false);
    }

    public static void setWide(@NonNull Context context, @NonNull String screen, boolean wide) {
        sp(context).edit().putBoolean(k(screen, "wide"), wide).apply();
    }

    /** The chosen state, null for “All”. */
    @Nullable
    public static String state(@NonNull Context context, @NonNull String screen) {
        String s = sp(context).getString(k(screen, "state"), null);
        return TextUtils.isEmpty(s) ? null : s;
    }

    public static void setState(@NonNull Context context, @NonNull String screen, @Nullable String state) {
        sp(context).edit().putString(k(screen, "state"), state == null ? "" : state).apply();
    }

    @NonNull
    private static List<String> list(@NonNull Context context, @NonNull String key) {
        String s = sp(context).getString(key, null);
        if (TextUtils.isEmpty(s)) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(s.split(SEP)));
    }

    private static void putList(@NonNull Context context, @NonNull String key, @NonNull List<String> list) {
        sp(context).edit().putString(key, TextUtils.join(SEP, list)).apply();
    }

    @NonNull
    public static List<String> groupOrder(@NonNull Context context, @NonNull String screen) {
        return list(context, k(screen, "groups"));
    }

    public static void setGroupOrder(@NonNull Context context, @NonNull String screen, @NonNull List<String> order) {
        putList(context, k(screen, "groups"), order);
    }

    @NonNull
    public static List<String> chipOrder(@NonNull Context context, @NonNull String screen, @NonNull String group) {
        return list(context, k(screen, "chips." + group));
    }

    public static void setChipOrder(@NonNull Context context, @NonNull String screen, @NonNull String group,
                                    @NonNull List<String> order) {
        putList(context, k(screen, "chips." + group), order);
    }

    /** The pins, or null when this screen's pins were never set (the screen's defaults apply). */
    @Nullable
    public static List<String> pins(@NonNull Context context, @NonNull String screen) {
        if (!sp(context).contains(k(screen, "pins"))) return null;
        return list(context, k(screen, "pins"));
    }

    public static void setPins(@NonNull Context context, @NonNull String screen, @NonNull List<String> pins) {
        putList(context, k(screen, "pins"), pins);
    }

    @NonNull
    public static String pin(@NonNull String group, @NonNull String chip) {
        return group + PIN_SEP + chip;
    }

    /** “Reset filter order”: every screen's group order, chip order and pins back to the defaults. */
    public static void resetOrder(@NonNull Context context) {
        SharedPreferences s = sp(context);
        SharedPreferences.Editor e = s.edit();
        for (String key : s.getAll().keySet()) {
            if (!key.startsWith(PREFIX)) continue;
            if (key.endsWith(".groups") || key.endsWith(".pins") || key.contains(".chips.")) e.remove(key);
        }
        e.apply();
    }

    /** Everything of this class — with “Reset everything on this page”. */
    public static void clearAll(@NonNull SharedPreferences.Editor e, @NonNull SharedPreferences s) {
        for (String key : s.getAll().keySet()) {
            if (key.startsWith(PREFIX) && key.contains(".")) e.remove(key);
        }
    }
}
