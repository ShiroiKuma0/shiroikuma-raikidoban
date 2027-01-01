package shiroikuma.raikidoban.share;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.pierrox.lightning_launcher_extreme.R;

import shiroikuma.raikidoban.RkTheme;
import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;

/** A pill of the share dialog as it is by itself, and how it looks with what was changed on it. */
final class SharePill {

    /** The glyphs of the quick targets of 白い熊 書類管理. The keys are the same in every app and never change. */
    static final Object[][] GLYPHS = {
            {"folder", R.drawable.rkd_sh_directory},
            {"move", R.drawable.rkd_sh_move},
            {"send", R.drawable.rkd_sh_send},
            {"terminal", R.drawable.rkd_sh_terminal},
            {"movie", R.drawable.rkd_sh_movie},
            {"video", R.drawable.rkd_sh_video},
            {"image", R.drawable.rkd_sh_image},
            {"camera", R.drawable.rkd_sh_camera},
            {"audio", R.drawable.rkd_sh_audio},
            {"book", R.drawable.rkd_sh_book},
            {"document", R.drawable.rkd_sh_document},
            {"archive", R.drawable.rkd_sh_archive},
            {"android", R.drawable.rkd_sh_android},
            {"download", R.drawable.rkd_sh_download},
            {"cloud", R.drawable.rkd_sh_cloud},
            {"computer", R.drawable.rkd_sh_computer},
            {"sd", R.drawable.rkd_sh_sd},
            {"lock", R.drawable.rkd_sh_lock},
            {"home", R.drawable.rkd_sh_home},
            {"work", R.drawable.rkd_sh_work},
            {"star", R.drawable.rkd_sh_star},
            {"heart", R.drawable.rkd_sh_heart},
            {"bookmark", R.drawable.rkd_sh_bookmark},
            {"person", R.drawable.rkd_sh_person},
            {"bolt", R.drawable.rkd_sh_bolt},
    };

    /** The colours the editor offers: a choice of 白い熊's own, the same in every app. */
    static final int[] COLORS = {0xFF3399FF, 0xFFFFFF00, 0xFF8C8C00, 0xFFFF2222, 0xFFFF8800, 0xFF33DD33, 0xFF00DDEE,
            0xFFAA66FF, 0xFFFFFFFF};

    /** Under which its place in the order, its edits and whether it is hidden are kept. */
    final String key;
    final String name;
    /** The icon of the app behind it; null when the app is gone. */
    @Nullable
    final Drawable appIcon;
    /** For a direct target only. */
    @Nullable
    final ShareStore.Link link;

    SharePill(@NonNull String key, @NonNull String name, @Nullable Drawable appIcon, @Nullable ShareStore.Link link) {
        this.key = key;
        this.name = name;
        this.appIcon = appIcon;
        this.link = link;
    }

    String shownName(@Nullable ShareStore.Edit edit) {
        return edit == null || edit.name == null ? name : edit.name;
    }

    Drawable icon(@NonNull Context c, @Nullable ShareStore.Edit edit) {
        Drawable base = edit == null ? null : SharePicture.decode(c, edit.picture);
        if (base == null) base = edit != null && edit.icon != null ? glyph(c, glyphRes(edit.icon), edit.color) : picture(c);
        if (base == null) return ownIcon(c); // the app's own already: nothing to add
        return appIcon == null ? base : new WithApp(base, fresh(appIcon), RkViews.ground());
    }

    /** The first icon the editor offers. */
    Drawable ownIcon(@NonNull Context c) {
        Drawable picture = picture(c);
        return picture == null ? appIcon(c) : picture;
    }

    Drawable appIcon(@NonNull Context c) {
        return appIcon == null ? glyph(c, R.drawable.rkd_share_sign, null) : fresh(appIcon);
    }

    @Nullable
    private Drawable picture(Context c) {
        return link == null ? null : SharePicture.decode(c, link.picture);
    }

    int frameColor(@Nullable ShareStore.Edit edit) {
        return edit != null && edit.frame && edit.color != null ? edit.color : RkUi.i(RkUi.C_SH_FRAME);
    }

    int textColor(@Nullable ShareStore.Edit edit) {
        return edit != null && edit.text && edit.color != null ? edit.color : RkUi.i(RkUi.C_SH_NAME);
    }

    /** The colour of a glyph with “Own colours”. */
    static int glyphColor() {
        return RkUi.i(RkUi.C_SH_NAME);
    }

    static int glyphRes(@NonNull String key) {
        for (Object[] g : GLYPHS) if (g[0].equals(key)) return (Integer) g[1];
        return R.drawable.rkd_sh_directory;
    }

    static Drawable glyph(@NonNull Context c, int res, @Nullable Integer color) {
        return RkTheme.tinted(c, res, color == null ? glyphColor() : color, RkViews.dp(c, 24));
    }

    // Each place an icon is drawn at sets its bounds.
    private static Drawable fresh(Drawable d) {
        return d.getConstantState() == null ? d : d.getConstantState().newDrawable().mutate();
    }

    /** An icon with the small icon of the app at its lower right, on a disc of the ground. */
    private static final class WithApp extends Drawable {
        private final Drawable base;
        private final Drawable app;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        WithApp(Drawable base, Drawable app, int ground) {
            this.base = base;
            this.app = app;
            fill.setColor(ground);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            int size = Math.min(getBounds().width(), getBounds().height());
            if (size <= 0) return;
            int x = getBounds().left;
            int y = getBounds().top;
            // a little smaller than the bounds, so that the small one can stand out of it
            int icon = Math.round(size * 0.86f);
            base.setBounds(x, y, x + icon, y + icon);
            base.draw(canvas);
            float disc = size * 0.54f;
            float left = x + size - disc;
            float top = y + size - disc;
            canvas.drawCircle(left + disc / 2, top + disc / 2, disc / 2, fill);
            float in = disc * 0.08f;
            app.setBounds(Math.round(left + in), Math.round(top + in), Math.round(left + disc - in), Math.round(top + disc - in));
            app.draw(canvas);
        }

        @Override
        public void setAlpha(int alpha) {
            base.setAlpha(alpha);
            app.setAlpha(alpha);
            fill.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter f) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
