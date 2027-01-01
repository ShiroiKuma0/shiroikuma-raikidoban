package shiroikuma.raikidoban.files;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import shiroikuma.raikidoban.LOG;
import net.pierrox.lightning_launcher_extreme.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import shiroikuma.raikidoban.RkViews;

/**
 * Android's own picker, for the case that the All files access is missing or refused, so that saving,
 * opening and choosing never fail (black-yellow-theme skill, “Every app has it built in”). An activity
 * of its own without a look, because the places that ask are of several kinds.
 */
public final class SystemPicker extends Activity {

    public interface OnUri {
        void on(@NonNull Uri uri);
    }

    private static final String INTENT = "intent";
    @Nullable
    private static OnUri waiting;

    public static void open(@NonNull Activity a, @NonNull OnUri onUri) {
        go(a, new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), onUri);
    }

    public static void create(@NonNull Activity a, @NonNull String mime, @NonNull String name, @NonNull OnUri onUri) {
        go(a, new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime)
                .putExtra(Intent.EXTRA_TITLE, name), onUri);
    }

    public static void directory(@NonNull Activity a, @Nullable Uri initial, @NonNull OnUri onUri) {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if (initial != null) picker.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial);
        go(a, picker, onUri);
    }

    private static void go(Activity a, Intent picker, OnUri onUri) {
        waiting = onUri;
        a.startActivity(new Intent(a, SystemPicker.class).putExtra(INTENT, picker));
    }

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) return; // the picker is open already
        Intent picker = getIntent().getParcelableExtra(INTENT);
        try {
            startActivityForResult(picker, 1);
        } catch (Exception e) {
            LOG.e(e);
            RkViews.toast(this, String.valueOf(e.getMessage()));
            finish();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, @Nullable Intent data) {
        OnUri to = waiting;
        waiting = null;
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        finish();
        if (uri == null || to == null) return;
        try {
            int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if ((data.getFlags() & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
                getContentResolver().takePersistableUriPermission(uri, flags);
            }
        } catch (Exception e) {
            LOG.e(e); // good for this once, then
        }
        to.on(uri);
    }

    /** The picked file as a real one: a copy in {@code into}, under its own name; made off the main thread. */
    public static void copy(@NonNull final Activity a, @NonNull final Uri uri, @NonNull final File into,
                            @NonNull final FileDialog.OnFile onFile) {
        new Thread(() -> {
            File target = null;
            String error = null;
            try {
                String name = nameOf(a, uri).replace("/", "");
                if (name.isEmpty() || name.equals(".") || name.equals("..")) name = "file";
                if (!into.isDirectory() && !into.mkdirs()) throw new IOException(into.getPath());
                target = new File(into, name);
                try (InputStream in = a.getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(target)) {
                    if (in == null) throw new IOException(name);
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
            } catch (Exception e) {
                LOG.e(e);
                error = String.valueOf(e.getMessage());
            }
            final File f = target;
            final String err = error;
            a.runOnUiThread(() -> {
                if (err != null) RkViews.toast(a, a.getString(R.string.rkd_fd_copy_failed, err));
                else onFile.on(f);
            });
        }, "rkd-fd-copy").start();
    }

    private static String nameOf(Activity a, Uri uri) {
        try (Cursor c = a.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        }
        return String.valueOf(uri.getLastPathSegment());
    }
}
