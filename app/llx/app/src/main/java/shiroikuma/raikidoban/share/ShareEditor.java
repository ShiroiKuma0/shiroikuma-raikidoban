package shiroikuma.raikidoban.share;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import net.pierrox.lightning_launcher_extreme.R;

import java.util.Objects;

import shiroikuma.raikidoban.RkColorPicker;
import shiroikuma.raikidoban.RkFileDialog;
import shiroikuma.raikidoban.RkTheme;
import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;
import shiroikuma.raikidoban.files.Look;

/**
 * The editor of a pill of the share dialog, “Edit…” in the menu of a long press: the form of the
 * black-yellow-theme skill, “The editor of a share pill”, after 白い熊 書類管理 ({@code SkShareEditor.kt}).
 *
 * <p>It opens by itself, on a direct target that is not kept yet, when the app that was asked for a
 * destination says that it is a protected one: Cancel then keeps nothing of it. Nothing is written before
 * Save. Reset puts the form back to how the pill is by itself.
 */
final class ShareEditor {

    private static final int ICON_TILE = 44;
    private static final int SWATCH = 34;

    private final Activity a;
    private final Panel panel;
    private SharePill pill;
    /** A direct target that is not in the dialog yet. */
    private final boolean isNew;
    private final Runnable onSaved;
    private final String oldKey;
    @Nullable
    private String icon;
    @Nullable
    private Integer color;
    /** In the place of {@link #icon}: the icon of an app, or a picture. */
    @Nullable
    private String picture;
    private boolean appIcon;

    private final TextView note;
    private final FrameLayout preview;
    private final FrameLayout sendTo;
    private final EditText name;
    private final Look.Flow icons;
    private final Look.Flow otherIcons;
    private final LinearLayout colors;
    private final Switch frameSwitch;
    private final Switch textSwitch;
    private final View frameRow;
    private final View textRow;
    private final TextView reset;

    ShareEditor(@NonNull Activity a, @NonNull SharePill pill, boolean isNew, @NonNull Runnable onSaved) {
        this.a = a;
        this.pill = pill;
        this.isNew = isNew;
        this.onSaved = onSaved;
        oldKey = pill.key;
        ShareStore.Edit edit = isNew ? null : ShareStore.edits(a).get(pill.key);
        icon = edit == null ? null : edit.icon;
        color = edit == null ? null : edit.color;
        picture = edit == null ? null : edit.picture;
        appIcon = edit != null && edit.appIcon;

        panel = new Panel(a, word(R.string.rkd_sh_editor_title), R.drawable.rkd_fd_edit, RkUi.i(RkUi.C_DLG_ICON));
        panel.setMaxWidth(560);

        note = RkViews.text(a, word(R.string.rkd_sh_protected), 14, RkUi.i(RkUi.C_SH_CAUTION), false);
        note.setPadding(dp(12), dp(8), dp(12), dp(8));
        note.setBackground(Look.box(a, Color.TRANSPARENT, RkUi.i(RkUi.C_SH_CAUTION), 1.25f, 14));
        note.setCompoundDrawablesRelative(RkTheme.firstLine(RkTheme.tinted(a, R.drawable.rkd_sh_lock,
                RkUi.i(RkUi.C_SH_CAUTION), RkTheme.labelIconSize(note)), note), null, null, null);
        note.setCompoundDrawablePadding(dp(8));
        note.setVisibility(isNew ? View.VISIBLE : View.GONE);

        name = new EditText(a);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setSingleLine();
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTextColor(RkUi.i(RkUi.C_DLG_TEXT));
        name.setHintTextColor(RkUi.i(RkUi.C_DLG_TEXT2));
        name.setPadding(dp(12), dp(9), dp(12), dp(9));
        Look.weight(name, false);
        Look.cursor(name);
        nameFrame(false);
        name.setOnFocusChangeListener((v, focused) -> nameFrame(focused));
        name.setText(pill.shownName(edit));

        preview = new FrameLayout(a);
        sendTo = new FrameLayout(a);
        icons = new Look.Flow(a, dp(6));
        otherIcons = new Look.Flow(a, dp(8));
        colors = new LinearLayout(a);
        colors.setGravity(Gravity.CENTER_VERTICAL);
        frameSwitch = new Switch(a);
        textSwitch = new Switch(a);
        frameSwitch.setChecked(edit != null && edit.frame);
        textSwitch.setChecked(edit != null && edit.text);
        frameRow = switchRow(frameSwitch, R.string.rkd_sh_color_frame);
        textRow = switchRow(textSwitch, R.string.rkd_sh_color_text);
        reset = footPill(R.string.rkd_sh_editor_reset, false, v -> reset());

        LinearLayout form = new LinearLayout(a);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20) - panel.frame, dp(4), dp(20) - panel.frame, dp(8));
        form.setFocusableInTouchMode(true); // the field is not to open the keyboard by itself
        form.addView(note, line(Panel.MATCH, Panel.WRAP));
        form.addView(preview, line(Panel.MATCH, Panel.WRAP));
        if (pill.link != null) {
            form.addView(caption(R.string.rkd_sh_send_to));
            form.addView(sendTo, line(Panel.MATCH, Panel.WRAP));
        }
        form.addView(caption(R.string.rkd_sh_name));
        form.addView(name, line(Panel.MATCH, Panel.WRAP));
        form.addView(caption(R.string.rkd_sh_icon));
        form.addView(icons, line(Panel.MATCH, Panel.WRAP));
        LinearLayout.LayoutParams op = line(Panel.MATCH, Panel.WRAP);
        op.topMargin = dp(8);
        form.addView(otherIcons, op);
        form.addView(caption(R.string.rkd_sh_color));
        HorizontalScrollView colorScroll = new shiroikuma.raikidoban.SideScroll(a);
        colorScroll.setHorizontalScrollBarEnabled(false);
        colorScroll.addView(colors);
        form.addView(colorScroll, line(Panel.MATCH, Panel.WRAP));
        form.addView(frameRow, line(Panel.MATCH, Panel.WRAP));
        form.addView(textRow, line(Panel.MATCH, Panel.WRAP));

        // what does not fit scrolls, the foot stays
        ScrollView scroll = new ScrollView(a);
        scroll.addView(form);
        panel.body.addView(scroll, new LinearLayout.LayoutParams(Panel.MATCH, 0, 1f));
        Foot foot = new Foot(a, reset, footPill(R.string.rkd_sh_cancel, false, v -> panel.dialog.dismiss()),
                footPill(isNew ? R.string.rkd_sh_editor_add : R.string.rkd_sh_editor_save, true, v -> save()));
        foot.setPadding(dp(20) - panel.frame, dp(8), dp(20) - panel.frame, dp(16) - panel.frame);
        panel.body.addView(foot, line(Panel.MATCH, Panel.WRAP));

        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refresh();
            }
        });
        frameSwitch.setOnCheckedChangeListener((v, on) -> refresh());
        textSwitch.setOnCheckedChangeListener((v, on) -> refresh());
        rebuildSendTo();
        rebuildIcons();
        rebuildColors();
        refresh();
    }

    void show() {
        panel.show();
    }

    // ---- parts -----------------------------------------------------------------------------------

    private int dp(float v) {
        return Look.dp(a, v);
    }

    private String word(@StringRes int res) {
        return a.getString(res);
    }

    private static LinearLayout.LayoutParams line(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private void nameFrame(boolean focused) {
        name.setBackground(Look.box(a, Color.TRANSPARENT, RkUi.i(RkUi.C_DLG_BORDER), focused ? 2 : 1.25f, 14));
    }

    private View caption(@StringRes int res) {
        TextView t = RkViews.text(a, word(res), 13, RkUi.i(RkUi.C_DLG_TEXT2), false);
        t.setPadding(0, dp(12), 0, dp(4));
        return t;
    }

    private View switchRow(Switch s, @StringRes int res) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        RkTheme.outlinedSwitch(s, false);
        row.addView(s, line(Panel.WRAP, Panel.WRAP));
        TextView t = RkViews.text(a, word(res), 16, RkUi.i(RkUi.C_DLG_TEXT), false);
        t.setPaddingRelative(dp(12), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, Panel.WRAP, 1f));
        row.setOnClickListener(v -> {
            if (s.isEnabled()) s.toggle();
        });
        return row;
    }

    private TextView footPill(@StringRes int res, boolean main, View.OnClickListener onClick) {
        TextView t = RkViews.text(a, word(res), 15, RkUi.i(RkUi.C_DLG_BTN_TEXT), main);
        Look.pill(t, main, 20, 8);
        t.setOnClickListener(onClick);
        return t;
    }

    private void rebuildSendTo() {
        ShareStore.Link link = pill.link;
        if (link == null) return;
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(7), dp(14), dp(7));
        row.setBackground(RkTheme.pill(a, RkUi.i(RkUi.C_SH_FRAME), false));
        ImageView app = new ImageView(a);
        app.setImageDrawable(pill.appIcon(a));
        LinearLayout.LayoutParams ip = line(dp(22), dp(22));
        ip.setMarginEnd(dp(8));
        row.addView(app, ip);
        TextView t = RkViews.text(a, link.name, 15, RkUi.i(RkUi.C_SH_NAME), false);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(0, Panel.WRAP, 1f));
        row.addView(PillMenu.chevron(a, RkUi.i(RkUi.C_SH_NAME)));
        row.setOnClickListener(v -> chooseDestination(link));
        sendTo.removeAllViews();
        sendTo.addView(row, new FrameLayout.LayoutParams(Panel.MATCH, Panel.WRAP));
    }

    private void rebuildIcons() {
        icons.removeAllViews();
        iconTile(null, pill.ownIcon(a), word(R.string.rkd_sh_own_icon));
        int n = 0;
        for (Object[] g : SharePill.GLYPHS) {
            iconTile((String) g[0], SharePill.glyph(a, (Integer) g[1], color), a.getString(R.string.rkd_icon_n, ++n));
        }
        otherIcons.removeAllViews();
        otherIconPill(R.string.rkd_sh_app_icon, R.drawable.rkd_sh_android, appIcon,
                v -> new AppPicker(a, i -> takePicture(SharePicture.ofIcon(i), true)).show());
        otherIconPill(R.string.rkd_sh_picture, R.drawable.rkd_sh_image, !appIcon, v -> choosePicture());
    }

    // The one in use wears what was chosen.
    private void otherIconPill(@StringRes int res, int glyph, boolean itsKind, View.OnClickListener onClick) {
        Drawable chosen = itsKind ? SharePicture.decode(a, picture) : null;
        int ink = RkUi.i(RkUi.C_SH_NAME);
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(12), dp(7), dp(14), dp(7));
        row.setBackground(RkTheme.pill(a, RkUi.i(chosen != null ? RkUi.C_SH_CHOSEN : RkUi.C_SH_FRAME), chosen != null));
        ImageView image = new ImageView(a);
        image.setImageDrawable(chosen != null ? chosen : SharePill.glyph(a, glyph, ink));
        LinearLayout.LayoutParams ip = line(dp(22), dp(22));
        ip.setMarginEnd(dp(8));
        row.addView(image, ip);
        row.addView(RkViews.text(a, word(res), 15, ink, chosen != null));
        row.addView(PillMenu.chevron(a, ink));
        row.setSelected(chosen != null);
        row.setOnClickListener(onClick);
        otherIcons.addView(row, new ViewGroup.LayoutParams(Panel.WRAP, Panel.WRAP));
    }

    private void takePicture(@NonNull String png, boolean ofApp) {
        picture = png;
        appIcon = ofApp;
        icon = null;
        rebuildIcons();
        rebuildColors();
        refresh();
    }

    private void choosePicture() {
        RkFileDialog.open(a, R.string.rkd_fd_for_share_icon, null, SharePicture.ENDINGS, file -> new Thread(() -> {
            String png = SharePicture.ofFile(file);
            a.runOnUiThread(() -> {
                if (!panel.dialog.isShowing()) return;
                if (png == null) RkViews.toast(a, word(R.string.rkd_sh_picture_unreadable));
                else takePicture(png, false);
            });
        }, "rkd-share-picture").start());
    }

    private void iconTile(@Nullable String key, Drawable shown, String said) {
        boolean chosen = picture == null && Objects.equals(key, icon);
        ImageView v = new ImageView(a);
        v.setImageDrawable(shown);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(dp(9), dp(9), dp(9), dp(9));
        v.setBackground(Look.box(a, Color.TRANSPARENT, RkUi.i(chosen ? RkUi.C_SH_CHOSEN : RkUi.C_SH_TILE), chosen ? 3 : 1, 10));
        v.setSelected(chosen);
        v.setContentDescription(said);
        v.setOnClickListener(x -> {
            icon = key;
            picture = null;
            rebuildIcons();
            rebuildColors();
            refresh();
        });
        icons.addView(v, new ViewGroup.LayoutParams(dp(ICON_TILE), dp(ICON_TILE)));
    }

    private GradientDrawable disc(int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        d.setStroke(Math.max(1, dp(1)), RkUi.i(RkUi.C_SH_TILE));
        return d;
    }

    // The chosen one has a ring around it with the ground between, so that yellow shows it too.
    private Drawable swatch(Drawable fill, boolean chosen) {
        if (!chosen) return fill;
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(dp(3), RkUi.i(RkUi.C_SH_CHOSEN));
        return new LayerDrawable(new Drawable[]{ring, new InsetDrawable(fill, dp(5))});
    }

    private LinearLayout.LayoutParams swatchPlace() {
        LinearLayout.LayoutParams lp = line(dp(SWATCH), dp(SWATCH));
        lp.setMarginEnd(dp(6));
        return lp;
    }

    private void rebuildColors() {
        colors.removeAllViews();
        // First the colours the icon has by itself: several, where it is an app's icon or a picture.
        GradientDrawable own;
        if (icon != null) {
            own = disc(SharePill.glyphColor());
        } else {
            own = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{RkUi.i(RkUi.C_FL_ROSE),
                    RkUi.i(RkUi.C_FL_ORANGE), RkUi.i(RkUi.C_FL_LIGHT_BLUE), RkUi.i(RkUi.C_BAR_FG)});
            own.setShape(GradientDrawable.OVAL);
            own.setStroke(Math.max(1, dp(1)), RkUi.i(RkUi.C_SH_TILE));
        }
        LinearLayout first = new LinearLayout(a);
        first.setGravity(Gravity.CENTER_VERTICAL);
        first.setPaddingRelative(dp(4), dp(4), dp(12), dp(4));
        first.setBackground(RkTheme.pill(a, RkUi.i(color == null ? RkUi.C_SH_CHOSEN : RkUi.C_SH_FRAME), color == null));
        View sample = new View(a);
        sample.setBackground(own);
        first.addView(sample, swatchPlace());
        first.addView(RkViews.text(a, word(R.string.rkd_sh_own_colors), 14, RkUi.i(RkUi.C_DLG_TEXT), color == null));
        first.setOnClickListener(v -> pickColor(null));
        LinearLayout.LayoutParams fp = line(Panel.WRAP, Panel.WRAP);
        fp.setMarginEnd(dp(8));
        colors.addView(first, fp);
        boolean offered = false;
        int n = 0;
        for (int each : SharePill.COLORS) {
            boolean chosen = color != null && color == each;
            offered |= chosen;
            View v = new View(a);
            v.setBackground(swatch(disc(each), chosen));
            v.setContentDescription(a.getString(R.string.rkd_colour_n, ++n));
            v.setSelected(chosen);
            v.setOnClickListener(x -> pickColor(each));
            colors.addView(v, swatchPlace());
        }
        // Last any other colour. It shows the one in use when that is none of the swatches.
        boolean other = color != null && !offered;
        TextView any = RkViews.text(a, "…", 16, other ? readableOn(color) : RkUi.i(RkUi.C_DLG_TEXT), false);
        any.setGravity(Gravity.CENTER);
        any.setBackground(swatch(disc(other ? color : Color.TRANSPARENT), other));
        any.setContentDescription(word(R.string.rkd_sh_any_color));
        any.setOnClickListener(v -> anyColor());
        colors.addView(any, line(dp(SWATCH), dp(SWATCH)));
    }

    private static int readableOn(int c) {
        return 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c) > 140 ? Color.BLACK : Color.WHITE;
    }

    // The pill itself shows each step in the picker; here nothing changes before OK.
    private void anyColor() {
        RkColorPicker.choose(a, word(R.string.rkd_sh_color), color == null ? SharePill.glyphColor() : color,
                c -> pillView(edit(c)), this::pickColor);
    }

    private void pickColor(@Nullable Integer value) {
        if (Objects.equals(value, color)) return;
        color = value;
        rebuildColors();
        rebuildIcons();
        refresh();
    }

    // ---- state -----------------------------------------------------------------------------------

    /** What differs from the pill as it is by itself; null for nothing. */
    @Nullable
    private ShareStore.Edit edit() {
        return edit(color);
    }

    @Nullable
    private ShareStore.Edit edit(@Nullable Integer color) {
        String typed = name.getText().toString().trim();
        String own = typed.isEmpty() || typed.equals(pill.name) ? null : typed;
        if (own == null && icon == null && color == null && picture == null) return null;
        return new ShareStore.Edit(own, icon, color, color != null && frameSwitch.isChecked(), color != null && textSwitch.isChecked(),
                picture, appIcon);
    }

    private void refresh() {
        ShareStore.Edit edit = edit();
        name.setHint(pill.name);
        reset.setVisibility(edit == null ? View.GONE : View.VISIBLE);
        for (Switch s : new Switch[]{frameSwitch, textSwitch}) s.setEnabled(color != null);
        frameRow.setAlpha(color != null ? 1f : 0.38f);
        textRow.setAlpha(color != null ? 1f : 0.38f);

        preview.removeAllViews();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Panel.WRAP, Panel.WRAP);
        lp.topMargin = dp(8);
        preview.addView(pillView(edit), lp);
    }

    /** The pill as it will look. */
    private View pillView(@Nullable ShareStore.Edit edit) {
        LinearLayout shown = new LinearLayout(a);
        shown.setGravity(Gravity.CENTER_VERTICAL);
        shown.setBackground(RkTheme.pill(a, pill.frameColor(edit), true));
        shown.setPadding(dp(12), dp(7), dp(14), dp(7));
        ImageView image = new ImageView(a);
        image.setImageDrawable(pill.icon(a, edit));
        LinearLayout.LayoutParams ip = line(dp(28), dp(28));
        ip.setMarginEnd(dp(10));
        shown.addView(image, ip);
        TextView t = RkViews.text(a, pill.shownName(edit), 16, pill.textColor(edit), true);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        shown.addView(t);
        return shown;
    }

    private void reset() {
        icon = null;
        picture = null;
        color = null;
        frameSwitch.setChecked(false);
        textSwitch.setChecked(false);
        name.setText(pill.name);
        name.setSelection(name.length());
        rebuildIcons();
        rebuildColors();
        refresh();
    }

    private void chooseDestination(ShareStore.Link link) {
        PickDestination.from(a, link.app, link.destination, (chosen, isProtected) -> {
            if (!panel.dialog.isShowing()) return;
            if (!chosen.key().equals(oldKey) && ShareStore.has(a, chosen.key())) {
                RkViews.toast(a, word(R.string.rkd_sh_link_exists));
                return;
            }
            // a name of one's own stays, the name of the old destination does not
            ShareStore.Edit edit = edit();
            boolean ownName = edit != null && edit.name != null;
            pill = new SharePill(chosen.key(), chosen.name, pill.appIcon, chosen);
            if (!ownName) name.setText(chosen.name);
            note.setVisibility(isProtected ? View.VISIBLE : View.GONE);
            rebuildSendTo();
            rebuildIcons();
            refresh();
        });
    }

    private void save() {
        if (pill.link == null) {
            ShareStore.setEdit(a, pill.key, edit());
        } else if (!ShareStore.saveLink(a, isNew ? null : oldKey, pill.link, edit())) {
            RkViews.toast(a, word(R.string.rkd_sh_link_exists));
            return;
        }
        panel.dialog.dismiss();
        onSaved.run();
    }

    /** Reset at the left, the others at the right; Reset on a line of its own when it is too narrow. */
    @SuppressLint("ViewConstructor")
    private static final class Foot extends ViewGroup {
        private final View reset;
        private final View cancel;
        private final View save;
        private final int gap;
        private boolean stacked;

        Foot(@NonNull Context c, View reset, View cancel, View save) {
            super(c);
            this.reset = reset;
            this.cancel = cancel;
            this.save = save;
            gap = Look.dp(c, 8);
            addView(reset);
            addView(cancel);
            addView(save);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int inner = Math.max(0, width - getPaddingLeft() - getPaddingRight());
            int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST), free);
            boolean changed = reset.getVisibility() != GONE;
            stacked = changed && reset.getMeasuredWidth() + cancel.getMeasuredWidth() + save.getMeasuredWidth() + 2 * gap > inner;
            setMeasuredDimension(width, getPaddingTop() + (stacked ? reset.getMeasuredHeight() + gap : 0)
                    + Math.max(cancel.getMeasuredHeight(), save.getMeasuredHeight()) + getPaddingBottom());
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int y = getPaddingTop() + (stacked ? reset.getMeasuredHeight() + gap : 0);
            if (reset.getVisibility() != GONE) place(reset, getPaddingLeft(), getPaddingTop());
            int x = r - l - getPaddingRight() - save.getMeasuredWidth();
            place(save, x, y);
            place(cancel, x - gap - cancel.getMeasuredWidth(), y);
        }

        private static void place(View v, int x, int y) {
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }
}
