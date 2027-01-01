package shiroikuma.raikidoban;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.Layout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher.util.UiPills;

/** The shapes of the file dialog and the share dialog: outlined pill, outlined switch, icons on a line. */
public final class RkTheme {

    /** What a row does, which colours its icon. */
    public enum Role {
        VIEW(UiSlot.ACCENT),
        CONNECT(UiSlot.ICON_CONNECT),
        SHARE(UiSlot.ICON_SHARE),
        BLOCK(UiSlot.ICON_BLOCK),
        DELETE(UiSlot.DELETE);

        private final UiSlot slot;

        Role(UiSlot slot) {
            this.slot = slot;
        }

        public int color() {
            return UiTheme.color(slot);
        }
    }

    private RkTheme() {
    }

    /** A colour {@code f} of the way from {@code from} to {@code to}, opaque. */
    public static int mix(int from, int to, float f) {
        return UiPills.blend(from, to, f);
    }

    /** An icon as tall as its label's line: 1.25 × the text size, never under 18 dp. */
    public static int labelIconSize(@NonNull TextView label) {
        return Math.round(Math.max(RkUi.dp(label.getContext(), 18), label.getTextSize() * 1.25f));
    }

    @Nullable
    public static Drawable tinted(@NonNull Context c, int res, int color, int sizePx) {
        Drawable d = c.getDrawable(res);
        if (d == null) return null;
        d = d.mutate();
        d.setTintList(null);
        d.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        d.setBounds(0, 0, sizePx, sizePx);
        return d;
    }

    /**
     * The icon of a label, standing on the label's FIRST line: a start drawable is centred on the whole
     * label, so beside a label that wraps it would drift down, away from the words it belongs to.
     */
    @Nullable
    public static Drawable firstLine(@Nullable Drawable icon, @NonNull final TextView label) {
        if (icon == null) return null;
        DrawableWrapper w = new DrawableWrapper(icon) {
            @Override
            public void draw(@NonNull Canvas canvas) {
                Layout l = label.getLayout();
                float dy = 0;
                if (l != null && l.getLineCount() > 1) {
                    int content = label.getHeight() - label.getCompoundPaddingTop() - label.getCompoundPaddingBottom();
                    dy = (l.getLineBottom(0) - l.getLineTop(0) - content) / 2f;
                }
                canvas.save();
                canvas.translate(0, dy);
                super.draw(canvas);
                canvas.restore();
            }
        };
        w.setBounds(icon.getBounds());
        return w;
    }

    /** An outlined pill, transparent inside, with a ripple of its frame colour. */
    @NonNull
    public static Drawable pill(@NonNull Context c, int frame, boolean main) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.TRANSPARENT);
        g.setStroke(Math.max(1, Math.round(RkUi.dp(c, main ? UiPills.MAIN_DP : UiPills.REGULAR_DP))), frame);
        g.setCornerRadius(RkUi.dp(c, 100));
        return new RippleDrawable(ColorStateList.valueOf((frame & 0x00FFFFFF) | 0x4D000000), g, null);
    }

    /** Gives {@code s} the outlined switch (≈ 56 × 28 dp, or {@code small} ≈ 44 × 22 dp). */
    public static void outlinedSwitch(@NonNull Switch s, boolean small) {
        Context c = s.getContext();
        int on = UiTheme.color(UiSlot.ACCENT);
        int off = UiTheme.color(UiSlot.SWITCH_OFF);
        float h = small ? 22 : 28;
        StateListDrawable track = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, track(c, on, h));
        track.addState(new int[]{}, track(c, off, h));
        StateListDrawable thumb = new StateListDrawable();
        thumb.addState(new int[]{android.R.attr.state_checked}, dot(c, on, h));
        thumb.addState(new int[]{}, dot(c, off, h));
        s.setThumbTintList(null);
        s.setTrackTintList(null);
        s.setTrackDrawable(track);
        s.setThumbDrawable(thumb);
        s.setShowText(false);
        s.setSwitchMinWidth(Math.round(RkUi.dp(c, small ? 40 : 52)));
        s.setMinHeight(0);
        s.setMinimumHeight(0);
        s.setBackground(null);
        s.setAlpha(s.isEnabled() ? 1f : 0.38f);
    }

    private static Drawable track(Context c, int color, float hDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.TRANSPARENT);
        g.setStroke(Math.max(1, Math.round(RkUi.dp(c, 2))), color);
        g.setCornerRadius(RkUi.dp(c, 100));
        g.setSize(Math.round(RkUi.dp(c, hDp * 2)), Math.round(RkUi.dp(c, hDp)));
        return g;
    }

    /** The thumb: a square as tall as the track holding a solid dot of 46 % of that height, centred. */
    private static Drawable dot(Context c, int color, float hDp) {
        int box = Math.round(RkUi.dp(c, hDp));
        int d = Math.round(box * 0.46f);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setSize(d, d);
        int inset = (box - d) / 2;
        // a layer inset, not an InsetDrawable: the switch would take that one's insets for the thumb's
        // optical insets and shrink the track by them
        LayerDrawable ld = new LayerDrawable(new Drawable[]{g});
        ld.setLayerSize(0, d, d);
        ld.setLayerInset(0, inset, inset, box - d - inset, box - d - inset);
        return ld;
    }
}
