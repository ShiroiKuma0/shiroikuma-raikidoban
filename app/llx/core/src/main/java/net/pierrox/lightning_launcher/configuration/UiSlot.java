package net.pierrox.lightning_launcher.configuration;

import net.pierrox.lightning_launcher.R;

import java.util.ArrayList;
import java.util.List;

/**
 * One customizable chrome element. Foundation slots own a literal default colour (today's
 * yellow-on-black) and are the cascade roots; every group slot inherits its COLOUR from a parent
 * foundation slot (via {@link #parentKey}) until given an explicit override. FONT, for any text slot,
 * always inherits from the foundation {@link #TEXT} slot (the single global chrome font) unless the
 * slot sets its own family / weight / size. See {@link UiTheme} for resolution.
 */
public enum UiSlot {

    // --- Foundation (cascade roots; literal defaults = today's look) ---
    BACKGROUND("llui_background", UiGroup.FOUNDATION, R.string.llui_background, true, false, null, 0xFF000000),
    TEXT("llui_text", UiGroup.FOUNDATION, R.string.llui_text, true, true, null, 0xFFFFFF00),
    ACCENT("llui_accent", UiGroup.FOUNDATION, R.string.llui_accent, true, false, null, 0xFFFFFF00),
    // Roles of the black-yellow look that are not a cascade root: each keeps its own literal default
    // (parent = none), like DIALOG_INHERITED. NOTE is the dim gold of explanations and of the left rule
    // beside an explained row; SWITCH_OFF the opaque dim yellow of a switch that is off (never an alpha
    // fade — that reads as disabled); DELETE the red a destructive pill lends to frame, icon and label.
    NOTE("llui_note", UiGroup.FOUNDATION, R.string.llui_note, false, false, null, 0xFFC8C800),
    SWITCH_OFF("llui_switch_off", UiGroup.FOUNDATION, R.string.llui_switch_off, false, false, null, 0xFF8C8C00),
    DELETE("llui_delete", UiGroup.FOUNDATION, R.string.llui_delete, false, false, null, 0xFFFF0000),

    // --- Icon roles: an icon is coloured by what its row DOES (a menu is read by colour before it is
    // read by word). A row that merely views / opens / configures takes the accent, so it has no slot. ---
    ICON_CONNECT("llui_icon_connect", UiGroup.ICONS, R.string.llui_icon_connect, false, false, null, 0xFF00A550),
    ICON_MESSAGE("llui_icon_message", UiGroup.ICONS, R.string.llui_icon_message, false, false, null, 0xFF0066FF),
    ICON_CONTACT("llui_icon_contact", UiGroup.ICONS, R.string.llui_icon_contact, false, false, null, 0xFF00B0FF),
    ICON_SHARE("llui_icon_share", UiGroup.ICONS, R.string.llui_icon_share, false, false, null, 0xFFFF8000),
    ICON_BLOCK("llui_icon_block", UiGroup.ICONS, R.string.llui_icon_block, false, false, null, 0xFFFF3D7F),

    // --- Launcher menus (bubble) ---
    MENU_TEXT("llui_menu_text", UiGroup.MENUS, R.string.llui_menu_text, false, true, "llui_text", 0),
    MENU_BG("llui_menu_bg", UiGroup.MENUS, R.string.llui_menu_bg, false, false, "llui_background", 0),
    MENU_ACCENT("llui_menu_accent", UiGroup.MENUS, R.string.llui_menu_accent, false, false, "llui_accent", 0),
    // Frame around the bubble/menu panel. Colour cascades from TEXT (yellow by default); its WIDTH and
    // corner RADIUS are stored separately (defaults {@link UiTheme#DEFAULT_BORDER_DP} / the bubble's
    // native {@link UiTheme#DEFAULT_MENU_CORNER_DP}). Width 0 = no border, radius 0 = square.
    MENU_BORDER("llui_menu_border", UiGroup.MENUS, R.string.llui_menu_border, false, false, "llui_text", 0),

    // --- Custom dialogs (Gestures / Fold matrix / pickers / flashes) ---
    DIALOG_TEXT("llui_dialog_text", UiGroup.DIALOGS, R.string.llui_dialog_text, false, true, "llui_text", 0),
    // Action text of a Gestures-overview row whose action is INHERITED from the global default (i.e. not
    // set on this desktop/item). Default a vivid blue (DodgerBlue) so inherited rows stand apart from the
    // yellow set-here rows; parent = none so it keeps this literal default instead of inheriting TEXT's yellow.
    DIALOG_INHERITED("llui_dialog_inherited", UiGroup.DIALOGS, R.string.llui_dialog_inherited, false, false, null, 0xFF1E90FF),
    DIALOG_BG("llui_dialog_bg", UiGroup.DIALOGS, R.string.llui_dialog_bg, false, false, "llui_background", 0),
    // Title defaults to TEXT (yellow), not the accent — a yellow title reads better on the black panel.
    DIALOG_TITLE("llui_dialog_title", UiGroup.DIALOGS, R.string.llui_dialog_title, false, true, "llui_text", 0),
    DIALOG_BUTTON("llui_dialog_button", UiGroup.DIALOGS, R.string.llui_dialog_button, false, true, "llui_accent", 0),
    // Frame around dialog panels (shortcut picker, action chooser, the action list, the Backup/Restore
    // dialogs, …). Colour cascades from TEXT (yellow by default); its WIDTH and corner RADIUS are stored
    // separately (see UiConfig; defaults {@link UiTheme#DEFAULT_BORDER_DP} / {@link UiTheme#DEFAULT_DIALOG_CORNER_DP}).
    // Width 0 = no border, radius 0 = square.
    DIALOG_BORDER("llui_dialog_border", UiGroup.DIALOGS, R.string.llui_dialog_border, false, false, "llui_text", 0),

    // --- Settings & Customize preference pages ---
    PREF_TITLE("llui_pref_title", UiGroup.SETTINGS, R.string.llui_pref_title, false, true, "llui_text", 0),
    PREF_SUMMARY("llui_pref_summary", UiGroup.SETTINGS, R.string.llui_pref_summary, false, true, "llui_text", 0),
    PREF_CATEGORY("llui_pref_category", UiGroup.SETTINGS, R.string.llui_pref_category, false, true, "llui_accent", 0),
    PREF_BG("llui_pref_bg", UiGroup.SETTINGS, R.string.llui_pref_bg, false, false, "llui_background", 0),

    // --- Toolbars + status bar ---
    TOOLBAR_BG("llui_toolbar_bg", UiGroup.TOOLBARS, R.string.llui_toolbar_bg, false, false, "llui_background", 0),
    TOOLBAR_TEXT("llui_toolbar_text", UiGroup.TOOLBARS, R.string.llui_toolbar_text, false, true, "llui_accent", 0),
    TOOLBAR_ICON("llui_toolbar_icon", UiGroup.TOOLBARS, R.string.llui_toolbar_icon, false, false, "llui_accent", 0),
    STATUSBAR_BG("llui_statusbar_bg", UiGroup.TOOLBARS, R.string.llui_statusbar_bg, false, false, "llui_background", 0),

    // --- Push buttons (e.g. the Backup/Restore screen). BUTTON_BORDER carries the border WIDTH and the
    // corner RADIUS (see UiConfig); width 0 = no border, radius 0 = square. ---
    BUTTON_BG("llui_button_bg", UiGroup.BUTTONS, R.string.llui_button_bg, false, false, "llui_background", 0),
    BUTTON_TEXT("llui_button_text", UiGroup.BUTTONS, R.string.llui_button_text, false, true, "llui_text", 0),
    BUTTON_BORDER("llui_button_border", UiGroup.BUTTONS, R.string.llui_button_border, false, false, "llui_text", 0),

    // --- Filters (the one filter look: the app drawer's search field, share bar, filter row and
    // fold-under). FILTER_BASE frames what has no meaning of its own (the field, 族, "All", a sort
    // order); the two states keep their own colours. FILTER_PANEL_BORDER carries the fold-under's frame
    // WIDTH and corner RADIUS. The other measures (frame of a filter that is on, glow, bar height and
    // dimming) are dp sizes in UiConfig. ---
    FILTER_TEXT("llui_filter_text", UiGroup.FILTERS, R.string.llui_filter_text, false, true, "llui_text", 0),
    FILTER_BG("llui_filter_bg", UiGroup.FILTERS, R.string.llui_filter_bg, false, false, "llui_background", 0),
    FILTER_BASE("llui_filter_base", UiGroup.FILTERS, R.string.llui_filter_base, false, false, "llui_accent", 0),
    FILTER_VISIBLE("llui_filter_visible", UiGroup.FILTERS, R.string.llui_filter_visible, false, false, null, 0xFF00C060),
    FILTER_HIDDEN("llui_filter_hidden", UiGroup.FILTERS, R.string.llui_filter_hidden, false, false, null, 0xFF2979FF),
    FILTER_VIOLET("llui_filter_violet", UiGroup.FILTERS, R.string.llui_filter_violet, false, false, null, 0xFFB070FF),
    FILTER_BADGE("llui_filter_badge", UiGroup.FILTERS, R.string.llui_filter_badge, false, false, "llui_accent", 0),
    FILTER_PANEL_BORDER("llui_filter_panel_border", UiGroup.FILTERS, R.string.llui_filter_panel_border, false, false, "llui_accent", 0),

    // --- The file dialog and the share dialog (package shiroikuma.raikidoban of the app). Each takes the
    // colour of the role named last until it is set; STAND_BACK, ROW_LINE and TILE are mixed into the
    // dialog ground (see UiTheme.defaultColor). ---
    FD_SAVE("llui_fd_save", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_save, R.string.rkd_ui_n_fd_save, "llui_icon_share"),
    FD_DIRECTORY("llui_fd_directory", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_directory, R.string.rkd_ui_n_fd_directory, "llui_icon_message"),
    FD_OPEN("llui_fd_open", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_open, R.string.rkd_ui_n_fd_open, "llui_icon_contact"),
    FD_NAME("llui_fd_name", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_name, R.string.rkd_ui_n_fd_name, "llui_icon_contact"),
    FD_TOOL("llui_fd_tool", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_tool, R.string.rkd_ui_n_fd_tool, "llui_accent"),
    FD_STAND_BACK("llui_fd_stand_back", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_stand_back, R.string.rkd_ui_n_fd_stand_back, "llui_dialog_text"),
    FD_MARK("llui_fd_mark", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_mark, R.string.rkd_ui_n_fd_mark, "llui_accent"),
    FD_ROW_LINE("llui_fd_row_line", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_row_line, R.string.rkd_ui_n_fd_row_line, "llui_accent"),
    FD_GRIP("llui_fd_grip", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_grip, R.string.rkd_ui_n_fd_grip, "llui_accent"),
    FD_TAGS("llui_fd_tags", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_tags, R.string.rkd_ui_n_fd_tags, "llui_icon_contact"),
    FD_SIGN_NAME("llui_fd_sign_name", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_sign_name, R.string.rkd_ui_n_fd_sign_name, "llui_icon_block"),
    FD_SIGN_REGEX("llui_fd_sign_regex", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_sign_regex, R.string.rkd_ui_n_fd_sign_regex, "llui_icon_share"),
    FD_HELP("llui_fd_help", UiGroup.FILE_DIALOG, R.string.rkd_ui_c_fd_help, R.string.rkd_ui_n_fd_help, "llui_icon_message"),

    SH_FRAME("llui_sh_frame", UiGroup.SHARE, R.string.rkd_ui_c_sh_frame, R.string.rkd_ui_n_sh_frame, "llui_menu_border"),
    SH_NAME("llui_sh_name", UiGroup.SHARE, R.string.rkd_ui_c_sh_name, R.string.rkd_ui_n_sh_name, "llui_menu_text"),
    SH_ADD("llui_sh_add", UiGroup.SHARE, R.string.rkd_ui_c_sh_add, R.string.rkd_ui_n_sh_add, "llui_icon_share"),
    SH_COUNT("llui_sh_count", UiGroup.SHARE, R.string.rkd_ui_c_sh_count, R.string.rkd_ui_n_sh_count, "llui_note"),
    SH_COUNT_GROUND("llui_sh_count_ground", UiGroup.SHARE, R.string.rkd_ui_c_sh_count_ground, R.string.rkd_ui_n_sh_count_ground, "llui_dialog_bg"),
    SH_GRIP("llui_sh_grip", UiGroup.SHARE, R.string.rkd_ui_c_sh_grip, R.string.rkd_ui_n_sh_grip, "llui_accent"),
    SH_TILE("llui_sh_tile", UiGroup.SHARE, R.string.rkd_ui_c_sh_tile, R.string.rkd_ui_n_sh_tile, "llui_accent"),
    SH_CHOSEN("llui_sh_chosen", UiGroup.SHARE, R.string.rkd_ui_c_sh_chosen, R.string.rkd_ui_n_sh_chosen, "llui_accent"),
    SH_CAUTION("llui_sh_caution", UiGroup.SHARE, R.string.rkd_ui_c_sh_caution, R.string.rkd_ui_n_sh_caution, "llui_icon_share"),

    // --- Geometry box (the in-editor resize / reposition / re-layer panel). Split per region:
    // the panel, the top value tiles, the +/- cross, and the bottom layer-ordering buttons. Each
    // *_BORDER slot carries the border WIDTH + corner RADIUS; *_GLYPH / *_ICON tint the +/- text
    // and the z-order icons. Per-element sizes are stored as dp sizes in UiConfig, not here. ---
    GEOM_PANEL_BG("llui_geom_panel_bg", UiGroup.GEOMETRY, R.string.llui_geom_panel_bg, false, false, "llui_background", 0),
    GEOM_PANEL_BORDER("llui_geom_panel_border", UiGroup.GEOMETRY, R.string.llui_geom_panel_border, false, false, "llui_text", 0),
    GEOM_TILE_BG("llui_geom_tile_bg", UiGroup.GEOMETRY, R.string.llui_geom_tile_bg, false, false, "llui_background", 0),
    GEOM_TILE_BORDER("llui_geom_tile_border", UiGroup.GEOMETRY, R.string.llui_geom_tile_border, false, false, "llui_text", 0),
    GEOM_TILE_TEXT("llui_geom_tile_text", UiGroup.GEOMETRY, R.string.llui_geom_tile_text, false, true, "llui_text", 0),
    GEOM_CROSS_BG("llui_geom_cross_bg", UiGroup.GEOMETRY, R.string.llui_geom_cross_bg, false, false, "llui_background", 0),
    GEOM_CROSS_BORDER("llui_geom_cross_border", UiGroup.GEOMETRY, R.string.llui_geom_cross_border, false, false, "llui_text", 0),
    GEOM_CROSS_GLYPH("llui_geom_cross_glyph", UiGroup.GEOMETRY, R.string.llui_geom_cross_glyph, false, false, "llui_text", 0),
    GEOM_ZORDER_BG("llui_geom_zorder_bg", UiGroup.GEOMETRY, R.string.llui_geom_zorder_bg, false, false, "llui_background", 0),
    GEOM_ZORDER_BORDER("llui_geom_zorder_border", UiGroup.GEOMETRY, R.string.llui_geom_zorder_border, false, false, "llui_text", 0),
    GEOM_ZORDER_ICON("llui_geom_zorder_icon", UiGroup.GEOMETRY, R.string.llui_geom_zorder_icon, false, false, "llui_text", 0);

    public final String key;
    public final UiGroup group;
    public final int labelRes;
    /** What the colour is for, in a line under its name on the UI page; 0 for none. */
    public final int noteRes;
    public final boolean isFoundation;
    /** True for concrete text elements: family / weight / size are configurable. */
    public final boolean hasFont;
    /** Key of the foundation slot this one inherits its COLOUR from (null for foundation slots). */
    public final String parentKey;
    /** Literal default colour for foundation slots (ignored for group slots, which inherit). */
    public final int defaultColor;

    /** A colour with a note, which takes another role's colour until it is set. */
    UiSlot(String key, UiGroup group, int labelRes, int noteRes, String parentKey) {
        this(key, group, labelRes, noteRes, false, false, parentKey, 0);
    }

    UiSlot(String key, UiGroup group, int labelRes, boolean isFoundation, boolean hasFont,
           String parentKey, int defaultColor) {
        this(key, group, labelRes, 0, isFoundation, hasFont, parentKey, defaultColor);
    }

    UiSlot(String key, UiGroup group, int labelRes, int noteRes, boolean isFoundation, boolean hasFont,
           String parentKey, int defaultColor) {
        this.noteRes = noteRes;
        this.key = key;
        this.group = group;
        this.labelRes = labelRes;
        this.isFoundation = isFoundation;
        this.hasFont = hasFont;
        this.parentKey = parentKey;
        this.defaultColor = defaultColor;
    }

    public UiSlot parent() {
        return parentKey == null ? null : byKey(parentKey);
    }

    /** A frame/stroke slot — it carries a border WIDTH and a corner RADIUS in addition to a colour. */
    public boolean isBorder() {
        return key.endsWith("_border");
    }

    public static UiSlot byKey(String key) {
        for (UiSlot s : values()) {
            if (s.key.equals(key)) {
                return s;
            }
        }
        return null;
    }

    public static List<UiSlot> forGroup(UiGroup group) {
        List<UiSlot> out = new ArrayList<>();
        for (UiSlot s : values()) {
            if (s.group == group) {
                out.add(s);
            }
        }
        return out;
    }
}
