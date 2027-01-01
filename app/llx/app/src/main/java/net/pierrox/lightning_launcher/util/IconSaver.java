package net.pierrox.lightning_launcher.util;

import shiroikuma.raikidoban.RkFileDialog;
import android.app.Activity;
import android.content.Context;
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
 * "Save icon…" of the item menu: writes a shortcut's or folder's icon to a file chosen in our own file
 * dialog. The icon is copied aside before the dialog opens, so that nothing depends on the item any more.
 */
public final class IconSaver {
    private static final String PREF_LAST_DIRECTORY = "icon_save_directory";
    private static final int MAX_NAME_LENGTH = 60;

    private IconSaver() {
    }

    /** Shortcuts and folders have an icon file; panels and dynamic texts show none. */
    public static boolean canSave(Item item) {
        return item != null && (item.getClass() == Shortcut.class || item.getClass() == Folder.class);
    }

    /** Asks where to save the icon and writes it there. */
    public static void pick(Activity activity, Shortcut shortcut) {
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
        String last = PreferenceManager.getDefaultSharedPreferences(activity).getString(PREF_LAST_DIRECTORY, null);
        RkFileDialog.save(activity, R.string.rkd_fd_for_icon, last == null ? null : new File(last),
                fileName(shortcut) + "." + type[1], type[1], type[0], uri -> store(activity, uri));
    }

    /** Writes the icon set aside by {@link #pick} to the chosen file. */
    private static void store(Context context, final Uri uri) {
        final Context app = context.getApplicationContext();
        final File pending = pendingFile(app);
        new Thread(() -> {
            final boolean written = write(app, pending, uri);
            pending.delete();
            final String path = "file".equals(uri.getScheme()) ? uri.getPath() : null;
            if (written && path != null) {
                PreferenceManager.getDefaultSharedPreferences(app).edit()
                        .putString(PREF_LAST_DIRECTORY, new File(path).getParent()).apply();
            }
            new Handler(Looper.getMainLooper()).post(() -> {
                if (written) {
                    Flash.show(app, app.getString(R.string.icon_save_done,
                            path != null ? path : uri.getLastPathSegment()));
                } else {
                    Flash.show(app, R.string.icon_save_failed);
                }
            });
        }, "icon-save").start();
    }

    private static boolean write(Context context, File from, Uri to) {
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

    /** MIME type and ending of an icon file: a custom icon is kept in the format it was picked in. */
    private static String[] typeOf(File icon) {
        if (Utils.isSvgFile(icon)) {
            return new String[]{"image/svg+xml", "svg"};
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(icon.getAbsolutePath(), o);
        if ("image/jpeg".equals(o.outMimeType)) {
            return new String[]{o.outMimeType, "jpg"};
        }
        if ("image/gif".equals(o.outMimeType)) {
            return new String[]{o.outMimeType, "gif"};
        }
        if ("image/webp".equals(o.outMimeType)) {
            return new String[]{o.outMimeType, "webp"};
        }
        return new String[]{"image/png", "png"};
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
}
