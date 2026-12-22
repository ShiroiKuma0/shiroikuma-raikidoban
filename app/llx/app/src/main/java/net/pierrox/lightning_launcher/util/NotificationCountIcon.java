package net.pierrox.lightning_launcher.util;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import net.pierrox.lightning_launcher.configuration.ShortcutConfig;
import net.pierrox.lightning_launcher.data.Item;
import net.pierrox.lightning_launcher.data.Page;
import net.pierrox.lightning_launcher.data.Shortcut;
import net.pierrox.lightning_launcher.data.Utils;
import net.pierrox.lightning_launcher.engine.LightningEngine;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * The notification-count icon of the desktop: a shortcut whose picture is the count drawn by 白い熊 自由作業盤
 * (the Ensō alone at zero, the kanji number over it otherwise). The contract is the one 自由作業盤 publishes
 * (docs/notification-history.md, "Contract with 雷起動盤"): an exported, read-only provider that hands out one
 * PNG, 768 × 768, through its icon address, and announces every change on that address.
 * <p>
 * The item is an ordinary shortcut, recognised by its tap intent's action and package
 * ({@link #isNotificationCount(Intent)}). The intent carries NO data: the history activity's filter
 * declares none, and an intent with a content:// address does not match it. The picture is written into the item's custom icon file
 * and the item is redrawn; until the provider answers (or while it is not installed) the last picture stays.
 */
public final class NotificationCountIcon {

    /** 白い熊 自由作業盤, which publishes the count. */
    public static final String PACKAGE = "shiroikuma.jiyusagyoban";
    /** The activity that opens the notification history; opening it sets the count back to zero. */
    public static final String ACTION_HISTORY = "shiroikuma.jiyusagyoban.action.NOTIFICATION_HISTORY";

    private static final String AUTHORITY = "shiroikuma.jiyusagyoban.notificationcount";
    /** The count address: one row with the columns count, text and updated. */
    public static final Uri COUNT_URI = Uri.parse("content://" + AUTHORITY + "/count");
    /** The picture address: openFileDescriptor(…, "r") gives one PNG for the current count. */
    public static final Uri ICON_URI = Uri.parse("content://" + AUTHORITY + "/icon");

    private static final Handler sMainHandler = new Handler(Looper.getMainLooper());
    /** One fetch at a time: the provider announces both of its addresses for one change. */
    private static final Executor sFetcher = Executors.newSingleThreadExecutor();

    private NotificationCountIcon() {
    }

    /** The tap intent of the item: open the history in 自由作業盤. */
    public static Intent createTapIntent() {
        Intent intent = new Intent(ACTION_HISTORY);
        intent.setPackage(PACKAGE);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    /** True if the shortcut's intent is the notification-count item's. */
    public static boolean isNotificationCount(Intent intent) {
        return intent != null && ACTION_HISTORY.equals(intent.getAction()) && PACKAGE.equals(intent.getPackage());
    }

    /**
     * Redraws every notification-count item of the engine's loaded pages. Called when the provider
     * announces a change, and when the desktop comes back to the screen.
     */
    public static void refreshAll(Context context, LightningEngine engine) {
        if (engine == null) return;
        ArrayList<Page> pages = engine.getPageManager().getLoadedPages();
        if (pages == null) return;
        for (Page page : pages) {
            for (Item item : page.items) {
                if (item instanceof Shortcut && isNotificationCount(((Shortcut) item).getIntent())) {
                    Shortcut shortcut = (Shortcut) item;
                    if (shortcut.getIntent().getData() != null) {
                        // an item made by 14.4.0+000 carried the count address as data, which the
                        // history activity's filter rejects: give it the proper intent
                        shortcut.setIntent(createTapIntent());
                        page.setModified();
                    }
                    if (!shortcut.getShortcutConfig().iconVisibility) {
                        showPictureOnly(context, page, shortcut);
                    }
                    refresh(context, page, shortcut);
                }
            }
        }
    }

    /**
     * Gives the item a configuration of its own that shows the picture and no label. A desktop whose
     * icons are text only (labels shown, pictures hidden — 白い熊's kanji desktop) would otherwise hide
     * the very thing this item is. The picture is sized like one character of the neighbouring labels.
     */
    public static void showPictureOnly(Context context, Page page, Shortcut shortcut) {
        float labelPx = page.config.defaultShortcutConfig.labelFontSize
                * context.getResources().getDisplayMetrics().scaledDensity;
        ShortcutConfig sc = shortcut.modifyShortcutConfig();
        sc.iconVisibility = true;
        sc.labelVisibility = false;
        int std = Utils.getStandardIconSize();
        if (std > 0 && labelPx > std) {
            sc.iconScale = labelPx / std;
        }
        page.notifyItemChanged(shortcut); // rebuilds the item's view with the new configuration
    }

    /**
     * Fetches the picture for the current count and redraws the item. Runs off the main thread; the item
     * keeps its last picture if the provider is missing or does not answer.
     */
    public static void refresh(Context context, final Page page, final Shortcut shortcut) {
        final Context app = context.getApplicationContext();
        final File target = shortcut.getCustomIconFile();
        sFetcher.execute(new Runnable() {
            @Override
            public void run() {
                final boolean fetched = fetchPicture(app, target);
                if (fetched) {
                    sMainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            shortcut.recreateSharedAsyncGraphicsDrawable();
                            page.notifyItemChanged(shortcut);
                        }
                    });
                }
            }
        });
    }

    /**
     * Reads the picture into a file of its own beside the target, checks that it is a whole picture, and
     * only then puts it in the target's place. The target is never deleted and never written in place: a
     * missing or half-written file is drawn as the stock placeholder icon (seen for some seconds in
     * 14.4.0+000/+001, where two fetches at once shared one temporary file).
     */
    private static boolean fetchPicture(Context context, File target) {
        File dir = target.getParentFile();
        dir.mkdirs();
        File tmp = null;
        try {
            tmp = File.createTempFile("count", ".tmp", dir);
            try (ParcelFileDescriptor pfd = context.getContentResolver().openFileDescriptor(ICON_URI, "r")) {
                if (pfd == null) return false;
                try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd);
                     OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        out.write(buffer, 0, n);
                    }
                }
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(tmp.getAbsolutePath(), o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return false;
            return tmp.renameTo(target);
        } catch (Exception e) {
            // not installed, not yet started, or unreadable: keep the last picture
            return false;
        } finally {
            if (tmp != null && tmp.exists()) tmp.delete();
        }
    }
}
