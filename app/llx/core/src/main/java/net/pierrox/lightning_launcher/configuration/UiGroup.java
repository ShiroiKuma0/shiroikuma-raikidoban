package net.pierrox.lightning_launcher.configuration;

import net.pierrox.lightning_launcher.R;

/** A logical section in the 「白い熊 雷起動盤 UI」 screen: foundation + one group per chrome surface. */
public enum UiGroup {
    FOUNDATION(R.string.llui_group_foundation),
    ICONS(R.string.llui_group_icons),
    MENUS(R.string.llui_group_menus),
    DIALOGS(R.string.llui_group_dialogs),
    SETTINGS(R.string.llui_group_settings),
    TOOLBARS(R.string.llui_group_toolbars),
    BUTTONS(R.string.llui_group_buttons),
    FILTERS(R.string.llui_group_filters),
    FILE_DIALOG(R.string.llui_group_file_dialog),
    SHARE(R.string.llui_group_share),
    GEOMETRY(R.string.llui_group_geometry);

    public final int labelRes;

    UiGroup(int labelRes) {
        this.labelRes = labelRes;
    }
}
