package net.pierrox.lightning_launcher.util;

import android.content.Context;
import android.view.View;

import net.pierrox.lightning_launcher.configuration.GlobalConfig;
import net.pierrox.lightning_launcher.data.Action;
import net.pierrox.lightning_launcher_extreme.R;

import java.util.ArrayList;
import java.util.List;

/**
 * 白い熊: the body of the "Select an action" dialog, a {@link PickPanel}: which short name, description and
 * icon each action has. The names elsewhere stay the long ones of {@code ActionsDescription}.
 */
public final class ActionChooser {

    // Fork-only entries. They are NOT persisted action codes: EventActionSetup resolves each to a normal
    // LAUNCH_SHORTCUT. Negative to never collide with a real GlobalConfig.* code.
    public static final int JIYU_SHORTCUT = -1001;
    public static final int BACKUP_RESTORE = -1002;
    public static final int JIYU_PASTE = -1003;

    public interface Listener {
        void onChosen(Action action);
    }

    private ActionChooser() {
    }

    /**
     * @param actions the offered actions in display order, {@link GlobalConfig#CATEGORY} rows marking
     *                where a group starts
     */
    public static View build(Context context, List<Action> actions, Listener listener) {
        PickPanel panel = new PickPanel(context, context.getString(R.string.br_a));
        List<PickPanel.Entry> loose = new ArrayList<>();
        List<PickPanel.Entry> into = loose;
        List<Action> groups = new ArrayList<>();
        List<List<PickPanel.Entry>> contents = new ArrayList<>();
        for (Action action : actions) {
            if (action.action == GlobalConfig.CATEGORY) {
                into = new ArrayList<>();
                groups.add(action);
                contents.add(into);
                continue;
            }
            int[] words = words(action.action);
            String full = context.getString(action.label);
            into.add(new PickPanel.Entry(context, words == null ? full : context.getString(words[0]),
                    words == null ? "" : context.getString(words[1]), full,
                    actionIcon(action.action), actionDoes(action.action), () -> listener.onChosen(action)));
        }
        if (!loose.isEmpty()) {
            panel.addLoose(loose);
        }
        for (int i = 0; i < groups.size(); i++) {
            int category = groups.get(i).category;
            panel.addGroup("act_" + category, context.getString(groups.get(i).label), categoryIcon(category),
                    categoryDoes(category), contents.get(i));
        }
        return panel;
    }

    /** The short name and the description; null for an action nobody has named here. */
    private static int[] words(int action) {
        switch (action) {
            case GlobalConfig.NOTHING:
                return new int[]{R.string.pick_nothing, R.string.pick_nothing_d};
            case GlobalConfig.LAUNCH_APP:
                return new int[]{R.string.pick_launch_app, R.string.pick_launch_app_d};
            case GlobalConfig.LAUNCH_SHORTCUT:
                return new int[]{R.string.pick_launch_shortcut, R.string.pick_launch_shortcut_d};
            case GlobalConfig.LAUNCH_ITEM:
                return new int[]{R.string.pick_launch_item, R.string.pick_launch_item_d};
            case GlobalConfig.SHOW_APP_SHORTCUTS:
                return new int[]{R.string.pick_app_shortcuts, R.string.pick_app_shortcuts_d};
            case GlobalConfig.APP_DRAWER:
                return new int[]{R.string.pick_app_drawer, R.string.pick_app_drawer_d};
            case GlobalConfig.SEARCH_APP:
                return new int[]{R.string.pick_search_app, R.string.pick_search_app_d};
            case GlobalConfig.RESTART:
                return new int[]{R.string.pick_restart, R.string.pick_restart_d};
            case GlobalConfig.GO_HOME:
                return new int[]{R.string.pick_go_home, R.string.pick_go_home_d};
            case GlobalConfig.GO_HOME_ZOOM_TO_ORIGIN:
                return new int[]{R.string.pick_go_home_zoom, R.string.pick_go_home_zoom_d};
            case GlobalConfig.GO_DESKTOP_POSITION:
                return new int[]{R.string.pick_go_position, R.string.pick_go_position_d};
            case GlobalConfig.PREVIOUS_DESKTOP:
                return new int[]{R.string.pick_prev_desktop, R.string.pick_prev_desktop_d};
            case GlobalConfig.NEXT_DESKTOP:
                return new int[]{R.string.pick_next_desktop, R.string.pick_next_desktop_d};
            case GlobalConfig.SELECT_DESKTOP_TO_GO_TO:
                return new int[]{R.string.pick_ask_desktop, R.string.pick_ask_desktop_d};
            case GlobalConfig.ZOOM_TO_ORIGIN:
                return new int[]{R.string.pick_zoom_origin, R.string.pick_zoom_origin_d};
            case GlobalConfig.ZOOM_FULL_SCALE:
                return new int[]{R.string.pick_zoom_full, R.string.pick_zoom_full_d};
            case GlobalConfig.SWITCH_FULL_SCALE_OR_ORIGIN:
                return new int[]{R.string.pick_zoom_toggle, R.string.pick_zoom_toggle_d};
            case GlobalConfig.BACK:
                return new int[]{R.string.pick_back, R.string.pick_back_d};
            case GlobalConfig.LAUNCHER_MENU:
                return new int[]{R.string.pick_launcher_menu, R.string.pick_launcher_menu_d};
            case GlobalConfig.ITEM_MENU:
                return new int[]{R.string.pick_item_menu, R.string.pick_item_menu_d};
            case GlobalConfig.CUSTOM_MENU:
                return new int[]{R.string.pick_custom_menu, R.string.pick_custom_menu_d};
            case GlobalConfig.USER_MENU:
                return new int[]{R.string.pick_user_menu, R.string.pick_user_menu_d};
            case GlobalConfig.SHOW_HIDE_STATUS_BAR:
                return new int[]{R.string.pick_status_bar, R.string.pick_status_bar_d};
            case GlobalConfig.SHOW_HIDE_APP_MENU_STATUS_BAR:
                return new int[]{R.string.pick_menu_status_bar, R.string.pick_menu_status_bar_d};
            case GlobalConfig.SHOW_NOTIFICATIONS:
                return new int[]{R.string.pick_notifications, R.string.pick_notifications_d};
            case GlobalConfig.OPEN_FOLDER:
                return new int[]{R.string.pick_open_folder, R.string.pick_open_folder_d};
            case GlobalConfig.CLOSE_TOPMOST_FOLDER:
                return new int[]{R.string.pick_close_folder, R.string.pick_close_folder_d};
            case GlobalConfig.CLOSE_ALL_FOLDERS:
                return new int[]{R.string.pick_close_folders, R.string.pick_close_folders_d};
            case GlobalConfig.EDIT_LAYOUT:
                return new int[]{R.string.pick_edit_layout, R.string.pick_edit_layout_d};
            case GlobalConfig.ADD_ITEM:
                return new int[]{R.string.pick_add_item, R.string.pick_add_item_d};
            case GlobalConfig.MOVE_ITEM:
                return new int[]{R.string.pick_move_item, R.string.pick_move_item_d};
            case GlobalConfig.CUSTOMIZE_ITEM:
                return new int[]{R.string.pick_customize_item, R.string.pick_customize_item_d};
            case GlobalConfig.CUSTOMIZE_DESKTOP:
                return new int[]{R.string.pick_customize_desktop, R.string.pick_customize_desktop_d};
            case GlobalConfig.CUSTOMIZE_LAUNCHER:
                return new int[]{R.string.pick_customize_launcher, R.string.pick_customize_launcher_d};
            case GlobalConfig.OPEN_HIERARCHY_SCREEN:
                return new int[]{R.string.pick_hierarchy, R.string.pick_hierarchy_d};
            case GlobalConfig.SELECT_WALLPAPER:
                return new int[]{R.string.pick_wallpaper, R.string.pick_wallpaper_d};
            case GlobalConfig.WALLPAPER_TAP:
                return new int[]{R.string.pick_wallpaper_tap, R.string.pick_wallpaper_tap_d};
            case GlobalConfig.WALLPAPER_SECONDARY_TAP:
                return new int[]{R.string.pick_wallpaper_tap2, R.string.pick_wallpaper_tap2_d};
            case GlobalConfig.SEARCH:
                return new int[]{R.string.pick_search, R.string.pick_search_d};
            case GlobalConfig.UNLOCK_SCREEN:
                return new int[]{R.string.pick_unlock, R.string.pick_unlock_d};
            case GlobalConfig.SHOW_FLOATING_DESKTOP:
                return new int[]{R.string.pick_float_show, R.string.pick_float_show_d};
            case GlobalConfig.HIDE_FLOATING_DESKTOP:
                return new int[]{R.string.pick_float_hide, R.string.pick_float_hide_d};
            case GlobalConfig.RUN_SCRIPT:
                return new int[]{R.string.pick_run_script, R.string.pick_run_script_d};
            case GlobalConfig.SET_VARIABLE:
                return new int[]{R.string.pick_set_variable, R.string.pick_set_variable_d};
            case JIYU_SHORTCUT:
                return new int[]{R.string.pick_jiyu, R.string.pick_jiyu_d};
            case JIYU_PASTE:
                return new int[]{R.string.pick_paste_a, R.string.pick_paste_a_d};
            case BACKUP_RESTORE:
                return new int[]{R.string.pick_backup, R.string.pick_backup_d};
            default:
                return null;
        }
    }

    // --- which icon, coloured by which role ---

    private static UiIcons.Icon categoryIcon(int category) {
        switch (category) {
            case Action.CAT_LAUNCH_AND_APPS:
                return UiIcons.Icon.PLAY;
            case Action.CAT_NAVIGATION:
                return UiIcons.Icon.HOME;
            case Action.CAT_MENU_STATUS_BAR:
                return UiIcons.Icon.LIST;
            case Action.CAT_FOLDERS:
                return UiIcons.Icon.DIRECTORY;
            case Action.CAT_EDITION:
                return UiIcons.Icon.EDIT;
            case Action.CAT_EXTERNAL:
                return UiIcons.Icon.DEVICE;
            default:
                return UiIcons.Icon.CODE;
        }
    }

    /** No two neighbouring groups share a colour. */
    private static UiIcons.Does categoryDoes(int category) {
        switch (category) {
            case Action.CAT_LAUNCH_AND_APPS:
                return UiIcons.Does.CONNECT;
            case Action.CAT_NAVIGATION:
                return UiIcons.Does.MESSAGE;
            case Action.CAT_MENU_STATUS_BAR:
                return UiIcons.Does.SHARE;
            case Action.CAT_FOLDERS:
                return UiIcons.Does.CONTACT;
            case Action.CAT_EDITION:
                return UiIcons.Does.CONNECT;
            case Action.CAT_EXTERNAL:
                return UiIcons.Does.SHARE;
            default:
                return UiIcons.Does.DELETE;
        }
    }

    private static UiIcons.Icon actionIcon(int action) {
        switch (action) {
            case JIYU_SHORTCUT:
            case JIYU_PASTE:
                return UiIcons.Icon.JIYU;
            case BACKUP_RESTORE:
                return UiIcons.Icon.ARCHIVE;
            case GlobalConfig.LAUNCH_APP:
                return UiIcons.Icon.APP;
            case GlobalConfig.LAUNCH_SHORTCUT:
                return UiIcons.Icon.LINK;
            case GlobalConfig.LAUNCH_ITEM:
                return UiIcons.Icon.PLAY;
            case GlobalConfig.SHOW_APP_SHORTCUTS:
                return UiIcons.Icon.LIST;
            case GlobalConfig.APP_DRAWER:
                return UiIcons.Icon.GRID;
            case GlobalConfig.SEARCH_APP:
            case GlobalConfig.SEARCH:
                return UiIcons.Icon.SEARCH;
            case GlobalConfig.RESTART:
                return UiIcons.Icon.RESET;
            case GlobalConfig.GO_HOME:
            case GlobalConfig.GO_HOME_ZOOM_TO_ORIGIN:
                return UiIcons.Icon.HOME;
            case GlobalConfig.GO_DESKTOP_POSITION:
                return UiIcons.Icon.PIN;
            case GlobalConfig.PREVIOUS_DESKTOP:
                return UiIcons.Icon.LEFT;
            case GlobalConfig.NEXT_DESKTOP:
                return UiIcons.Icon.RIGHT;
            case GlobalConfig.SELECT_DESKTOP_TO_GO_TO:
                return UiIcons.Icon.DESKTOP;
            case GlobalConfig.ZOOM_TO_ORIGIN:
                return UiIcons.Icon.SIZE;
            case GlobalConfig.ZOOM_FULL_SCALE:
                return UiIcons.Icon.FRAME;
            case GlobalConfig.SWITCH_FULL_SCALE_OR_ORIGIN:
            case GlobalConfig.SHOW_HIDE_STATUS_BAR:
            case GlobalConfig.SHOW_HIDE_APP_MENU_STATUS_BAR:
                return UiIcons.Icon.TOGGLE;
            case GlobalConfig.BACK:
                return UiIcons.Icon.HISTORY;
            case GlobalConfig.LAUNCHER_MENU:
            case GlobalConfig.ITEM_MENU:
                return UiIcons.Icon.LIST;
            case GlobalConfig.CUSTOM_MENU:
                return UiIcons.Icon.SLIDERS;
            case GlobalConfig.USER_MENU:
                return UiIcons.Icon.STAR;
            case GlobalConfig.SHOW_NOTIFICATIONS:
                return UiIcons.Icon.BELL;
            case GlobalConfig.OPEN_FOLDER:
                return UiIcons.Icon.DIRECTORY;
            case GlobalConfig.CLOSE_TOPMOST_FOLDER:
            case GlobalConfig.CLOSE_ALL_FOLDERS:
                return UiIcons.Icon.CLOSE;
            case GlobalConfig.EDIT_LAYOUT:
                return UiIcons.Icon.EDIT;
            case GlobalConfig.ADD_ITEM:
                return UiIcons.Icon.ADD;
            case GlobalConfig.MOVE_ITEM:
                return UiIcons.Icon.MOVE;
            case GlobalConfig.CUSTOMIZE_ITEM:
                return UiIcons.Icon.SLIDERS;
            case GlobalConfig.CUSTOMIZE_DESKTOP:
                return UiIcons.Icon.DESKTOP;
            case GlobalConfig.CUSTOMIZE_LAUNCHER:
                return UiIcons.Icon.GEAR;
            case GlobalConfig.OPEN_HIERARCHY_SCREEN:
                return UiIcons.Icon.BRANCH;
            case GlobalConfig.SELECT_WALLPAPER:
                return UiIcons.Icon.IMAGE;
            case GlobalConfig.WALLPAPER_TAP:
            case GlobalConfig.WALLPAPER_SECONDARY_TAP:
                return UiIcons.Icon.POINTER;
            case GlobalConfig.UNLOCK_SCREEN:
                return UiIcons.Icon.UNLOCK;
            case GlobalConfig.SHOW_FLOATING_DESKTOP:
            case GlobalConfig.HIDE_FLOATING_DESKTOP:
                return UiIcons.Icon.LAYERS;
            case GlobalConfig.RUN_SCRIPT:
                return UiIcons.Icon.CODE;
            case GlobalConfig.SET_VARIABLE:
                return UiIcons.Icon.TEXT;
            default:
                return UiIcons.Icon.BLOCK;
        }
    }

    private static UiIcons.Does actionDoes(int action) {
        switch (action) {
            // runs, launches, adds
            case GlobalConfig.LAUNCH_APP:
            case GlobalConfig.LAUNCH_SHORTCUT:
            case GlobalConfig.LAUNCH_ITEM:
            case GlobalConfig.RESTART:
            case GlobalConfig.ADD_ITEM:
            case GlobalConfig.WALLPAPER_TAP:
            case GlobalConfig.WALLPAPER_SECONDARY_TAP:
            case GlobalConfig.RUN_SCRIPT:
                return UiIcons.Does.CONNECT;
            // moves about the desktops; edits
            case GlobalConfig.GO_HOME:
            case GlobalConfig.GO_HOME_ZOOM_TO_ORIGIN:
            case GlobalConfig.GO_DESKTOP_POSITION:
            case GlobalConfig.PREVIOUS_DESKTOP:
            case GlobalConfig.NEXT_DESKTOP:
            case GlobalConfig.SELECT_DESKTOP_TO_GO_TO:
            case GlobalConfig.BACK:
            case GlobalConfig.EDIT_LAYOUT:
            case GlobalConfig.SET_VARIABLE:
                return UiIcons.Does.MESSAGE;
            // is about one item
            case GlobalConfig.ITEM_MENU:
            case GlobalConfig.OPEN_FOLDER:
            case GlobalConfig.CUSTOMIZE_ITEM:
                return UiIcons.Does.CONTACT;
            case BACKUP_RESTORE:
            case GlobalConfig.MOVE_ITEM:
                return UiIcons.Does.SHARE;
            // hides, closes, locks
            case GlobalConfig.SHOW_HIDE_STATUS_BAR:
            case GlobalConfig.SHOW_HIDE_APP_MENU_STATUS_BAR:
            case GlobalConfig.CLOSE_TOPMOST_FOLDER:
            case GlobalConfig.CLOSE_ALL_FOLDERS:
            case GlobalConfig.UNLOCK_SCREEN:
            case GlobalConfig.HIDE_FLOATING_DESKTOP:
            case GlobalConfig.NOTHING:
                return UiIcons.Does.BLOCK;
            default:
                return UiIcons.Does.VIEW;
        }
    }
}
