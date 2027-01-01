package shiroikuma.raikidoban.share;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;
import shiroikuma.raikidoban.files.Look;

/**
 * The frame the share dialog, its menus, its editor and the colour picker stand in: as high as their content, clear of the
 * system bars and the keyboard, in the middle of the screen. The window itself fills the screen, so that
 * the panel finds its new place by itself when the phone is folded or turned.
 */
public final class Panel {

    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private final Activity a;
    public final Dialog dialog;
    public final LinearLayout body;
    /** The width of the frame, which the content keeps clear of. */
    public final int frame;
    private final Shell shell;

    public Panel(@NonNull Activity a, @NonNull String title, int icon, int iconColor) {
        this.a = a;
        frame = RkUi.dialogFrame(a);
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClickable(true); // a tap on the ground of the panel is not one beside it
        body.setSoundEffectsEnabled(false);
        body.setPadding(frame, frame, frame, frame);
        body.setBackground(RkViews.panelBackground(a));
        body.setClipToOutline(true);
        // The frame once more over the content, which fades out right at it.
        GradientDrawable over = RkViews.panelBackground(a);
        over.setColor(Color.TRANSPARENT);
        body.setForeground(over);

        TextView head = RkViews.text(a, title, 19, RkViews.ink(), true);
        head.setPadding(dp(20) - frame, dp(16) - frame, dp(20) - frame, dp(8));
        Look.startIcon(head, icon, iconColor, 10);
        body.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));

        shell = new Shell(a, body);
        dialog = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        shell.setOnClickListener(v -> dialog.cancel());
        shell.setSoundEffectsEnabled(false);
        ViewCompat.setOnApplyWindowInsetsListener(shell, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            shell.setPadding(bars.left + dp(16), bars.top + dp(8), bars.right + dp(16), bars.bottom + dp(8));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private int dp(float v) {
        return Look.dp(a, v);
    }

    void setMaxWidth(int widthDp) {
        shell.maxWidth = dp(widthDp);
        shell.requestLayout();
    }

    /** As high as the screen lets it be, whatever is in it. */
    void fillHeight() {
        body.getLayoutParams().height = MATCH;
    }

    /** Told whenever the room for the panel has another width; in dp. */
    void onWidth(@NonNull java.util.function.IntConsumer onWidth) {
        shell.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) shell.post(() -> onWidth.accept(Math.round((r - l) / a.getResources().getDisplayMetrics().density)));
        });
    }

    public void show() {
        dialog.setContentView(shell);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable((RkViews.ground() & 0x00FFFFFF) | 0x99000000));
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams p = w.getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(p);
        }
        WindowCompat.setDecorFitsSystemWindows(w, false);
        dialog.show();
        w.setLayout(MATCH, MATCH);
    }

    /** Holds the panel in the middle, no wider than it is to be. */
    private static final class Shell extends FrameLayout {
        private final View panel;
        private int maxWidth;

        Shell(@NonNull Context c, @NonNull View panel) {
            super(c);
            this.panel = panel;
            maxWidth = Look.dp(c, 420);
            addView(panel, new LayoutParams(MATCH, WRAP, Gravity.CENTER));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int room = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            panel.getLayoutParams().width = Math.max(1, Math.min(room, maxWidth));
            super.onMeasure(widthSpec, heightSpec);
        }
    }
}
