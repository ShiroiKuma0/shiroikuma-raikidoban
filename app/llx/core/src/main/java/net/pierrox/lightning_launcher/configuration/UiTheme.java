package net.pierrox.lightning_launcher.configuration;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.TextView;

import net.pierrox.lightning_launcher.util.UiPills;

/**
 * Resolves a {@link UiSlot} to its effective colour / typeface / size and applies it at render time.
 *
 * Colour: the user's override if set, else a cascade — a group slot inherits its parent foundation
 * slot's resolved colour (foundation slots return their literal default). Font: any text slot inherits
 * the global chrome font (the foundation {@link UiSlot#TEXT} family / weight / size) unless it sets its
 * own. With nothing stored, every slot resolves to today's yellow-on-black look.
 */
public final class UiTheme {

    /** Default border width (dp) for a border slot when the user has not set one. */
    public static final int DEFAULT_BORDER_DP = 2;
    /** Default corner radius (dp) for a button when the user has not set one. */
    public static final int DEFAULT_BUTTON_CORNER_DP = 6;
    /** Default corner radius (dp) for a dialog panel when the user has not set one. */
    public static final int DEFAULT_DIALOG_CORNER_DP = 12;
    /** Default corner radius (dp) for the bubble/menu panel — its native rounding. */
    public static final int DEFAULT_MENU_CORNER_DP = 8;

    private UiTheme() {
    }

    public static int color(UiSlot slot) {
        int override = UiConfig.get().getOverride(slot.key);
        if (override != UiConfig.UNSET) {
            return override;
        }
        return defaultColor(slot);
    }

    private static int defaultColor(UiSlot slot) {
        if (slot.isFoundation) {
            return slot.defaultColor;
        }
        UiSlot parent = slot.parent();
        int base = parent != null ? color(parent) : slot.defaultColor;
        if (slot == UiSlot.PREF_SUMMARY) {
            base = adjustAlpha(base, 0.6f);
        } else if (slot == UiSlot.FD_STAND_BACK) {
            base = UiPills.blend(color(UiSlot.DIALOG_BG), base, 0.5f);
        } else if (slot == UiSlot.FD_ROW_LINE) {
            base = UiPills.blend(color(UiSlot.DIALOG_BG), base, 0.3f);
        } else if (slot == UiSlot.SH_TILE) {
            base = UiPills.blend(color(UiSlot.DIALOG_BG), base, 0.7f);
        }
        return base;
    }

    /** Effective border width (dp) for a border slot: the user's value, or {@link #DEFAULT_BORDER_DP}. */
    public static int borderWidthDp(UiSlot slot) {
        int v = UiConfig.get().getBorderWidth(slot.key);
        if (v < 0) {
            // the fold-under's frame is the thin one of the filter look
            return slot == UiSlot.FILTER_PANEL_BORDER ? 1 : DEFAULT_BORDER_DP;
        }
        return v;
    }

    /** Effective corner radius (dp): the user's value, or the slot's default (see {@link #defaultCornerDp}). */
    public static int cornerRadiusDp(UiSlot slot) {
        int v = UiConfig.get().getCornerRadius(slot.key);
        return v < 0 ? defaultCornerDp(slot) : v;
    }

    /** Unset-default corner radius (dp): panels round more (12) than buttons (6). */
    public static int defaultCornerDp(UiSlot slot) {
        if (slot == UiSlot.MENU_BORDER) {
            return DEFAULT_MENU_CORNER_DP;
        }
        if (slot == UiSlot.FILTER_PANEL_BORDER) {
            return 14;
        }
        boolean panel = slot == UiSlot.DIALOG_BORDER || slot == UiSlot.GEOM_PANEL_BORDER;
        return panel ? DEFAULT_DIALOG_CORNER_DP : DEFAULT_BUTTON_CORNER_DP;
    }

    public static int adjustAlpha(int color, float factor) {
        int alpha = Math.round(Color.alpha(color) * factor);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    // --- font resolution (the global chrome font cascades from the foundation TEXT slot) ---

    public static String family(UiSlot slot) {
        UiConfig c = UiConfig.get();
        if (c.hasFontFamily(slot.key)) {
            return c.getFontFamily(slot.key);
        }
        return slot == UiSlot.TEXT ? "" : family(UiSlot.TEXT);
    }

    public static int weight(UiSlot slot) {
        UiConfig c = UiConfig.get();
        if (c.hasFontWeight(slot.key)) {
            return c.getFontWeight(slot.key);
        }
        return slot == UiSlot.TEXT ? 0 : weight(UiSlot.TEXT);
    }

    public static int size(UiSlot slot) {
        UiConfig c = UiConfig.get();
        if (c.hasFontSize(slot.key)) {
            return c.getFontSize(slot.key);
        }
        return slot == UiSlot.TEXT ? 0 : size(UiSlot.TEXT);
    }

    public static Typeface typeface(UiSlot slot, int baseStyle) {
        return UiFonts.typeface(family(slot), weight(slot), baseStyle);
    }

    // --- apply helpers ---

    /** Apply a slot's colour, and (if it is a text slot) its typeface + size, to a text view. */
    public static void applyTo(TextView tv, UiSlot slot) {
        if (tv == null) {
            return;
        }
        tv.setTextColor(color(slot));
        if (slot.hasFont) {
            applyFont(tv, slot);
        }
    }

    /** Apply only a text slot's typeface + size (keeps the view's own colour). */
    public static void applyFont(TextView tv, UiSlot slot) {
        if (tv == null) {
            return;
        }
        tv.setTypeface(typeface(slot, Typeface.NORMAL));
        int sp = size(slot);
        if (sp > 0) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        }
    }

    public static void applyStatusBar(Activity activity, UiSlot slot) {
        if (activity != null) {
            activity.getWindow().setStatusBarColor(color(slot));
        }
    }

    /**
     * Paint the text nobody painted. Walks {@code root} and gives {@code slot}'s colour to every
     * {@link TextView} still carrying the platform's own: an unpainted view is white or a light grey
     * (the stock themes never touch {@code textColorPrimary}, see values-night/styles.xml), while every
     * colour this app sets on purpose is chromatic — or black, which is left alone too. Typefaces are
     * never touched, so an icon font, a monospace editor or a font preview keeps its face.
     * <p>
     * List rows are built after this call and again on every recycle, so each {@link AdapterView} found
     * also gets a hierarchy listener that paints a row as the list attaches it. Rows of a spinner's
     * dropdown live in another window and are out of reach — those adapters paint their own rows (see
     * {@code UiSpinnerAdapter}).
     * <p>
     * This is the safety net under the explicit per-render-point styling, not a replacement for it: a
     * view that must carry a specific slot (a title, a button, an inherited-action row) is painted by
     * its own code, and this walk then leaves it alone.
     */
    public static void paintUnstyledText(View root, UiSlot slot) {
        if (root != null) {
            paintUnstyledText(root, color(slot));
        }
    }

    private static void paintUnstyledText(View view, int color) {
        if (view instanceof TextView) {
            paintUnstyledText((TextView) view, color);
            return;
        }
        if (view instanceof AdapterView) {
            ((AdapterView<?>) view).setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override
                public void onChildViewAdded(View parent, View child) {
                    paintUnstyledText(child, color);
                }

                @Override
                public void onChildViewRemoved(View parent, View child) {
                }
            });
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                paintUnstyledText(group.getChildAt(i), color);
            }
        }
    }

    private static void paintUnstyledText(TextView tv, int color) {
        ColorStateList colors = tv.getTextColors();
        if (colors != null && !isPlatformDefault(colors.getDefaultColor())) {
            return;
        }
        // Keep a disabled state so a greyed out row still reads as unavailable.
        tv.setTextColor(new ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[0]},
                new int[]{adjustAlpha(color, 0.4f), color}));
    }

    /** True for the platform's unpainted text: white or a light grey, translucent or not. */
    private static boolean isPlatformDefault(int color) {
        int r = Color.red(color);
        return r >= 0x80 && r == Color.green(color) && r == Color.blue(color);
    }
}
