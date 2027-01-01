package shiroikuma.raikidoban.share;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import shiroikuma.raikidoban.LOG;
import net.pierrox.lightning_launcher_extreme.R;

import java.io.File;
import java.io.IOException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import shiroikuma.raikidoban.RkTheme;
import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;
import shiroikuma.raikidoban.files.Look;

/**
 * The share dialog in place of the system's sheet: the form of the black-yellow-theme skill, “Share
 * dialog”, after 白い熊 記事 ({@code sk/SkShare.java}). Every app that takes what is shared is a pill with
 * its own icon, in two columns where there is room. A pill is held and moved to its place, and the order
 * is kept; held and let go, it shows its menu, with the editor of its name, icon and colours
 * ({@link ShareEditor}). A destination inside another app can be a pill of its own.
 */
public final class SharePanel {

    private static final int ROW_GAP = 3; // dp, around a pill

    private static final class Target {
        @Nullable
        final ComponentName component; // null for a direct target
        final SharePill pill;

        Target(@Nullable ComponentName component, SharePill pill) {
            this.component = component;
            this.pill = pill;
        }
    }

    private static boolean opening;

    private final Activity a;
    private final Intent send;
    private final List<Target> targets = new ArrayList<>();
    private Map<String, ShareStore.Edit> edits;
    private final Adapter adapter = new Adapter();
    private final Panel panel;
    private final RecyclerView list;
    private final GridLayoutManager grid;

    /** @param send an ACTION_SEND or ACTION_SEND_MULTIPLE, not wrapped into a chooser */
    public static void show(@NonNull Activity a, @NonNull Intent send) {
        if (opening) return; // a second tap while the apps are read
        opening = true;
        load(a, send, found -> {
            opening = false;
            if (!a.isFinishing() && !a.isDestroyed()) new SharePanel(a, send, found).panel.show();
        });
    }

    private interface Loaded {
        void on(List<Target> targets);
    }

    // Names and icons of some thirty apps are read from their packages: not on the main thread.
    private static void load(Activity a, Intent send, Loaded then) {
        new Thread(() -> {
            List<Target> found = new ArrayList<>();
            try {
                found = find(a, send);
            } catch (RuntimeException e) {
                LOG.e(e); // the package manager gave up; “Add…” and Cancel are there still
            }
            final List<Target> all = found;
            a.runOnUiThread(() -> then.on(all));
        }, "rkd-share").start();
    }

    private static List<Target> find(Context c, Intent send) {
        PackageManager pm = c.getPackageManager();
        List<String> hidden = ShareStore.hidden(c);
        List<Target> apps = new ArrayList<>();
        for (ResolveInfo i : pm.queryIntentActivities(send, PackageManager.MATCH_DEFAULT_ONLY)) {
            if (!i.activityInfo.exported || i.activityInfo.packageName.equals(c.getPackageName())) continue;
            ComponentName at = new ComponentName(i.activityInfo.packageName, i.activityInfo.name);
            String key = at.flattenToString();
            if (!hidden.contains(key)) {
                apps.add(new Target(at, new SharePill(key, i.loadLabel(pm).toString(), i.loadIcon(pm), null)));
            }
        }
        // by the original names: a new name moves nothing
        Collator collator = Collator.getInstance();
        Collections.sort(apps, (x, y) -> collator.compare(x.pill.name, y.pill.name));
        List<Target> all = new ArrayList<>();
        if (ShareTargets.hasContent(send)) {
            for (ShareStore.Link l : ShareStore.links(c)) all.add(new Target(null, new SharePill(l.key(), l.name, iconOf(pm, l.app), l)));
        }
        all.addAll(apps);
        // An app without a place, a new one, keeps to the alphabet behind those that have one.
        Map<String, Integer> places = new HashMap<>();
        for (String key : ShareStore.order(c)) places.put(key, places.size());
        Collections.sort(all, (x, y) -> Integer.compare(place(places, x), place(places, y)));
        return all;
    }

    private static int place(Map<String, Integer> places, Target t) {
        Integer at = places.get(t.pill.key);
        return at == null ? Integer.MAX_VALUE : at;
    }

    /** Null when the app is gone; its pill stays, so that it can be removed. */
    @Nullable
    private static Drawable iconOf(PackageManager pm, String app) {
        try {
            return pm.getApplicationIcon(app);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    // ---- the dialog ------------------------------------------------------------------------------

    private SharePanel(Activity a, Intent send, List<Target> found) {
        this.a = a;
        this.send = send;
        targets.addAll(found);
        edits = ShareStore.edits(a);
        panel = new Panel(a, a.getString(R.string.rkd_sh_title), R.drawable.rkd_share_sign, RkUi.i(RkUi.C_DLG_ICON));
        list = new RecyclerView(a);
        grid = new GridLayoutManager(a, 1);
        columns(a.getResources().getConfiguration().screenWidthDp);
        panel.onWidth(this::columns);
        list.setLayoutManager(grid);
        list.setAdapter(adapter);
        list.setClipToPadding(false);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        new ItemTouchHelper(new Drag()).attachToRecyclerView(list);

        Button cancel = RkViews.pill(a, a.getString(R.string.rkd_sh_cancel), v -> panel.dialog.dismiss());
        GradientDrawable ground = new GradientDrawable();
        ground.setColor(RkViews.ground());
        ground.setCornerRadius(dp(100));
        cancel.setBackground(new LayerDrawable(new Drawable[]{ground, cancel.getBackground()}));
        cancel.setMinHeight(dp(36));
        cancel.setPadding(dp(20), dp(6), dp(20), dp(6));
        cancel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        // Below the last row there is room for the button that floats over the list.
        int side = Math.max(0, dp(13) - panel.frame);
        list.setPadding(side, dp(4), side, cancel.getMeasuredHeight() + dp(10));

        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(Panel.WRAP, Panel.WRAP, Gravity.BOTTOM | Gravity.RIGHT);
        at.rightMargin = Math.max(0, dp(16) - panel.frame);
        at.bottomMargin = Math.max(0, dp(8) - panel.frame);
        Pane pane = new Pane(a);
        pane.addView(list, new FrameLayout.LayoutParams(Panel.MATCH, Panel.WRAP));
        pane.addView(new ScrollMarks(a, list, cancel, dp(ROW_GAP)), new FrameLayout.LayoutParams(Panel.MATCH, Panel.MATCH));
        pane.addView(cancel, at);
        panel.body.addView(pane, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));
    }

    /** As tall as the list; what lies over it takes its size from it. */
    private final class Pane extends FrameLayout {
        Pane(@NonNull Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int height = MeasureSpec.getSize(heightSpec);
            if (MeasureSpec.getMode(heightSpec) != MeasureSpec.EXACTLY) {
                measureChildWithMargins(list, widthSpec, 0, heightSpec, 0);
                height = list.getMeasuredHeight();
            }
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
    }

    private int dp(float v) {
        return Look.dp(a, v);
    }

    private void columns(int widthDp) {
        grid.setSpanCount(widthDp >= 600 ? 2 : 1);
        panel.setMaxWidth(widthDp >= 600 ? 620 : 420);
    }

    /** The pills once more, after something was changed that is kept. */
    @SuppressLint("NotifyDataSetChanged")
    private void reload(boolean toTop) {
        load(a, send, found -> {
            if (!panel.dialog.isShowing()) return;
            targets.clear();
            targets.addAll(found);
            edits = ShareStore.edits(a);
            adapter.notifyDataSetChanged();
            if (toTop) list.scrollToPosition(0);
        });
    }

    private void move(int from, int to) {
        targets.add(to, targets.remove(from));
        adapter.notifyItemMoved(from, to);
    }

    private void keepOrder() {
        List<String> shown = new ArrayList<>();
        for (Target t : targets) shown.add(t.pill.key);
        ShareStore.saveOrder(a, shown);
    }

    // ---- sending ---------------------------------------------------------------------------------

    private void send(Target t) {
        panel.dialog.dismiss();
        if (t.pill.link != null) {
            sendTo(t.pill.link);
            return;
        }
        // a task of its own for the other app, as the system's sheet gives it
        Intent intent = new Intent(send).setComponent(t.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        if (intent.hasExtra(Intent.EXTRA_STREAM)) intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        start(intent);
    }

    private void start(Intent intent) {
        try {
            a.startActivity(intent);
        } catch (RuntimeException e) { // no longer there, not allowed, or too long a text
            LOG.e(e);
            RkViews.toast(a, a.getString(R.string.rkd_sh_cannot_open));
        }
    }

    private void sendTo(ShareStore.Link link) {
        ArrayList<Uri> files = ShareTargets.files(send);
        if (!files.isEmpty()) {
            deliver(link, files, ShareTargets.typeOf(a, send, files));
            return;
        }
        CharSequence said = send.getCharSequenceExtra(Intent.EXTRA_TEXT);
        String text = said == null ? "" : said.toString();
        String subject = send.getStringExtra(Intent.EXTRA_SUBJECT);
        // as it is, where the app says that it takes text; else as a file
        Intent plain = ShareTargets.sendingText(a, link, subject, text);
        if (plain != null) {
            start(plain);
            return;
        }
        try {
            File out = ShareTargets.textFile(a, subject, text);
            deliver(link, ShareTargets.uri(a, out), out.getName().endsWith(".html") ? "text/html" : "text/plain");
        } catch (IOException e) {
            LOG.e(e);
            RkViews.toast(a, a.getString(R.string.rkd_sh_file_failed));
        }
    }

    private void deliver(ShareStore.Link link, ArrayList<Uri> files, @Nullable String type) {
        Intent intent = ShareTargets.sending(a, link, files, TextUtils.isEmpty(type) ? "*/*" : type);
        if (intent == null) {
            RkViews.toast(a, a.getString(R.string.rkd_sh_app_gone));
            return;
        }
        // The transfer may outlive the window it began in, and with it the right to read.
        for (Uri file : files) {
            try {
                a.grantUriPermission(link.app, file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (RuntimeException e) {
                LOG.e(e); // not ours to give; the intent's own grant stands
            }
        }
        start(intent);
    }

    // ---- the menus -------------------------------------------------------------------------------

    /** The menu of “Add…”: the apps that offer destinations of their own, and the hidden apps. */
    private void add() {
        PillMenu m = new PillMenu(a, a.getString(R.string.rkd_sh_add_title));
        Map<String, String> offering = ShareTargets.offering(a);
        for (Map.Entry<String, String> app : offering.entrySet()) {
            m.row(R.drawable.rkd_sh_add, RkTheme.Role.SHARE, a.getString(R.string.rkd_sh_target_in, app.getValue()), true,
                    () -> pick(app.getKey()));
        }
        int hidden = ShareStore.hidden(a).size();
        if (hidden > 0) {
            m.row(R.drawable.rkd_fd_eye, RkTheme.Role.VIEW, a.getString(R.string.rkd_sh_hidden, hidden), true, this::showHidden);
        }
        if (offering.isEmpty() && hidden == 0) RkViews.toast(a, a.getString(R.string.rkd_sh_nothing_to_add));
        else m.show();
    }

    private void pick(String app) {
        PickDestination.from(a, app, null, (link, isProtected) -> {
            if (ShareStore.has(a, link.key())) {
                RkViews.toast(a, a.getString(R.string.rkd_sh_link_exists));
            } else if (!isProtected) {
                if (ShareStore.saveLink(a, null, link, null)) reload(true);
            } else if (!a.isFinishing() && !a.isDestroyed()) {
                // nothing of it is kept before “Add” is tapped
                edit(new SharePill(link.key(), link.name, iconOf(a.getPackageManager(), app), link), true);
            }
        });
    }

    private void edit(SharePill pill, boolean isNew) {
        new ShareEditor(a, pill, isNew, () -> reload(isNew)).show();
    }

    private void showHidden() {
        PackageManager pm = a.getPackageManager();
        PillMenu m = new PillMenu(a, a.getString(R.string.rkd_sh_hidden_title));
        for (String key : ShareStore.hidden(a)) {
            String label = key;
            ComponentName at = ComponentName.unflattenFromString(key);
            try {
                if (at != null) label = pm.getActivityInfo(at, 0).loadLabel(pm).toString();
            } catch (PackageManager.NameNotFoundException e) {
                // its address stands for the name
            }
            ShareStore.Edit edit = edits.get(key);
            m.row(R.drawable.rkd_fd_eye, RkTheme.Role.VIEW, edit == null || edit.name == null ? label : edit.name, false, () -> {
                ShareStore.setHidden(a, key, false);
                reload(false);
            });
        }
        m.show();
    }

    private void menu(Target t) {
        int at = targets.indexOf(t);
        int end = targets.size() - 1;
        PillMenu m = new PillMenu(a, t.pill.shownName(edits.get(t.pill.key)));
        m.row(R.drawable.rkd_fd_edit, RkTheme.Role.VIEW, a.getString(R.string.rkd_sh_edit), true, () -> edit(t.pill, false));
        if (at > 0) m.row(R.drawable.rkd_sh_arrow_up, RkTheme.Role.VIEW, a.getString(R.string.rkd_sh_to_top), false, () -> moveTo(at, 0));
        if (at < end) m.row(R.drawable.rkd_sh_arrow_down, RkTheme.Role.VIEW, a.getString(R.string.rkd_sh_to_bottom), false, () -> moveTo(at, end));
        if (!ShareStore.order(a).isEmpty()) {
            m.row(R.drawable.rkd_sh_reorder, RkTheme.Role.CONNECT, a.getString(R.string.rkd_sh_reset_order), false, () -> {
                ShareStore.clearOrder(a);
                reload(false);
            });
        }
        if (t.pill.link != null) {
            m.row(R.drawable.rkd_bin, RkTheme.Role.DELETE, a.getString(R.string.rkd_sh_remove), false, () -> {
                ShareStore.removeLink(a, t.pill.key);
                reload(false);
            });
        } else {
            m.row(R.drawable.rkd_fd_eye_off, RkTheme.Role.BLOCK, a.getString(R.string.rkd_sh_hide), false, () -> {
                ShareStore.setHidden(a, t.pill.key, true);
                reload(false);
            });
        }
        m.show();
    }

    private void moveTo(int from, int to) {
        move(from, to);
        list.scrollToPosition(to);
        keepOrder();
    }

    // ---- the pills -------------------------------------------------------------------------------

    /** The held one is thick, and has the ground behind it as it goes over the others. */
    private void dress(View row, @Nullable Target t, boolean held) {
        Drawable pill = RkTheme.pill(a, t == null ? RkUi.i(RkUi.C_SH_FRAME) : t.pill.frameColor(edits.get(t.pill.key)), held);
        if (held) {
            GradientDrawable ground = new GradientDrawable();
            ground.setColor(RkViews.ground());
            ground.setCornerRadius(dp(100));
            pill = new LayerDrawable(new Drawable[]{ground, pill});
        }
        row.setBackground(pill);
        row.setPadding(dp(12), dp(7), dp(14), dp(7));
    }

    private static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label;

        Holder(View row, ImageView icon, TextView label) {
            super(row);
            this.icon = icon;
            this.label = label;
        }
    }

    private final class Adapter extends RecyclerView.Adapter<Holder> {
        private static final int APP = 0;
        private static final int ADD = 1;

        @Override
        public int getItemCount() {
            return targets.size() + 1; // the last one is “Add…”
        }

        @Override
        public int getItemViewType(int position) {
            return position < targets.size() ? APP : ADD;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(Panel.MATCH, Panel.WRAP);
            lp.setMargins(dp(ROW_GAP), dp(ROW_GAP), dp(ROW_GAP), dp(ROW_GAP));
            row.setLayoutParams(lp);
            ImageView icon = new ImageView(a);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(28), dp(28));
            ip.setMarginEnd(dp(10));
            row.addView(icon, ip);
            TextView label = RkViews.text(a, "", 16, RkUi.i(RkUi.C_SH_NAME), false);
            label.setSingleLine();
            label.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(label, new LinearLayout.LayoutParams(0, Panel.WRAP, 1f));
            if (type == ADD) {
                dress(row, null, false);
                icon.setImageResource(R.drawable.rkd_sh_add);
                Look.tint(icon, RkUi.i(RkUi.C_SH_ADD));
                label.setText(R.string.rkd_sh_add);
                row.addView(PillMenu.chevron(a, RkUi.i(RkUi.C_SH_NAME)));
                row.setOnClickListener(v -> add());
            }
            return new Holder(row, icon, label);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            if (position >= targets.size()) return;
            Target t = targets.get(position);
            ShareStore.Edit edit = edits.get(t.pill.key);
            h.icon.setImageDrawable(t.pill.icon(a, edit));
            h.label.setText(t.pill.shownName(edit));
            h.label.setTextColor(t.pill.textColor(edit));
            dress(h.itemView, t, false);
            h.itemView.setOnClickListener(v -> send(t));
        }
    }

    private final class Drag extends ItemTouchHelper.Callback {
        private boolean moved;
        @Nullable
        private Target held;

        @Override
        public int getMovementFlags(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder h) {
            if (h.getItemViewType() == Adapter.ADD) return 0;
            return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN
                    | (grid.getSpanCount() > 1 ? ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT : 0), 0);
        }

        @Override
        public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder h, @NonNull RecyclerView.ViewHolder over) {
            int from = h.getAdapterPosition();
            int to = over.getAdapterPosition();
            if (from < 0 || to < 0 || to >= targets.size()) return false;
            move(from, to);
            moved = true;
            return true;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder h, int direction) {
        }

        @Override
        public void onSelectedChanged(@Nullable RecyclerView.ViewHolder h, int state) {
            super.onSelectedChanged(h, state);
            if (state != ItemTouchHelper.ACTION_STATE_DRAG || h == null) return;
            int at = h.getAdapterPosition();
            if (at < 0 || at >= targets.size()) return;
            moved = false;
            held = targets.get(at);
            dress(h.itemView, held, true);
        }

        @Override
        public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder h) {
            super.clearView(rv, h);
            Target was = held;
            held = null;
            if (was == null) return;
            dress(h.itemView, was, false);
            if (!panel.dialog.isShowing() || !targets.contains(was)) return;
            if (moved) keepOrder();
            else menu(was);
        }
    }
}
