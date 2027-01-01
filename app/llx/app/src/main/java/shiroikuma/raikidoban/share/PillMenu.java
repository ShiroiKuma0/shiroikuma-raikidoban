package shiroikuma.raikidoban.share;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import net.pierrox.lightning_launcher_extreme.R;

import shiroikuma.raikidoban.RkTheme;
import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;
import shiroikuma.raikidoban.files.Look;

/** A menu of the share dialog: a title and a pill for each action, its icon in the colour of what it does. */
final class PillMenu {

    private final Activity a;
    private final Panel panel;
    private final LinearLayout rows;

    PillMenu(@NonNull Activity a, @NonNull String title) {
        this.a = a;
        panel = new Panel(a, title, R.drawable.rkd_share_sign, RkUi.i(RkUi.C_DLG_ICON));
        panel.setMaxWidth(380);
        rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(Look.dp(a, 8), 0, Look.dp(a, 8), Look.dp(a, 10));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(rows);
        panel.body.addView(scroll, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));
    }

    /** @param opens leads to something further: a › at the right */
    void row(int icon, @NonNull RkTheme.Role role, @NonNull String label, boolean opens, @NonNull Runnable run) {
        int ink = role == RkTheme.Role.DELETE ? role.color() : RkUi.i(RkUi.C_MENU_TEXT);
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Look.dp(a, 42));
        row.setPadding(Look.dp(a, 14), Look.dp(a, 6), Look.dp(a, 12), Look.dp(a, 6));
        row.setBackground(RkTheme.pill(a, role == RkTheme.Role.DELETE ? ink : RkUi.i(RkUi.C_MENU_FRAME), false));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Look.dp(a, 22), Look.dp(a, 22));
        ip.setMarginEnd(Look.dp(a, 12));
        row.addView(Look.icon(a, icon, role.color()), ip);
        row.addView(RkViews.text(a, label, 18, ink, false), new LinearLayout.LayoutParams(0, Panel.WRAP, 1f));
        if (opens) row.addView(chevron(a, ink));
        row.setOnClickListener(v -> {
            panel.dialog.dismiss();
            run.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP);
        lp.setMargins(0, Look.dp(a, 3), 0, Look.dp(a, 3));
        rows.addView(row, lp);
    }

    static View chevron(@NonNull Activity a, int color) {
        TextView t = RkViews.text(a, "›", 22, color, false);
        t.setIncludeFontPadding(false);
        t.setPadding(Look.dp(a, 10), 0, 0, 0);
        return t;
    }

    void show() {
        panel.show();
    }
}
