package shiroikuma.raikidoban;

import android.content.Context;

import androidx.annotation.NonNull;

import net.pierrox.lightning_launcher.configuration.UiConfig;
import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher.util.UiPills;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The colours of the file dialog, the share dialog and their filters: each name stands for a role of
 * the UI page ({@link UiSlot}), so that what is set there is what is drawn here.
 */
public final class RkUi {

    /** Where the dialogs keep what they remember: the UI page's own preferences, which the export carries. */
    public static final String PREFS = UiConfig.PREFS;

    public static final String C_DLG_BG = UiSlot.DIALOG_BG.key;
    public static final String C_DLG_TEXT = UiSlot.DIALOG_TEXT.key;
    public static final String C_DLG_TEXT2 = UiSlot.NOTE.key;
    public static final String C_DLG_BORDER = UiSlot.DIALOG_BORDER.key;
    public static final String C_DLG_ICON = UiSlot.DIALOG_BORDER.key;
    public static final String C_DLG_BTN_TEXT = UiSlot.DIALOG_BUTTON.key;
    public static final String C_DLG_BTN_FRAME = UiSlot.DIALOG_BUTTON.key;
    public static final String C_DLG_BTN_MAIN = UiSlot.DIALOG_BUTTON.key;
    public static final String C_MENU_TEXT = UiSlot.MENU_TEXT.key;
    public static final String C_MENU_FRAME = UiSlot.MENU_BORDER.key;
    /** No role of its own: the darker accent of every divider of the app. */
    public static final String C_MENU_DIVIDER = "divider";
    public static final String C_WARN = UiSlot.DELETE.key;
    public static final String C_BAR_FG = UiSlot.ACCENT.key;

    public static final String C_FL_FIELD_FRAME = UiSlot.FILTER_BASE.key;
    public static final String C_FL_FIELD_TEXT = UiSlot.FILTER_TEXT.key;
    public static final String C_FL_FIELD_HINT = UiSlot.NOTE.key;
    public static final String C_FL_COUNT_FOUND = UiSlot.FILTER_BASE.key;
    public static final String C_FL_COUNT_TOTAL = UiSlot.NOTE.key;
    public static final String C_FL_CLEAR_ALL = UiSlot.FILTER_BASE.key;
    public static final String C_FL_BASE = UiSlot.FILTER_BASE.key;
    public static final String C_FL_BADGE_GROUND = UiSlot.FILTER_BADGE.key;
    public static final String C_FL_BADGE_TEXT = UiSlot.FILTER_BG.key;
    public static final String C_FL_PANEL_FRAME = UiSlot.FILTER_PANEL_BORDER.key;
    public static final String C_FL_PANEL_GROUND = UiSlot.FILTER_BG.key;
    public static final String C_FL_HELP = UiSlot.NOTE.key;
    public static final String C_FL_DROP_MARK = UiSlot.FILTER_BASE.key;
    public static final String C_FL_GREEN = UiSlot.ICON_CONNECT.key;
    public static final String C_FL_RED = UiSlot.DELETE.key;
    public static final String C_FL_ORANGE = UiSlot.ICON_SHARE.key;
    public static final String C_FL_BLUE = UiSlot.ICON_MESSAGE.key;
    public static final String C_FL_LIGHT_BLUE = UiSlot.ICON_CONTACT.key;
    public static final String C_FL_ROSE = UiSlot.ICON_BLOCK.key;
    public static final String C_FL_VIOLET = UiSlot.FILTER_VIOLET.key;

    public static final String C_FD_SAVE = UiSlot.FD_SAVE.key;
    public static final String C_FD_DIRECTORY = UiSlot.FD_DIRECTORY.key;
    public static final String C_FD_OPEN = UiSlot.FD_OPEN.key;
    public static final String C_FD_NAME = UiSlot.FD_NAME.key;
    public static final String C_FD_TOOL = UiSlot.FD_TOOL.key;
    public static final String C_FD_STAND_BACK = UiSlot.FD_STAND_BACK.key;
    public static final String C_FD_MARK = UiSlot.FD_MARK.key;
    public static final String C_FD_ROW_LINE = UiSlot.FD_ROW_LINE.key;
    public static final String C_FD_GRIP = UiSlot.FD_GRIP.key;
    public static final String C_FD_TAGS = UiSlot.FD_TAGS.key;
    public static final String C_FD_SIGN_NAME = UiSlot.FD_SIGN_NAME.key;
    public static final String C_FD_SIGN_REGEX = UiSlot.FD_SIGN_REGEX.key;
    public static final String C_FD_HELP = UiSlot.FD_HELP.key;

    public static final String C_SH_FRAME = UiSlot.SH_FRAME.key;
    public static final String C_SH_NAME = UiSlot.SH_NAME.key;
    public static final String C_SH_ADD = UiSlot.SH_ADD.key;
    public static final String C_SH_COUNT = UiSlot.SH_COUNT.key;
    public static final String C_SH_COUNT_GROUND = UiSlot.SH_COUNT_GROUND.key;
    public static final String C_SH_GRIP = UiSlot.SH_GRIP.key;
    public static final String C_SH_TILE = UiSlot.SH_TILE.key;
    public static final String C_SH_CHOSEN = UiSlot.SH_CHOSEN.key;
    public static final String C_SH_CAUTION = UiSlot.SH_CAUTION.key;

    private static final Map<String, UiSlot> SLOTS = new HashMap<>();

    static {
        for (UiSlot s : UiSlot.values()) SLOTS.put(s.key, s);
    }

    private RkUi() {
    }

    public static int i(@NonNull String key) {
        return C_MENU_DIVIDER.equals(key) ? UiPills.divider() : UiTheme.color(SLOTS.get(key));
    }

    public static float dp(@NonNull Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    /** The frame of a dialog, in pixels. */
    public static int dialogFrame(@NonNull Context c) {
        return Math.round(dp(c, UiTheme.borderWidthDp(UiSlot.DIALOG_BORDER)));
    }

    /** The colours chosen before, newest first, then the house colours. */
    @NonNull
    public static List<Integer> recentColors() {
        List<Integer> out = new ArrayList<>();
        for (int c : UiConfig.get().getRecentColors()) out.add(c);
        for (int c : new int[]{0xFFFFFF00, 0xFFFF8000, 0xFF0066FF, 0xFF00B0FF, 0xFF00A550, 0xFFFF0000, 0xFFFF3D7F, 0xFFB070FF, 0xFF000000}) {
            if (!out.contains(c)) out.add(c);
        }
        return out;
    }

    public static void rememberColor(int color) {
        UiConfig.get().addRecentColor(color);
    }
}
