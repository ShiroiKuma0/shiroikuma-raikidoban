package shiroikuma.raikidoban;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import net.pierrox.lightning_launcher_extreme.R;

import java.io.File;

import shiroikuma.raikidoban.files.FileDialog;
import shiroikuma.raikidoban.files.SystemPicker;
import shiroikuma.raikidoban.files.TagStore;

/**
 * Saving, opening, choosing a directory: every place of the app that asks for a file goes through here
 * to the one file dialog ({@link FileDialog}). Without the All files access Android's own picker answers
 * instead, so that no action fails for want of it.
 */
public final class RkFileDialog {

    private RkFileDialog() {
    }

    public static boolean hasAccess(@NonNull Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return Environment.isExternalStorageManager();
        return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** The system's page (or, before Android 11, its question) where the access is granted and taken back. */
    public static void requestAccess(@NonNull Activity a) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            a.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
            return;
        }
        try {
            a.startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.fromParts("package", a.getPackageName(), null)));
        } catch (RuntimeException e) {
            LOG.e(e);
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (RuntimeException e2) {
                RkViews.toast(a, String.valueOf(e2.getMessage()));
            }
        }
    }

    /** Opens a file with one of the endings; from Android's picker it comes as a copy in the cache. */
    public static void open(@NonNull Activity a, @StringRes int purpose, @Nullable File start, @NonNull String[] exts,
                            @NonNull FileDialog.OnFile onFile) {
        if (hasAccess(a)) {
            new FileDialog(a, FileDialog.Mode.OPEN, a.getString(purpose), start, null, exts, onFile).show();
        } else {
            SystemPicker.open(a, uri -> SystemPicker.copy(a, uri, new File(a.getCacheDir(), "picked"), onFile));
        }
    }

    /** A file to save into: a file Uri; from Android's picker the Uri of the document it has made. */
    public static void save(@NonNull Activity a, @StringRes int purpose, @Nullable File start, @NonNull String name,
                            @NonNull String ext, @NonNull String mime, @NonNull SystemPicker.OnUri onUri) {
        if (hasAccess(a)) {
            new FileDialog(a, FileDialog.Mode.SAVE, a.getString(purpose), start, name, new String[]{ext},
                    f -> onUri.on(Uri.fromFile(f))).show();
        } else {
            SystemPicker.create(a, mime, name, onUri);
        }
    }

    /**
     * A directory: a file Uri; from Android's picker a tree Uri.
     *
     * @param initial the tree Android's picker opens at, where it is the one that answers
     */
    public static void directory(@NonNull Activity a, @StringRes int purpose, @Nullable File start,
                                 @Nullable Uri initial, @NonNull SystemPicker.OnUri onUri) {
        if (hasAccess(a)) {
            new FileDialog(a, FileDialog.Mode.DIRECTORY, a.getString(purpose), start, null, new String[0],
                    f -> onUri.on(Uri.fromFile(f))).show();
        } else {
            SystemPicker.directory(a, initial, onUri);
        }
    }

    /** Chooses the tag list (an Org file); {@code done} runs after it is set. */
    public static void pickTagList(@NonNull final Activity a, @NonNull final Runnable done) {
        final FileDialog.OnFile set = f -> {
            TagStore.setPath(a, f.getAbsolutePath());
            done.run();
        };
        if (hasAccess(a)) {
            String now = TagStore.path(a);
            open(a, R.string.rkd_fd_for_tags, now == null ? null : new File(now).getParentFile(), new String[]{"org"}, set);
        } else {
            // the path is kept, so the copy goes where it is not cleared away
            SystemPicker.open(a, uri -> SystemPicker.copy(a, uri, new File(a.getNoBackupFilesDir(), "tag-list"), set));
        }
    }
}
