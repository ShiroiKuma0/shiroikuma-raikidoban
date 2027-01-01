/*
MIT License

Copyright (c) 2022 Pierre Hébert

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/

package net.pierrox.lightning_launcher.util;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.AsyncTask;

import net.pierrox.lightning_launcher.activities.Dashboard;
import net.pierrox.lightning_launcher.data.Utils;
import net.pierrox.lightning_launcher.util.UiIcons.Does;
import net.pierrox.lightning_launcher.util.UiIcons.Icon;
import net.pierrox.lightning_launcher_extreme.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 白い熊: "Add an item", in the same {@link PickPanel} as "Select an action". The plugins are its last
 * group; they used to be a tab of their own.
 */
public class AddItemDialog extends AlertDialog {
    public static final int AI_APP = 0;
    public static final int AI_SHORTCUT = 1;
    public static final int AI_TEXT = 3;
    public static final int AI_ICON = 4;
    public static final int AI_DUMMY = 5;
    public static final int AI_FOLDER = 6;
    public static final int AI_PANEL = 7;
    public static final int AI_SIDE_BAR = 8;
    public static final int AI_WIDGET = 9;
    //    private static final int AI_LLWIDGET = 10;
    public static final int AI_BADGE = 11;
    public static final int AI_DYNAMIC_TEXT = 12;
    public static final int AI_PAGE_INDICATOR = 13;
    public static final int AI_UNLOCKER = 14;
    public static final int AI_STOP_POINT = 15;
    public static final int AI_BOOKMARK = 16;
    public static final int AI_LIGHTNING_ACTION = 17;
    public static final int AI_CUSTOM_VIEW = 18;
    // Fork-only: add a 「白い熊 自由作業盤」 shortcut item straight from jiyusagyoban's own creator.
    public static final int AI_JIYU_SHORTCUT = 19;
    // Fork-only: add the 自由作業盤 task(s) whose names 「起動作業を作る」 put on the clipboard.
    public static final int AI_JIYU_PASTE = 20;
    // 通知履歴: the desktop icon that shows 白い熊 自由作業盤's notification count.
    public static final int AI_NOTIFICATION_COUNT = 21;
    private final AddItemDialogInterface mAddItemDialogInterface;
    private final PickPanel mPanel;

    public AddItemDialog(final Context context, boolean showPlugins, final AddItemDialogInterface addItemDialogInterface) {
        super(context);

        mAddItemDialogInterface = addItemDialogInterface;
        final String[] labels = context.getResources().getStringArray(R.array.dialog_action_values);

        mPanel = new PickPanel(context, context.getString(R.string.pick_add_title));
        mPanel.addLoose(Arrays.asList(
                entry(AI_JIYU_PASTE, R.string.pick_paste_i, R.string.pick_paste_i_d, context.getString(R.string.ai_jiyu_paste), Icon.JIYU, Does.VIEW)));

        mPanel.addGroup("add_s", context.getString(R.string.ac_s), Icon.APP, Does.CONNECT, Arrays.asList(
                entry(AI_APP, R.string.pick_i_app, R.string.pick_i_app_d, labels[0], Icon.GRID, Does.CONNECT),
                entry(AI_JIYU_SHORTCUT, R.string.pick_i_jiyu, R.string.pick_i_jiyu_d, context.getString(R.string.an_ls_jiyu), Icon.JIYU, Does.VIEW),
                entry(AI_NOTIFICATION_COUNT, R.string.pick_i_count, R.string.pick_i_count_d, context.getString(R.string.ai_notification_count), Icon.JIYU, Does.VIEW),
                entry(AI_SHORTCUT, R.string.pick_i_shortcut, R.string.pick_i_shortcut_d, labels[1], Icon.LINK, Does.CONNECT),
                entry(AI_TEXT, R.string.pick_i_text, R.string.pick_i_text_d, context.getString(R.string.ai_t), Icon.TEXT, Does.MESSAGE),
                entry(AI_ICON, R.string.pick_i_icon, R.string.pick_i_icon_d, context.getString(R.string.ai_i), Icon.IMAGE, Does.VIEW)));

        mPanel.addGroup("add_c", context.getString(R.string.ac_c), Icon.DIRECTORY, Does.CONTACT, Arrays.asList(
                entry(AI_FOLDER, R.string.pick_i_folder, R.string.pick_i_folder_d, labels[4], Icon.DIRECTORY, Does.CONTACT),
                entry(AI_PANEL, R.string.pick_i_panel, R.string.pick_i_panel_d, context.getString(R.string.efolder), Icon.PANEL, Does.CONTACT),
                entry(AI_SIDE_BAR, R.string.pick_i_sidebar, R.string.pick_i_sidebar_d, context.getString(R.string.ai_sb), Icon.SIDEBAR, Does.CONTACT)));

        mPanel.addGroup("add_d", context.getString(R.string.ac_d), Icon.WIDGET, Does.SHARE, Arrays.asList(
                entry(AI_WIDGET, R.string.pick_i_widget, R.string.pick_i_widget_d, labels[2], Icon.WIDGET, Does.CONTACT),
                entry(AI_BADGE, R.string.pick_i_badge, R.string.pick_i_badge_d, context.getString(R.string.ai_b), Icon.BADGE, Does.SHARE),
                entry(AI_DYNAMIC_TEXT, R.string.pick_i_dynamic, R.string.pick_i_dynamic_d, context.getString(R.string.dtext), Icon.GAUGE, Does.MESSAGE)));

        mPanel.addGroup("add_n", context.getString(R.string.ac_n), Icon.HOME, Does.MESSAGE, Arrays.asList(
                entry(AI_BOOKMARK, R.string.pick_i_bookmark, R.string.pick_i_bookmark_d, context.getString(R.string.ai_bo), Icon.BOOKMARK, Does.MESSAGE),
                entry(AI_STOP_POINT, R.string.pick_i_stop, R.string.pick_i_stop_d, labels[5], Icon.STOP, Does.BLOCK),
                entry(AI_PAGE_INDICATOR, R.string.pick_i_pages, R.string.pick_i_pages_d, context.getString(R.string.pi), Icon.PAGES, Does.MESSAGE)));

        mPanel.addGroup("add_m", context.getString(R.string.ac_m), Icon.STAR, Does.VIEW, Arrays.asList(
                entry(AI_LIGHTNING_ACTION, R.string.pick_i_action, R.string.pick_i_action_d, context.getString(R.string.shortcut_actions), Icon.BOLT, Does.CONNECT),
                entry(AI_DUMMY, R.string.pick_i_blank, R.string.pick_i_blank_d, context.getString(R.string.ai_d), Icon.BLANK, Does.VIEW),
                entry(AI_UNLOCKER, R.string.pick_i_unlocker, R.string.pick_i_unlocker_d, context.getString(R.string.i_ul), Icon.UNLOCK, Does.BLOCK),
                entry(AI_CUSTOM_VIEW, R.string.pick_i_custom, R.string.pick_i_custom_d, context.getString(R.string.cv), Icon.CODE, Does.VIEW)));

        setView(mPanel);
        setButton(BUTTON_NEGATIVE, context.getString(android.R.string.cancel), (OnClickListener) null);

        if (showPlugins) {
            new AsyncTask<Void, Void, ArrayList<Plugin>>() {
                @Override
                protected ArrayList<Plugin> doInBackground(Void... params) {
                    Intent filter = new Intent("net.pierrox.lightning_launcher.script.PLUGIN");
                    final PackageManager pm = context.getPackageManager();
                    List<ResolveInfo> resolveInfos = pm.queryIntentActivities(filter, PackageManager.MATCH_ALL);
                    ArrayList<Plugin> plugins = new ArrayList<>(resolveInfos.size() + 1);
                    for (ResolveInfo ri : resolveInfos) {
                        Intent intent = new Intent();
                        intent.setComponent(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name));
                        plugins.add(new Plugin(ri.loadLabel(pm), ri.loadIcon(pm), intent));
                    }
                    Collections.sort(plugins, new Comparator<Plugin>() {
                        @Override
                        public int compare(Plugin lhs, Plugin rhs) {
                            return Utils.sItemNameCollator.compare(lhs.label, rhs.label);
                        }
                    });
                    return plugins;
                }

                @Override
                protected void onPostExecute(ArrayList<Plugin> plugins) {
                    addPlugins(context, plugins);
                }
            }.execute((Void) null);
        }
    }

    // The last group: the installed plugins, held for their page in the store, and the way to more.
    private void addPlugins(Context context, ArrayList<Plugin> plugins) {
        ArrayList<PickPanel.Entry> entries = new ArrayList<>();
        for (final Plugin plugin : plugins) {
            entries.add(new PickPanel.Entry(plugin.label, plugin.intent.getComponent().getPackageName(), plugin.label, plugin.icon,
                    () -> {
                        mAddItemDialogInterface.onPluginClicked(plugin);
                        dismiss();
                    }).hold(() -> {
                        mAddItemDialogInterface.onPluginLongClicked(plugin);
                        dismiss();
                    }));
        }
        Intent more = new Intent();
        more.setComponent(new ComponentName(context, Dashboard.class));
        final Plugin search = new Plugin(context.getString(R.string.ls_b), null, more);
        entries.add(new PickPanel.Entry(context, context.getString(R.string.pick_p_more), context.getString(R.string.pick_p_more_d),
                search.label, Icon.GLOBE, Does.CONTACT, () -> {
                    mAddItemDialogInterface.onPluginClicked(search);
                    dismiss();
                }));
        mPanel.addGroup("add_p", context.getString(R.string.ad_p), Icon.PLUG, Does.CONNECT, entries);
    }

    private PickPanel.Entry entry(final int id, int name, int note, String fullName, Icon icon, Does does) {
        Context c = getContext();
        return new PickPanel.Entry(c, c.getString(name), c.getString(note), fullName, icon, does, () -> {
            mAddItemDialogInterface.onBuiltinItemClicked(id);
            dismiss();
        }).enabled(mAddItemDialogInterface.isDialogAddItemEnabled(id));
    }

    @Override
    protected void onStart() {
        super.onStart();
        // 「白い熊 雷起動盤 UI」: give the picker the same yellow chrome border as the themed dialogs.
        UiDialogStyler.style(this);
    }

    public interface AddItemDialogInterface {
        boolean isDialogAddItemEnabled(int id);

        void onBuiltinItemClicked(int id);

        void onPluginClicked(Plugin plugin);

        void onPluginLongClicked(Plugin plugin);
    }

    public static class Plugin {
        public CharSequence label;
        public Drawable icon;
        public Intent intent;

        public Plugin(CharSequence label, Drawable icon, Intent intent) {
            this.label = label;
            this.icon = icon;
            this.intent = intent;
        }
    }
}
