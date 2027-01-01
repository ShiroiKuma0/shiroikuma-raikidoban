package shiroikuma.raikidoban;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.pierrox.lightning_launcher_extreme.R;

import java.util.LinkedHashSet;
import java.util.Locale;

import shiroikuma.raikidoban.files.Look;
import shiroikuma.raikidoban.share.Panel;

import static shiroikuma.raikidoban.RkViews.dp;

/**
 * The house colour picker. At the top, always in sight, what is being coloured as it will look — the
 * colour itself with its code, or the thing the caller draws; under it, scrolling when there is no room,
 * a row of one-click swatches (the colours chosen before, newest first, topped up with the house
 * colours), a slider for each of red, green and blue with its value, and the code to type. Swatches,
 * sliders and code follow each other.
 *
 * <p>{@link #show} has a slider for the opacity too and applies every move live, so that the page behind
 * shows the colour at once; whoever asked puts the old colour back when it was cancelled. {@link #choose} changes nothing before OK.
 */
public final class RkColorPicker {

    public interface OnColor {
        void onColor(int color);
    }

    /** The picker is gone; {@code kept} is false after Cancel. */
    public interface OnClosed {
        void onClosed(boolean kept);
    }

    /** What is coloured, drawn in a colour. */
    public interface Preview {
        View of(int color);
    }

    private static final int[] SHIFT = {24, 16, 8, 0};
    private static final String[] LABEL = {"A", "R", "G", "B"};
    private static final int[] SAID = {R.string.rkd_cp_opacity, R.string.rkd_cp_red, R.string.rkd_cp_green, R.string.rkd_cp_blue};

    private final Activity a;
    private final boolean opacity;
    private OnColor live;
    private final SeekBar[] bars = new SeekBar[4];
    private final TextView[] values = new TextView[4];
    private final EditText code;
    private final FrameLayout sample;
    private final Preview preview;
    private int color;
    /** While one control is being followed, the others do not answer. */
    private boolean following;

    public static void show(@NonNull Activity a, @NonNull String title, int initial, @NonNull OnColor onColor, @NonNull OnClosed onClosed) {
        new RkColorPicker(a, title, initial, null, onColor, onClosed);
    }

    /** One of the colours without opacity, shown on the thing itself. */
    public static void choose(@NonNull Activity a, @NonNull String title, int initial, @NonNull Preview preview, @NonNull OnColor onColor) {
        new RkColorPicker(a, title, initial | 0xFF000000, preview, onColor, null);
    }

    private RkColorPicker(Activity a, String title, int initial, @Nullable Preview preview, OnColor onColor, @Nullable OnClosed onClosed) {
        this.a = a;
        opacity = preview == null;
        this.preview = preview != null ? preview : this::plate;
        final int ink = RkViews.ink();

        Panel panel = new Panel(a, title, R.drawable.rkd_ic_palette, RkUi.i(RkUi.C_DLG_ICON));
        int side = dp(a, 20) - panel.frame;
        sample = new FrameLayout(a);
        sample.setPadding(side, dp(a, 8), side, dp(a, 14));
        panel.body.addView(sample, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));

        LinearLayout controls = new LinearLayout(a);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(side, 0, side, 0);
        controls.setFocusableInTouchMode(true); // the code is not to open the keyboard by itself
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP);
        sp.bottomMargin = dp(a, 14);
        controls.addView(swatches(), sp);
        for (int i = opacity ? 0 : 1; i < 4; i++) {
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP);
            rp.bottomMargin = dp(a, 6);
            controls.addView(slider(i, ink), rp);
        }
        code = new EditText(a);
        codeField();
        controls.addView(code, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(controls);
        panel.body.addView(scroll, new LinearLayout.LayoutParams(Panel.MATCH, 0, 1f));

        final boolean[] kept = {false};
        LinearLayout buttons = RkViews.buttonRow(a);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        buttons.setPadding(side, dp(a, 16), side, dp(a, 16) - panel.frame);
        buttons.addView(RkViews.pill(a, a.getString(R.string.rkd_eim_cancel), v -> panel.dialog.dismiss()));
        buttons.addView(new View(a), new LinearLayout.LayoutParams(0, 0, 1f));
        buttons.addView(RkViews.mainPill(a, a.getString(R.string.rkd_eim_ok), false, v -> {
            kept[0] = true;
            RkUi.rememberColor(color);
            onColor.onColor(color);
            panel.dialog.dismiss();
        }));
        panel.body.addView(buttons, new LinearLayout.LayoutParams(Panel.MATCH, Panel.WRAP));
        panel.dialog.setOnDismissListener(d -> {
            if (onClosed != null) onClosed.onClosed(kept[0]);
        });
        follow(initial, false);
        live = opacity ? onColor : null;
        panel.show();
    }

    private void follow(int next, boolean typed) {
        color = next;
        following = true;
        if (!typed) { // not under the hand that is typing
            code.setText(code(next));
            code.setSelection(code.length());
        }
        for (int i = opacity ? 0 : 1; i < 4; i++) {
            int part = next >>> SHIFT[i] & 0xFF;
            bars[i].setProgress(part);
            values[i].setText(String.valueOf(part));
        }
        following = false;
        sample.removeAllViews();
        sample.addView(preview.of(next), new FrameLayout.LayoutParams(opacity ? Panel.MATCH : Panel.WRAP, Panel.WRAP));
        if (live != null) live.onColor(next);
    }

    private String code(int c) {
        return opacity ? String.format(Locale.ROOT, "#%08X", c) : String.format(Locale.ROOT, "#%06X", c & 0xFFFFFF);
    }

    /** Null while the code is not whole. Six digits are a colour that is not see-through. */
    @Nullable
    static Integer parse(@NonNull String text, boolean opacity) {
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() != 6 && !(opacity && t.length() == 8)) return null;
        for (int i = 0; i < t.length(); i++) if (Character.digit(t.charAt(i), 16) < 0) return null;
        int c = (int) Long.parseLong(t, 16);
        return t.length() == 6 ? c | 0xFF000000 : c;
    }

    // ---- parts -----------------------------------------------------------------------------------

    private View plate(int c) {
        TextView t = RkViews.text(a, code(c), 16, readableOn(c), false);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(a, 52));
        t.setBackground(box(c, 6));
        return t;
    }

    private GradientDrawable box(int fill, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(Math.max(1, dp(a, 1.5f)), RkViews.ink());
        d.setCornerRadius(dp(a, radius));
        return d;
    }

    private View swatches() {
        LinearLayout row = new LinearLayout(a);
        LinkedHashSet<Integer> offered = new LinkedHashSet<>();
        for (int c : RkUi.recentColors()) offered.add(opacity ? c : c | 0xFF000000);
        int n = 0;
        for (final int c : offered) {
            View v = new View(a);
            v.setBackground(box(c, 4));
            v.setContentDescription(a.getString(R.string.rkd_colour_n, ++n));
            v.setOnClickListener(x -> follow(c, false));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(a, 32), dp(a, 32));
            lp.setMarginEnd(dp(a, 6));
            row.addView(v, lp);
        }
        HorizontalScrollView scroll = new SideScroll(a);
        scroll.addView(row);
        return scroll;
    }

    private View slider(final int i, int ink) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(RkViews.text(a, LABEL[i], 15, ink, true), new LinearLayout.LayoutParams(dp(a, 22), Panel.WRAP));
        SeekBar bar = new SeekBar(a);
        bar.setMax(255);
        bar.setContentDescription(a.getString(SAID[i]));
        tint(bar, ink);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                if (!following) follow(color & ~(0xFF << SHIFT[i]) | progress << SHIFT[i], false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar b) {
            }
        });
        bars[i] = bar;
        row.addView(bar, new LinearLayout.LayoutParams(0, Panel.WRAP, 1f));
        TextView value = RkViews.text(a, "", 15, ink, false);
        value.setGravity(Gravity.END);
        values[i] = value;
        row.addView(value, new LinearLayout.LayoutParams(dp(a, 40), Panel.WRAP));
        return row;
    }

    private void codeField() {
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(opacity ? 9 : 7)});
        code.setSingleLine();
        code.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        code.setTextColor(RkUi.i(RkUi.C_DLG_TEXT));
        code.setHintTextColor(RkUi.i(RkUi.C_DLG_TEXT2));
        code.setHint(opacity ? "#AARRGGBB" : "#RRGGBB");
        code.setContentDescription(a.getString(R.string.rkd_cp_code));
        code.setPadding(dp(a, 12), dp(a, 9), dp(a, 12), dp(a, 9));
        Look.weight(code, false);
        Look.cursor(code);
        code.setBackground(Look.box(a, Color.TRANSPARENT, RkUi.i(RkUi.C_DLG_BORDER), 1.25f, 14));
        code.setOnFocusChangeListener((v, on) ->
                code.setBackground(Look.box(a, Color.TRANSPARENT, RkUi.i(RkUi.C_DLG_BORDER), on ? 2 : 1.25f, 14)));
        code.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (following) return;
                Integer c = parse(s.toString(), opacity); // half a code is no colour yet: the last whole one stays
                if (c != null) follow(c, true);
            }
        });
    }

    static void tint(@NonNull SeekBar bar, int color) {
        ColorStateList c = ColorStateList.valueOf(color);
        bar.setThumbTintList(c);
        bar.setProgressTintList(c);
        bar.setProgressBackgroundTintList(c);
    }

    /** Black or white, whichever reads on {@code c} (the see-through case reads as the dark ground). */
    static int readableOn(int c) {
        if (Color.alpha(c) < 128) return Color.WHITE;
        double lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c);
        return lum < 128 ? Color.WHITE : Color.BLACK;
    }
}
