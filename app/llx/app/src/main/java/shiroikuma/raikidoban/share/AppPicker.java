package shiroikuma.raikidoban.share;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import shiroikuma.raikidoban.LOG;
import net.pierrox.lightning_launcher_extreme.R;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import shiroikuma.raikidoban.RkTheme;
import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;
import shiroikuma.raikidoban.files.Look;
import shiroikuma.raikidoban.files.TagNames;
import shiroikuma.raikidoban.filter.FilterHead;
import shiroikuma.raikidoban.filter.FilterModel;

/**
 * The list of the installed apps, for choosing the icon of one (after {@code SkAppPicker.kt} of 白い熊
 * 書類管理): by name, under the house search field — every word in the name or the app ID, found / all, ✕ —
 * and 族, which leaves the sister apps only. The names are read in the background, and so is each icon,
 * when its row comes into view.
 */
final class AppPicker {

    interface OnIcon {
        void on(@NonNull Drawable icon);
    }

    private static final String SISTER_PREFIX = "shiroikuma.";
    private static final String SISTER_META_DATA = "shiroikuma.automation.contract";

    private static final class App {
        final ApplicationInfo info;
        final String name;
        final String words;
        final boolean sister;
        @Nullable
        Drawable icon;

        App(ApplicationInfo info, String name) {
            this.info = info;
            this.name = name;
            words = TagNames.fold(name + "\n" + info.packageName);
            // Ours by their app ID, and those that declare the contract for their data.
            sister = info.packageName.startsWith(SISTER_PREFIX)
                    || info.metaData != null && info.metaData.containsKey(SISTER_META_DATA);
        }
    }

    private final Activity a;
    private final PackageManager pm;
    private final OnIcon onIcon;
    private final Panel panel;
    private final FilterHead head;
    private final RecyclerView list;
    private final GridLayoutManager grid;
    private final Rows rows = new Rows();
    private final ExecutorService icons = Executors.newSingleThreadExecutor();
    @Nullable
    private List<App> all;
    private List<App> shown = Collections.emptyList();
    private String query = "";
    private boolean sisterOnly;

    AppPicker(@NonNull Activity a, @NonNull OnIcon onIcon) {
        this.a = a;
        this.onIcon = onIcon;
        pm = a.getPackageManager();
        panel = new Panel(a, a.getString(R.string.rkd_sh_app_icon_title), R.drawable.rkd_sh_android, RkUi.i(RkUi.C_DLG_ICON));
        panel.fillHeight(); // it does not jump while the list grows shorter
        panel.body.setFocusableInTouchMode(true); // the field is not to open the keyboard by itself

        head = new FilterHead(a, "share_app_picker");
        head.useOwnField(R.string.rkd_sh_app_icon_hint);
        head.setListener(new FilterHead.Listener() {
            @Override
            public void onQuery(@NonNull String text) {
                query = text;
                refresh();
            }

            @Override
            public void onClearAll() {
                sisterOnly = false;
                query = "";
                head.setQueryText("");
                refresh();
            }

            @Override
            public void onSister(boolean on) {
                sisterOnly = on;
                refresh();
            }
        });
        panel.body.addView(head, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));

        grid = new GridLayoutManager(a, 1);
        list = new RecyclerView(a);
        list.setLayoutManager(grid);
        list.setItemAnimator(null);
        list.setAdapter(rows);
        list.setPadding(dp(8), 0, dp(8), 0);
        panel.body.addView(list, new LinearLayout.LayoutParams(Panel.MATCH, 0, 1f));

        TextView cancel = RkViews.text(a, a.getString(R.string.rkd_sh_cancel), 15, RkUi.i(RkUi.C_DLG_BTN_TEXT), false);
        Look.pill(cancel, false, 20, 8);
        cancel.setOnClickListener(v -> panel.dialog.dismiss());
        LinearLayout foot = new LinearLayout(a);
        foot.setGravity(Gravity.END);
        foot.setPadding(dp(20) - panel.frame, dp(8), dp(20) - panel.frame, dp(16) - panel.frame);
        foot.addView(cancel);
        panel.body.addView(foot, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));

        columns(a.getResources().getConfiguration().screenWidthDp);
        panel.onWidth(this::columns);
        panel.dialog.setOnDismissListener(d -> icons.shutdownNow());
    }

    void show() {
        refresh();
        panel.show();
        load();
    }

    private int dp(float v) {
        return Look.dp(a, v);
    }

    // The same threshold as in the share dialog.
    private void columns(int widthDp) {
        grid.setSpanCount(widthDp >= 600 ? 2 : 1);
        panel.setMaxWidth(widthDp >= 600 ? 620 : 420);
    }

    private void load() {
        new Thread(() -> {
            List<App> found = new ArrayList<>();
            try {
                for (ApplicationInfo i : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                    found.add(new App(i, String.valueOf(i.loadLabel(pm))));
                }
            } catch (RuntimeException e) {
                LOG.e(e); // the list is too large for one answer, or an app went away meanwhile
            }
            Collator by = Collator.getInstance();
            Collections.sort(found, (x, y) -> by.compare(x.name, y.name));
            a.runOnUiThread(() -> {
                if (!panel.dialog.isShowing()) return;
                all = found;
                refresh();
            });
        }, "rkd-app-picker").start();
    }

    private void refresh() {
        List<App> next = new ArrayList<>();
        String[] words = TagNames.fold(query).trim().split("[ \u3000]+");
        if (all != null) {
            for (App each : all) {
                boolean fits = !sisterOnly || each.sister;
                for (String w : words) fits = fits && each.words.contains(w);
                if (fits) next.add(each);
            }
        }
        shown = next;
        rows.notifyDataSetChanged();
        list.scrollToPosition(0);
        FilterModel m = new FilterModel();
        m.sisterShown = true;
        m.sisterOn = sisterOnly;
        if (all != null) {
            m.found = next.size();
            m.total = all.size();
        }
        head.setModel(m);
    }

    private void pick(App app) {
        Drawable icon = app.icon != null ? app.icon : app.info.loadIcon(pm);
        panel.dialog.dismiss();
        onIcon.on(icon);
    }

    private static final class Row extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name;
        @Nullable
        volatile App app;

        Row(LinearLayout row, ImageView icon, TextView name) {
            super(row);
            this.icon = icon;
            this.name = name;
        }
    }

    private final class Rows extends RecyclerView.Adapter<Row> {

        @Override
        public int getItemCount() {
            return shown.size();
        }

        @NonNull
        @Override
        public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(dp(12), dp(7), dp(14), dp(7));
            row.setBackground(RkTheme.pill(a, RkUi.i(RkUi.C_SH_FRAME), false));
            ImageView icon = new ImageView(a);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(28), dp(28));
            ip.setMarginEnd(dp(10));
            row.addView(icon, ip);
            TextView name = RkViews.text(a, "", 16, RkUi.i(RkUi.C_SH_NAME), false);
            name.setSingleLine();
            name.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0, Panel.WRAP, 1f));
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(Panel.MATCH, Panel.WRAP);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            row.setLayoutParams(lp);
            return new Row(row, icon, name);
        }

        @Override
        public void onBindViewHolder(@NonNull Row h, int position) {
            App app = shown.get(position);
            h.app = app;
            h.name.setText(app.name);
            h.icon.setImageDrawable(app.icon);
            h.itemView.setOnClickListener(v -> pick(app));
            if (app.icon != null || icons.isShutdown()) return;
            icons.execute(() -> {
                if (h.app != app) return; // scrolled past in the meantime: not worth reading now
                Drawable icon = app.info.loadIcon(pm);
                a.runOnUiThread(() -> {
                    app.icon = icon;
                    if (h.app == app) h.icon.setImageDrawable(icon);
                });
            });
        }
    }
}
