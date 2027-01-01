package shiroikuma.raikidoban;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher.util.Flash;

/** The parts the file dialog and the share dialog are put together from, in the roles of the UI page. */
public final class RkViews {

    private RkViews() {
    }

    public static int dp(@NonNull Context context, float v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }

    public static int ink() {
        return RkUi.i(RkUi.C_DLG_TEXT);
    }

    public static int ground() {
        return RkUi.i(RkUi.C_DLG_BG);
    }

    public static int border() {
        return RkUi.i(RkUi.C_DLG_BORDER);
    }

    /** The dialog panel: dialog ground, dialog border at its width and roundness. */
    @NonNull
    public static GradientDrawable panelBackground(@NonNull Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ground());
        int w = RkUi.dialogFrame(context);
        if (w > 0) bg.setStroke(w, border());
        bg.setCornerRadius(RkUi.dp(context, UiTheme.cornerRadiusDp(UiSlot.DIALOG_BORDER)));
        return bg;
    }

    @NonNull
    public static TextView text(@NonNull Context context, @Nullable CharSequence s, int sizeSp, int color, boolean bold) {
        TextView tv = new TextView(context);
        tv.setText(s);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTypeface(RkFonts.dialog(bold));
        return tv;
    }

    /** A regular pill: outlined, never filled, 1.25 dp, normal weight. */
    @NonNull
    public static Button pill(@NonNull Context context, @NonNull String label, @Nullable View.OnClickListener onClick) {
        return pill(context, label, false, false, onClick);
    }

    /** The main pill of its block: 3 dp and bold; {@code deletes} lends the delete red to frame and label. */
    @NonNull
    public static Button mainPill(@NonNull Context context, @NonNull String label, boolean deletes,
                                  @Nullable View.OnClickListener onClick) {
        return pill(context, label, true, deletes, onClick);
    }

    private static Button pill(Context context, String label, boolean main, boolean deletes,
                               @Nullable View.OnClickListener onClick) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        int frame = RkUi.i(deletes ? RkUi.C_WARN : main ? RkUi.C_DLG_BTN_MAIN : RkUi.C_DLG_BTN_FRAME);
        b.setTextColor(deletes ? frame : RkUi.i(RkUi.C_DLG_BTN_TEXT));
        b.setTypeface(RkFonts.dialog(main));
        b.setBackground(RkTheme.pill(context, frame, main));
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(context, 20), dp(context, 8), dp(context, 20), dp(context, 8));
        b.setOnClickListener(onClick);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    /** A title + body inside the bordered panel; the caller appends its button row. */
    @NonNull
    public static LinearLayout infoBox(@NonNull Context context, @NonNull String title, @NonNull CharSequence body) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(context, 22), dp(context, 20), dp(context, 22), dp(context, 16));
        box.setBackground(panelBackground(context));
        box.addView(text(context, title, 19, ink(), true));
        TextView bodyView = text(context, body, 14, ink(), false);
        bodyView.setPadding(0, dp(context, 10), 0, 0);
        box.addView(bodyView);
        return box;
    }

    /** A dialog whose only surface is {@code content} — the window itself is transparent. */
    @NonNull
    public static AlertDialog boxDialog(@NonNull Activity activity, @NonNull View content, boolean cancelable) {
        ScrollView scroll = new ScrollView(activity);
        int m = dp(activity, 10);
        scroll.setPadding(m, m, m, m);
        scroll.setClipToPadding(false);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(scroll).create();
        dialog.setCancelable(cancelable);
        dialog.setCanceledOnTouchOutside(cancelable);
        return dialog;
    }

    public static void transparentWindow(@NonNull AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window != null) window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    @NonNull
    public static LinearLayout buttonRow(@NonNull Context context) {
        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        buttons.setPadding(0, dp(context, 16), 0, 0);
        return buttons;
    }

    public static void toast(@NonNull Context context, @NonNull CharSequence msg) {
        Flash.show(context, msg);
    }
}
