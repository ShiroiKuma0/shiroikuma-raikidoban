package shiroikuma.raikidoban.files;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.ThumbnailUtils;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;

import java.io.File;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The small pictures of the tiles: made off the main thread, only for what is on the screen, kept in memory. */
final class Thumbs {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>((int) Math.min(48L << 20, Runtime.getRuntime().maxMemory() / 10)) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
    /** Which picture each view waits for: a view that shows another entry by now is passed over. */
    private static final Map<ImageView, String> WAITS = Collections.synchronizedMap(new WeakHashMap<>());

    private Thumbs() {
    }

    static void clear(@NonNull ImageView view) {
        WAITS.remove(view);
        view.setImageDrawable(null);
    }

    static void load(@NonNull final ImageView view, @NonNull final View icon, @NonNull final FileEntry e, final int px) {
        final String key = e.file.getAbsolutePath() + "@" + e.modified + "@" + px;
        WAITS.put(view, key);
        Bitmap ready = CACHE.get(key);
        if (ready != null) {
            show(view, icon, e, ready);
            return;
        }
        final Context app = view.getContext().getApplicationContext();
        POOL.execute(() -> {
            if (!key.equals(WAITS.get(view))) return;
            final Bitmap b;
            try {
                b = make(app, e, px);
            } catch (Exception | OutOfMemoryError x) {
                return; // what cannot be decoded keeps its icon
            }
            if (b == null) return;
            CACHE.put(key, b);
            MAIN.post(() -> {
                if (key.equals(WAITS.get(view))) show(view, icon, e, b);
            });
        });
    }

    private static void show(ImageView view, View icon, FileEntry e, Bitmap b) {
        view.setScaleType(e.kind == FileEntry.Kind.APPS ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        view.setImageBitmap(b);
        icon.setVisibility(View.INVISIBLE);
    }

    private static Bitmap make(Context c, FileEntry e, int px) throws Exception {
        String path = e.file.getAbsolutePath();
        if (e.kind == FileEntry.Kind.APPS) {
            PackageInfo info = c.getPackageManager().getPackageArchiveInfo(path, 0);
            if (info == null || info.applicationInfo == null) return null;
            info.applicationInfo.sourceDir = path;
            info.applicationInfo.publicSourceDir = path;
            Drawable d = info.applicationInfo.loadIcon(c.getPackageManager());
            Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, px, px);
            d.draw(new Canvas(b));
            return b;
        }
        boolean video = e.kind == FileEntry.Kind.VIDEOS;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            File f = e.file;
            Size size = new Size(px, px);
            return video ? ThumbnailUtils.createVideoThumbnail(f, size, null)
                    : ThumbnailUtils.createImageThumbnail(f, size, null);
        }
        //noinspection deprecation
        if (video) return ThumbnailUtils.createVideoThumbnail(path, MediaStore.Images.Thumbnails.MINI_KIND);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= px && o.outHeight / (sample * 2) >= px) sample *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = sample;
        return BitmapFactory.decodeFile(path, o);
    }
}
