package net.pierrox.lightning_launcher.util;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.text.Html;

import net.pierrox.lightning_launcher.data.Folder;
import net.pierrox.lightning_launcher.data.Item;
import net.pierrox.lightning_launcher.data.Shortcut;
import net.pierrox.lightning_launcher.data.Utils;
import net.pierrox.lightning_launcher_extreme.R;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * "Save icon…" of the item menu: writes a shortcut's or folder's icon to a directory picked in
 * 白い熊 書類管理 (shiroikuma.shoruikanri) — never in the system's document picker.
 * <p>
 * This app has no All-files access, so it cannot write to a path. 書類管理's "create file" mode is
 * therefore addressed by component: the directory and the file name are chosen there, and the answer
 * is a content Uri with a write grant. The icon is copied aside before the picker opens, so the answer
 * needs no item and survives a restart of this process.
 */
public final class IconSaver {
    private static final String PICKER_PACKAGE = "shiroikuma.shoruikanri";
    private static final String PICKER_ACTIVITY = "me.zhanghai.android.files.filelist.FileListActivity";
    /** The start directory, as 書類管理 reads it from an intent. */
    private static final String EXTRA_ABSOLUTE_PATH = "org.openintents.extra.ABSOLUTE_PATH";
    private static final String PREF_LAST_DIRECTORY = "icon_save_directory";
    private static final int MAX_NAME_LENGTH = 60;

    private IconSaver() {
    }

    /** Shortcuts and folders have an icon file; panels and dynamic texts show none. */
    public static boolean canSave(Item item) {
        return item != null && (item.getClass() == Shortcut.class || item.getClass() == Folder.class);
    }

    /** Opens the directory picker; the answer goes to {@link #onPicked}. */
    public static void pick(Activity activity, Shortcut shortcut, int requestCode) {
        File icon = shortcut.getCustomIconFile();
        if (!icon.exists()) {
            icon = shortcut.getDefaultIconFile();
        }
        if (!icon.exists() || icon.length() == 0) {
            Flash.show(activity, R.string.icon_save_none);
            return;
        }
        try {
            Utils.copyFile(new byte[8192], icon, pendingFile(activity));
        } catch (IOException e) {
            Flash.show(activity, R.string.icon_save_failed);
            return;
        }

        String[] type = typeOf(icon);
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setClassName(PICKER_PACKAGE, PICKER_ACTIVITY)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(type[0])
                .putExtra(Intent.EXTRA_TITLE, fileName(shortcut) + type[1]);
        String last = PreferenceManager.getDefaultSharedPreferences(activity).getString(PREF_LAST_DIRECTORY, null);
        if (last != null) {
            intent.putExtra(EXTRA_ABSOLUTE_PATH, last);
        }
        try {
            activity.startActivityForResult(intent, requestCode);
        } catch (ActivityNotFoundException | SecurityException e) {
            Flash.show(activity, R.string.icon_save_no_picker);
        }
    }

    /** Writes the icon set aside by {@link #pick} to the chosen file. */
    public static void onPicked(Context context, int resultCode, Intent data) {
        final Context app = context.getApplicationContext();
        final File pending = pendingFile(app);
        final Uri uri = resultCode == Activity.RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) {
            pending.delete();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean written = write(app, pending, uri);
                pending.delete();
                final String path = pathOf(uri);
                if (written && path != null) {
                    PreferenceManager.getDefaultSharedPreferences(app).edit()
                            .putString(PREF_LAST_DIRECTORY, new File(path).getParent()).apply();
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        if (written) {
                            Flash.show(app, app.getString(R.string.icon_save_done,
                                    path != null ? path : uri.getLastPathSegment()));
                        } else {
                            Flash.show(app, R.string.icon_save_failed);
                        }
                    }
                });
            }
        }, "icon-save").start();
    }

    private static boolean write(Context context, File from, Uri to) {
        // 書類管理 creates a new file on the first open but serves that open through a proxy descriptor,
        // which may refuse to truncate. Once the file exists it is opened directly — so create it first.
        try {
            OutputStream create = context.getContentResolver().openOutputStream(to, "wt");
            if (create != null) {
                create.close();
            }
        } catch (Exception e) {
            // the open below decides
        }
        try (InputStream in = new FileInputStream(from);
             OutputStream out = context.getContentResolver().openOutputStream(to, "wt")) {
            if (out == null) {
                return false;
            }
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
            out.flush();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static File pendingFile(Context context) {
        return new File(context.getCacheDir(), "icon_to_save");
    }

    /** MIME type and extension of an icon file: a custom icon is kept in the format it was picked in. */
    private static String[] typeOf(File icon) {
        if (Utils.isSvgFile(icon)) {
            return new String[]{"image/svg+xml", ".svg"};
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(icon.getAbsolutePath(), o);
        if ("image/jpeg".equals(o.outMimeType)) {
            return new String[]{o.outMimeType, ".jpg"};
        }
        if ("image/gif".equals(o.outMimeType)) {
            return new String[]{o.outMimeType, ".gif"};
        }
        if ("image/webp".equals(o.outMimeType)) {
            return new String[]{o.outMimeType, ".webp"};
        }
        return new String[]{"image/png", ".png"};
    }

    /** The item's label as a file name, without the characters a file name cannot carry. */
    private static String fileName(Shortcut shortcut) {
        String label = shortcut.getLabel();
        String name = label == null ? "" : Html.fromHtml(label).toString();
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\uFFFC]+", " ").replaceAll("\\s+", " ").trim();
        if (name.codePointCount(0, name.length()) > MAX_NAME_LENGTH) {
            name = name.substring(0, name.offsetByCodePoints(0, MAX_NAME_LENGTH)).trim();
        }
        while (name.startsWith(".")) {
            name = name.substring(1);
        }
        if (name.isEmpty()) {
            String pkg = Utils.getPackageNameForItem(shortcut);
            name = pkg != null ? pkg : "icon";
        }
        return name;
    }

    /** The real path inside 書類管理's Uri (content://…/file%3A%2F%2F%2Fstorage…), or null. */
    private static String pathOf(Uri uri) {
        String s = uri.getPath();
        if (s == null) {
            return null;
        }
        if (s.startsWith("/")) {
            s = s.substring(1);
        }
        if (s.startsWith("file%3A")) {
            s = Uri.decode(s);
        }
        return s.startsWith("file:/") ? Uri.parse(s).getPath() : null;
    }
}
