package shiroikuma.raikidoban.filter;

import android.content.Context;
import android.util.DisplayMetrics;
import android.util.TypedValue;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;


import net.pierrox.lightning_launcher.configuration.UiConfig;
import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher.views.DrawerFilterHead;

import shiroikuma.raikidoban.RkUi;

/**
 * The colours and measures of the filter look — the black-yellow skill's “Filters — one look for every
 * list that is narrowed” — for the file dialog and the list of apps. The colours are the
 * {@code RkUi.C_FL_*} roles; the measures the UI page has (section “Filters”) are read from there.
 */
public final class FilterStyle {
    private FilterStyle() {
    }

    public static final String FIELD_FRAME = RkUi.C_FL_FIELD_FRAME;
    public static final String FIELD_TEXT = RkUi.C_FL_FIELD_TEXT;
    public static final String FIELD_HINT = RkUi.C_FL_FIELD_HINT;
    public static final String COUNT_FOUND = RkUi.C_FL_COUNT_FOUND;
    public static final String COUNT_TOTAL = RkUi.C_FL_COUNT_TOTAL;
    public static final String CLEAR_ALL = RkUi.C_FL_CLEAR_ALL;
    public static final String BASE = RkUi.C_FL_BASE;
    public static final String BADGE_GROUND = RkUi.C_FL_BADGE_GROUND;
    public static final String BADGE_TEXT = RkUi.C_FL_BADGE_TEXT;
    public static final String PANEL_FRAME = RkUi.C_FL_PANEL_FRAME;
    public static final String PANEL_GROUND = RkUi.C_FL_PANEL_GROUND;
    public static final String HELP = RkUi.C_FL_HELP;
    public static final String DROP_MARK = RkUi.C_FL_DROP_MARK;
    public static final String GREEN = RkUi.C_FL_GREEN;
    public static final String RED = RkUi.C_FL_RED;
    public static final String ORANGE = RkUi.C_FL_ORANGE;
    public static final String BLUE = RkUi.C_FL_BLUE;
    public static final String LIGHT_BLUE = RkUi.C_FL_LIGHT_BLUE;
    public static final String ROSE = RkUi.C_FL_ROSE;
    public static final String VIOLET = RkUi.C_FL_VIOLET;

    @ColorInt
    public static int color(@NonNull Context context, @NonNull String key) {
        return RkUi.i(key);
    }

    // ---- measures ----

    /** A measure of the filter look. Those the UI page offers for the app drawer hold here too. */
    public static final class Measure {
        final String key;
        final float def;
        /** "dp", "sp" or "%". */
        final String unit;

        Measure(@NonNull String key, float def, @NonNull String unit) {
            this.key = key;
            this.def = def;
            this.unit = unit;
        }
    }

    public static final Measure FRAME_OFF = new Measure("fl_m_frame_off", 1.25f, "dp");
    public static final Measure FRAME_ON = new Measure("fl_m_frame_on", 3f, "dp");
    public static final Measure GLOW = new Measure("fl_m_glow", 5f, "dp");
    public static final Measure GLOW_STRENGTH = new Measure("fl_m_glow_strength", 70f, "%");
    public static final Measure CHIP_HEIGHT = new Measure("fl_m_chip_height", 30f, "dp");
    public static final Measure CHIP_TEXT = new Measure("fl_m_chip_text", 13f, "sp");
    public static final Measure FIELD_HEIGHT = new Measure("fl_m_field_height", 42f, "dp");
    public static final Measure FIELD_FRAME_W = new Measure("fl_m_field_frame", 1.25f, "dp");
    public static final Measure BAR_HEIGHT = new Measure("fl_m_bar_height", 5f, "dp");
    public static final Measure BAR_CHOSEN = new Measure("fl_m_bar_chosen", 9f, "dp");
    public static final Measure BAR_DIM = new Measure("fl_m_bar_dim", 38f, "%");
    public static final Measure BAR_MIN = new Measure("fl_m_bar_min", 14f, "dp");
    public static final Measure ROUND_BUTTON = new Measure("fl_m_round_button", 34f, "dp");
    public static final Measure BADGE = new Measure("fl_m_badge", 16f, "dp");
    public static final Measure PANEL_FRAME_W = new Measure("fl_m_panel_frame", 1.25f, "dp");
    public static final Measure PANEL_RADIUS = new Measure("fl_m_panel_radius", 14f, "dp");

    public static float get(@NonNull Context context, @NonNull Measure m) {
        if (m == PANEL_FRAME_W && UiConfig.get().hasBorderWidth(UiSlot.FILTER_PANEL_BORDER.key)) {
            return UiTheme.borderWidthDp(UiSlot.FILTER_PANEL_BORDER);
        }
        if (m == PANEL_RADIUS) return UiTheme.cornerRadiusDp(UiSlot.FILTER_PANEL_BORDER);
        String size = m == FRAME_ON ? DrawerFilterHead.SIZE_ON_FRAME : m == GLOW ? DrawerFilterHead.SIZE_GLOW
                : m == BAR_HEIGHT ? DrawerFilterHead.SIZE_BAR : m == BAR_DIM ? DrawerFilterHead.SIZE_DIM : null;
        return size != null && UiConfig.get().hasSize(size) ? UiConfig.get().getSize(size) : m.def;
    }

    /** A measure in pixels ("dp" measures) — or in scaled pixels for "sp". */
    public static float px(@NonNull Context context, @NonNull Measure m) {
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float v = get(context, m);
        if ("sp".equals(m.unit)) {
            return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, dm);
        }
        return v * dm.density;
    }

    /** {@code px} of a plain dp value — for spacing that is not a role. */
    public static int dp(@NonNull Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    /** The glow colour of an ink: the ink at the glow strength. */
    @ColorInt
    public static int glowOf(@NonNull Context context, @ColorInt int ink) {
        float strength = get(context, GLOW_STRENGTH) / 100f;
        int a = Math.round(android.graphics.Color.alpha(ink) * strength);
        return (ink & 0x00FFFFFF) | (a << 24);
    }

    /** An ink dimmed to the share bar's dim percentage. */
    @ColorInt
    public static int dimmed(@NonNull Context context, @ColorInt int ink) {
        float f = get(context, BAR_DIM) / 100f;
        int a = Math.round(android.graphics.Color.alpha(ink) * f);
        return (ink & 0x00FFFFFF) | (a << 24);
    }

    /** The colour of a group heading: one of the UI page's seven section colours. */
    @ColorInt
    public static int section(@NonNull Context context, @NonNull String secKey) {
        return color(context, secKey);
    }
}
