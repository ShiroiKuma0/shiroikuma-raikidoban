package shiroikuma.raikidoban.share;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import shiroikuma.raikidoban.LOG;
import net.pierrox.lightning_launcher_extreme.R;

import java.io.ByteArrayOutputStream;

import shiroikuma.raikidoban.RkViews;

/**
 * Lets a destination be chosen in another app. An activity of its own without a look, because the places
 * that share are of several kinds; nothing comes back when none was chosen.
 */
public final class PickDestination extends Activity {

    interface OnPicked {
        void on(@NonNull ShareStore.Link link, boolean isProtected);
    }

    private static final String APP = "app";
    private static final int MAX_BYTES = 128 * 1024;
    private static final int MAX_SIDE = 96;
    @Nullable
    private static OnPicked waiting;

    /** @param current the destination the pill has now, for the other app to show as chosen */
    static void from(@NonNull Activity a, @NonNull String app, @Nullable String current, @NonNull OnPicked onPicked) {
        waiting = onPicked;
        a.startActivity(new Intent(a, PickDestination.class).putExtra(APP, app)
                .putExtra(ShareTargets.EXTRA_DESTINATION, current));
    }

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) return; // the other app is open already
        Intent ask = new Intent(ShareTargets.ACTION_PICK).setPackage(getIntent().getStringExtra(APP));
        String current = getIntent().getStringExtra(ShareTargets.EXTRA_DESTINATION);
        if (current != null) ask.putExtra(ShareTargets.EXTRA_DESTINATION, current);
        try {
            startActivityForResult(ask, 1);
        } catch (Exception e) {
            LOG.e(e);
            waiting = null;
            RkViews.toast(this, getString(R.string.rkd_sh_app_gone));
            finish();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, @Nullable Intent data) {
        OnPicked to = waiting;
        waiting = null;
        finish();
        String app = getIntent().getStringExtra(APP);
        String destination = result == RESULT_OK && data != null ? data.getStringExtra(ShareTargets.EXTRA_DESTINATION) : null;
        if (to == null || app == null || TextUtils.isEmpty(destination)) return;
        String label = data.getStringExtra(ShareTargets.EXTRA_LABEL);
        if (label == null || label.trim().isEmpty()) label = getString(R.string.rkd_sh_unnamed);
        to.on(new ShareStore.Link(app, destination, label, picture(data.getByteArrayExtra(ShareTargets.EXTRA_ICON))),
                data.getBooleanExtra(ShareTargets.EXTRA_PROTECTED, false));
    }

    // The picture comes from another app: its size is looked at before it is decoded, and what is kept is
    // encoded anew. One that is not as agreed is left out.
    @Nullable
    private static String picture(@Nullable byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            if (!"image/png".equals(o.outMimeType) || o.outWidth < 1 || o.outWidth > MAX_SIDE
                    || o.outHeight < 1 || o.outHeight > MAX_SIDE) return null;
            Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (b == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        } catch (RuntimeException e) {
            LOG.e(e);
            return null;
        }
    }
}
