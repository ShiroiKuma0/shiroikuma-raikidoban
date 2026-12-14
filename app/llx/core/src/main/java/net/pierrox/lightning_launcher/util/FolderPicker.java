package net.pierrox.lightning_launcher.util;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.Html;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import net.pierrox.lightning_launcher.R;
import net.pierrox.lightning_launcher.configuration.GlobalConfig;
import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher.data.EmbeddedFolder;
import net.pierrox.lightning_launcher.data.Folder;
import net.pierrox.lightning_launcher.data.Item;
import net.pierrox.lightning_launcher.data.Page;
import net.pierrox.lightning_launcher.data.Shortcut;
import net.pierrox.lightning_launcher.data.Utils;
import net.pierrox.lightning_launcher.data.Widget;
import net.pierrox.lightning_launcher.engine.LightningEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;

/**
 * The "Select a folder" chooser of the "open folder" action. A bare list of labels said nothing about
 * which of several like-named folders was meant, so this one is nearly as large as the screen and
 * shows, for every folder: where it sits (grouped by desktop, with the path through panels and parent
 * folders), how many items it holds, its contents on demand (the arrow at the row's start unfolds
 * them) and a pill that renames the folder itself. A search field narrows the list by folder name
 * or by the label of an item inside.
 * <p>
 * Tapping a row's name picks the folder. Renaming writes the label of the underlying {@link Folder}
 * item and saves its page at once, as this dialog is also opened from activities that never save the
 * launcher's pages themselves.
 */
public final class FolderPicker {

    private static final int GROUP_APP_DRAWER = 10000;
    private static final int GROUP_USER_MENU = 10001;
    private static final int GROUP_ELSEWHERE = 10002;

    private final Context mContext;
    private final LightningEngine mEngine;
    private final Utils.OnFolderSelectionDialogDone mListener;
    private final HashSet<Integer> mUnfolded = new HashSet<>();
    private final float mDensity;
    private LinearLayout mList;
    private AlertDialog mDialog;
    private int mWidthPx;
    private boolean mPicked;
    private String mFilter = "";

    private FolderPicker(Context context, LightningEngine engine, Utils.OnFolderSelectionDialogDone listener) {
        mContext = context;
        mEngine = engine;
        mListener = listener;
        mDensity = context.getResources().getDisplayMetrics().density;
    }

    public static AlertDialog create(Context context, LightningEngine engine,
                                     Utils.OnFolderSelectionDialogDone listener) {
        return new FolderPicker(context, engine, listener).build();
    }

    // --- the model ---

    private static final class Entry {
        Folder folder;
        int group;
        String groupLabel;
        String path;
        String name;
    }

    private ArrayList<Entry> collect() {
        // Load every page first: the opener lookup below only searches loaded pages.
        int[] ids = mEngine.getPageManager().getAllPagesIds();
        ArrayList<Entry> entries = new ArrayList<>();
        for (int p : ids) {
            Page page = mEngine.getOrLoadPage(p);
            for (Item item : page.items) {
                if (item.getClass() == Folder.class) {
                    Entry e = new Entry();
                    e.folder = (Folder) item;
                    e.name = plainLabel(e.folder);
                    entries.add(e);
                }
            }
        }
        for (Entry e : entries) {
            locate(mContext, mEngine, e);
        }
        Collections.sort(entries, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                if (a.group != b.group) return a.group < b.group ? -1 : 1;
                int c = a.path.compareToIgnoreCase(b.path);
                return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
            }
        });
        return entries;
    }

    /** Walk from the folder's page up through its openers until a desktop (or another root) is reached. */
    private static void locate(Context mContext, LightningEngine mEngine, Entry e) {
        ArrayList<String> parts = new ArrayList<>();
        HashSet<Integer> seen = new HashSet<>();
        int p = e.folder.getPage().id;
        while (true) {
            if (Page.isDashboard(p)) {
                GlobalConfig gc = mEngine.getGlobalConfig();
                int index = -1;
                if (gc.screensOrder != null) {
                    for (int i = 0; i < gc.screensOrder.length; i++) {
                        if (gc.screensOrder[i] == p) index = i;
                    }
                }
                String name = index >= 0 && gc.screensNames != null && index < gc.screensNames.length
                        ? gc.screensNames[index] : null;
                if (name == null || name.length() == 0) name = String.valueOf(p);
                e.group = index >= 0 ? index : 5000 + p;
                e.groupLabel = mContext.getString(R.string.fp_desktop, name);
                break;
            }
            if (p == Page.APP_DRAWER_PAGE || p == Page.MERGED_APP_DRAWER_PAGE) {
                e.group = GROUP_APP_DRAWER;
                e.groupLabel = mContext.getString(R.string.fp_app_drawer);
                break;
            }
            if (p == Page.USER_MENU_PAGE) {
                e.group = GROUP_USER_MENU;
                e.groupLabel = mContext.getString(R.string.fp_user_menu);
                break;
            }
            Folder opener = seen.add(p) ? mEngine.findFirstFolderPageOpener(p) : null;
            if (opener == null) {
                e.group = GROUP_ELSEWHERE;
                e.groupLabel = mContext.getString(R.string.fp_elsewhere);
                break;
            }
            parts.add(0, opener instanceof EmbeddedFolder
                    ? mContext.getString(R.string.fp_in_panel)
                    : mContext.getString(R.string.fp_in_folder, plainLabel(opener)));
            p = opener.getPage().id;
        }
        e.path = TextUtils.join(" › ", parts);
    }

    /**
     * One line saying which folder a folder page belongs to: its name, then the desktop it is on and
     * the path through panels and parent folders — what the chooser shows, for every place that names
     * a folder an action opens. Null when no folder opens that page.
     */
    public static String describe(Context context, LightningEngine engine, int folderPage) {
        Entry e = null;
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) {
                // The opener lookup only searches loaded pages, so load them all and look again.
                for (int p : engine.getPageManager().getAllPagesIds()) {
                    engine.getOrLoadPage(p);
                }
            }
            Folder opener = engine.findFirstFolderPageOpener(folderPage);
            if (opener == null) continue;
            e = new Entry();
            e.folder = opener;
            locate(context, engine, e);
            if (e.group != GROUP_ELSEWHERE) break;
        }
        if (e == null) return null;
        String name = e.folder instanceof EmbeddedFolder
                ? context.getString(R.string.fp_in_panel) : plainLabel(e.folder);
        if (name.length() == 0) name = context.getString(R.string.fp_unnamed);
        return name + "  ·  " + e.groupLabel + (e.path.length() > 0 ? " › " + e.path : "");
    }

    private static String plainLabel(Shortcut s) {
        String l = s.getLabel();
        if (l == null) return "";
        CharSequence h = Html.fromHtml(l);
        return h.length() > 0 ? h.toString().trim() : l;
    }

    // --- the dialog ---

    private AlertDialog build() {
        DisplayMetrics dm = mContext.getResources().getDisplayMetrics();
        mWidthPx = Math.round(dm.widthPixels * 0.96f);
        final int heightPx = Math.round(dm.heightPixels * 0.92f);

        mList = new LinearLayout(mContext);
        mList.setOrientation(LinearLayout.VERTICAL);
        mList.setPadding(dp(12), dp(4), dp(12), dp(8));
        ScrollView scroll = new ScrollView(mContext);
        scroll.addView(mList, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        // The search field: narrows the list to folders whose name, or one of whose items, matches.
        android.widget.EditText search = new android.widget.EditText(mContext);
        search.setHint(R.string.fp_search);
        search.setSingleLine(true);
        // A plain text field: TYPE_TEXT_FLAG_NO_SUGGESTIONS would tell the keyboard not to compose, and
        // Japanese input is composition (kana -> kanji) from the first key.
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setTextSize(16);
        search.setTextColor(UiTheme.color(UiSlot.DIALOG_TEXT));
        search.setHintTextColor(UiTheme.color(UiSlot.NOTE));
        search.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TEXT, Typeface.NORMAL));
        search.setTag(R.id.llui_styled, Boolean.TRUE);
        // A bare frame, not UiPills.background(): that one carries a ripple, which a focused text
        // field shows as a standing fill.
        android.graphics.drawable.GradientDrawable frame = new android.graphics.drawable.GradientDrawable();
        frame.setCornerRadius(dp(100));
        frame.setColor(android.graphics.Color.TRANSPARENT);
        frame.setStroke(Math.max(1, dp(UiPills.REGULAR_DP)), UiTheme.color(UiSlot.ACCENT));
        search.setBackground(frame);
        search.setPadding(dp(16), dp(8), dp(16), dp(8));
        UiIcons.onRow(search, UiIcons.Icon.SEARCH, UiIcons.Does.VIEW);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence t, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence t, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable t) {
                mFilter = t.toString().trim().toLowerCase(java.util.Locale.getDefault());
                fill();
            }
        });

        // The list has a fixed height — the screen less the title, the search field and the button
        // bar — so the dialog is large from the start and does not jump in size whenever a folder is
        // unfolded. The holder takes the first focus, so the keyboard stays away until the field is tapped.
        LinearLayout holder = new LinearLayout(mContext);
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.setFocusable(true);
        holder.setFocusableInTouchMode(true);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(16), dp(4), dp(16), dp(4));
        holder.addView(search, slp);
        holder.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(dp(160), heightPx - dp(206))));

        AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
        builder.setTitle(R.string.sf);
        builder.setView(holder);
        builder.setNegativeButton(android.R.string.cancel, null);
        mDialog = builder.create();
        mDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (!mPicked) mListener.onNoFolderSelected();
            }
        });
        mDialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                UiDialogStyler.style((Dialog) d);
                Window w = ((Dialog) d).getWindow();
                if (w != null) {
                    w.setLayout(mWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
                }
            }
        });
        fill();
        return mDialog;
    }

    private void fill() {
        mList.removeAllViews();
        ArrayList<Entry> entries = collect();
        if (entries.isEmpty()) {
            mList.addView(note(mContext.getString(R.string.fp_none), 15), rowParams(dp(12)));
            return;
        }
        String group = null;
        boolean any = false;
        for (Entry e : entries) {
            if (!matches(e)) continue;
            any = true;
            if (!e.groupLabel.equals(group)) {
                group = e.groupLabel;
                mList.addView(header(e), rowParams(dp(14)));
            }
            mList.addView(row(e));
        }
        if (!any) {
            mList.addView(note(mContext.getString(R.string.fp_no_match), 15), rowParams(dp(12)));
        }
    }

    /** The filter matches a folder by its name, or by the label of any item it holds. */
    private boolean matches(Entry e) {
        if (mFilter.length() == 0) return true;
        java.util.Locale locale = java.util.Locale.getDefault();
        if (e.name.toLowerCase(locale).contains(mFilter)) return true;
        for (Item item : e.folder.getOrLoadFolderPage().items) {
            String l = item instanceof Shortcut ? plainLabel((Shortcut) item)
                    : item instanceof Widget ? ((Widget) item).getAppWidgetLabel() : item.getName();
            if (l != null && l.toLowerCase(locale).contains(mFilter)) return true;
        }
        return false;
    }

    private View header(Entry e) {
        TextView t = new TextView(mContext);
        t.setText(e.groupLabel);
        t.setTextColor(UiTheme.color(UiSlot.DIALOG_TITLE));
        t.setTextSize(14);
        t.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TITLE, Typeface.BOLD));
        t.setTag(R.id.llui_styled, Boolean.TRUE);
        UiIcons.Icon icon = e.group == GROUP_APP_DRAWER ? UiIcons.Icon.GRID
                : e.group == GROUP_USER_MENU ? UiIcons.Icon.LIST
                : e.group == GROUP_ELSEWHERE ? UiIcons.Icon.HELP : UiIcons.Icon.DESKTOP;
        UiIcons.onRow(t, icon, UiIcons.Does.VIEW);
        t.setPadding(dp(4), dp(6), dp(4), dp(6));

        LinearLayout box = new LinearLayout(mContext);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(t);
        View line = new View(mContext);
        line.setBackgroundColor(UiPills.divider());
        box.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
        return box;
    }

    private View row(final Entry e) {
        final Folder folder = e.folder;
        final int text = UiTheme.color(UiSlot.DIALOG_TEXT);

        LinearLayout box = new LinearLayout(mContext);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout line = new LinearLayout(mContext);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(56));
        box.addView(line);

        final LinearLayout contents = new LinearLayout(mContext);
        contents.setOrientation(LinearLayout.VERTICAL);
        contents.setPadding(dp(48), 0, dp(4), dp(10));
        box.addView(contents);

        // The arrow: unfolds the folder's contents below the row.
        final View arrow = new View(mContext);
        FrameLayout arrowTarget = new FrameLayout(mContext);
        arrowTarget.addView(arrow, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        arrowTarget.setContentDescription(mContext.getString(R.string.fp_contents));
        arrowTarget.setBackground(rowRipple());
        line.addView(arrowTarget, new LinearLayout.LayoutParams(dp(44), dp(48)));

        // The folder's own icon and name: picks the folder.
        LinearLayout pick = new LinearLayout(mContext);
        pick.setOrientation(LinearLayout.HORIZONTAL);
        pick.setGravity(Gravity.CENTER_VERTICAL);
        pick.setBackground(rowRipple());
        pick.setPadding(dp(4), dp(6), dp(8), dp(6));
        View icon = new View(mContext);
        Drawable own = iconOf(folder, 32);
        icon.setBackground(own != null ? own
                : UiIcons.drawable(mContext, UiIcons.Icon.DIRECTORY, UiIcons.color(UiIcons.Does.CONTACT), 28f));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(32), dp(32));
        ilp.setMarginEnd(dp(12));
        pick.addView(icon, ilp);

        LinearLayout texts = new LinearLayout(mContext);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(mContext);
        name.setText(e.name.length() > 0 ? e.name : mContext.getString(R.string.fp_unnamed));
        name.setTextColor(text);
        name.setTextSize(17);
        name.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TEXT, Typeface.NORMAL));
        name.setTag(R.id.llui_styled, Boolean.TRUE);
        texts.addView(name);
        int count = folder.getOrLoadFolderPage().items.size();
        String where = mContext.getResources().getQuantityString(R.plurals.fp_items, count, count)
                + "  ·  " + e.groupLabel + (e.path.length() > 0 ? " › " + e.path : "");
        texts.addView(note(where, 12.5f));
        pick.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(pick, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Rename: an action, so a pill — with its label where the dialog is wide enough for one.
        int edit = UiIcons.color(UiIcons.Does.MESSAGE);
        boolean wide = mWidthPx / mDensity >= 520;
        String renameLabel = mContext.getString(R.string.br_r);
        LinearLayout rename = UiPills.iconPill(mContext, wide ? renameLabel : "",
                UiIcons.drawable(mContext, UiIcons.Icon.EDIT, edit, 20f), edit, false, false, false);
        if (!wide) {
            // icon only: drop the gap the pill keeps for its label
            View only = rename.getChildAt(0);
            ((LinearLayout.LayoutParams) only.getLayoutParams()).setMarginEnd(0);
            rename.getChildAt(1).setVisibility(View.GONE);
        }
        rename.setContentDescription(renameLabel);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMarginStart(dp(8));
        rlp.setMarginEnd(dp(4));
        line.addView(rename, rlp);

        final Runnable showState = new Runnable() {
            @Override
            public void run() {
                boolean open = mUnfolded.contains(folder.getId());
                arrow.setBackground(UiIcons.drawable(mContext,
                        open ? UiIcons.Icon.DOWN : UiIcons.Icon.RIGHT, UiTheme.color(UiSlot.ACCENT), 20f));
                contents.removeAllViews();
                contents.setVisibility(open ? View.VISIBLE : View.GONE);
                if (open) fillContents(contents, folder);
            }
        };
        showState.run();

        arrowTarget.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!mUnfolded.remove(folder.getId())) mUnfolded.add(folder.getId());
                showState.run();
            }
        });
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mPicked = true;
                mListener.onFolderSelected(folder.getLabel(), folder.getFolderPageId());
                mDialog.dismiss();
            }
        });
        rename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rename(folder);
            }
        });
        return box;
    }

    private void rename(final Folder folder) {
        Utils.createTextInputDialog(mContext, R.string.lh, folder.getLabel(), new Utils.OnTextInputDialogDone() {
            @Override
            public void onTextInputDone(String value) {
                folder.setLabel(value);
                folder.notifyChanged();
                folder.getPage().save();
                // Other rows name this folder in their path, and the order may change: lay out anew.
                fill();
            }
        }).show();
    }

    /** The folder's items, as a grid of icon + label cells — as many columns as the width holds. */
    private void fillContents(LinearLayout into, Folder folder) {
        ArrayList<Item> items = folder.getOrLoadFolderPage().items;
        if (items.isEmpty()) {
            into.addView(note(mContext.getString(R.string.fp_empty), 13));
            return;
        }
        int available = mWidthPx - dp(24 + 48 + 4 + 16);
        int columns = Math.max(1, available / dp(190));
        LinearLayout line = null;
        int inLine = 0;
        for (Item item : items) {
            if (line == null || inLine == columns) {
                line = new LinearLayout(mContext);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setWeightSum(columns);
                into.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                inLine = 0;
            }
            line.addView(cell(item), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            inLine++;
        }
    }

    private View cell(Item item) {
        String label;
        UiIcons.Icon fallback;
        if (item instanceof Folder) {
            label = plainLabel((Shortcut) item);
            fallback = item instanceof EmbeddedFolder ? UiIcons.Icon.FRAME : UiIcons.Icon.DIRECTORY;
            if (item instanceof EmbeddedFolder && label.length() == 0) {
                label = mContext.getString(R.string.efolder);
            }
        } else if (item instanceof Shortcut) {
            label = plainLabel((Shortcut) item);
            fallback = UiIcons.Icon.APP;
        } else if (item instanceof Widget) {
            label = ((Widget) item).getAppWidgetLabel();
            fallback = UiIcons.Icon.WIDGET;
        } else {
            label = item.getName();
            fallback = UiIcons.Icon.FRAME;
        }
        if (label == null || label.length() == 0) {
            label = item.getName();
        }
        if (label == null || label.length() == 0) {
            label = mContext.getString(R.string.fp_unnamed);
        }

        LinearLayout cell = new LinearLayout(mContext);
        cell.setOrientation(LinearLayout.HORIZONTAL);
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.setPadding(0, dp(4), dp(10), dp(4));
        View icon = new View(mContext);
        Drawable own = item instanceof Shortcut ? iconOf((Shortcut) item, 26) : null;
        icon.setBackground(own != null ? own
                : UiIcons.drawable(mContext, fallback, UiIcons.color(UiIcons.Does.CONTACT), 22f));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
        ilp.setMarginEnd(dp(8));
        cell.addView(icon, ilp);
        TextView t = new TextView(mContext);
        t.setText(label);
        t.setTextColor(UiTheme.color(UiSlot.DIALOG_TEXT));
        t.setTextSize(14);
        t.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TEXT, Typeface.NORMAL));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setTag(R.id.llui_styled, Boolean.TRUE);
        cell.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return cell;
    }

    /** The item's icon as the launcher draws it (custom file first), scaled down for a list. */
    private Drawable iconOf(Shortcut s, int sizeDp) {
        try {
            File file = s.getCustomIconFile();
            if (!file.exists()) file = s.getDefaultIconFile();
            if (!file.exists()) return null;
            int want = dp(sizeDp);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= want && o.outHeight / (sample * 2) >= want) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            return b == null ? null : new BitmapDrawable(mContext.getResources(), b);
        } catch (Throwable t) {
            return null;
        }
    }

    // --- small parts ---

    private TextView note(String text, float sp) {
        TextView t = new TextView(mContext);
        t.setText(text);
        t.setTextColor(UiTheme.color(UiSlot.NOTE));
        t.setTextSize(sp);
        t.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TEXT, Typeface.NORMAL));
        t.setTag(R.id.llui_styled, Boolean.TRUE);
        return t;
    }

    private Drawable rowRipple() {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(UiPills.ripple(UiTheme.color(UiSlot.ACCENT))),
                null, new android.graphics.drawable.ColorDrawable(0xFFFFFFFF));
    }

    private LinearLayout.LayoutParams rowParams(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * mDensity);
    }
}
