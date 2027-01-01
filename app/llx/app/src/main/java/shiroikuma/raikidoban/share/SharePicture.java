package shiroikuma.raikidoban.share;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.ExifInterface;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import shiroikuma.raikidoban.LOG;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

/**
 * The small pictures a pill can wear: the icon of any app, or the middle square of a picture of one's own
 * (after {@code SkSharePicture.kt} of 白い熊 書類管理). Both are drawn once into a PNG of 96 × 96 px and kept
 * with the pill as Base64 text, so that they stay when the app or the picture is gone, and travel in the
 * export.
 */
final class SharePicture {

    static final int SIZE = 96;
    /** What Android decodes by itself. */
    static final String[] ENDINGS = {"jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif"};

    private SharePicture() {
    }

    @Nullable
    static Drawable decode(@NonNull Context c, @Nullable String picture) {
        if (picture == null) return null;
        try {
            byte[] bytes = Base64.decode(picture, Base64.DEFAULT);
            Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            return b == null ? null : new BitmapDrawable(c.getResources(), b);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String encode(Bitmap b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    static String ofIcon(@NonNull Drawable icon) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, SIZE, SIZE);
        icon.draw(new Canvas(b));
        return encode(b);
    }

    /** Reads the file, so not on the main thread. Null when it is no picture that can be read. */
    @Nullable
    static String ofFile(@NonNull File file) {
        try {
            // The size first: a photo is never decoded whole for a small square.
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), o);
            int shorter = Math.min(o.outWidth, o.outHeight);
            if (shorter <= 0) return null;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample(shorter);
            Bitmap b = BitmapFactory.decodeFile(file.getPath(), o);
            return b == null ? null : encode(middleSquare(b, orientation(file)));
        } catch (Exception | OutOfMemoryError e) {
            LOG.e(e);
            return null;
        }
    }

    /** By how much to shrink while decoding: the shorter side stays at least {@link #SIZE}. */
    static int sample(int shorter) {
        int by = 1;
        while (shorter / (by * 2) >= SIZE) by *= 2;
        return by;
    }

    private static int orientation(File file) {
        try {
            return new ExifInterface(file.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | RuntimeException e) {
            return ExifInterface.ORIENTATION_NORMAL; // no such data: it is the right way up
        }
    }

    // A camera says in the EXIF data which way up the picture is: mirrored first, then turned.
    private static Bitmap middleSquare(Bitmap source, int orientation) {
        boolean mirrored = false;
        int turn = 0;
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                mirrored = true;
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                turn = 180;
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                mirrored = true;
                turn = 180;
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                mirrored = true;
                turn = 270;
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                turn = 90;
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                mirrored = true;
                turn = 90;
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                turn = 270;
                break;
            default:
                break;
        }
        float scale = SIZE / (float) Math.min(source.getWidth(), source.getHeight());
        Matrix m = new Matrix();
        m.postTranslate(-source.getWidth() / 2f, -source.getHeight() / 2f);
        m.postScale(scale, scale);
        if (mirrored) m.postScale(-1, 1);
        m.postRotate(turn);
        m.postTranslate(SIZE / 2f, SIZE / 2f);
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(source, m, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return out;
    }
}
