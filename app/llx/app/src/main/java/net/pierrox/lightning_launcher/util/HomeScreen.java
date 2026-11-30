package net.pierrox.lightning_launcher.util;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import net.pierrox.lightning_launcher.activities.Dashboard;

/**
 * 白い熊: the one way to bring the home screen forward from another screen of ours, or to start it
 * again before the process exits — the HOME intent, exactly as the Home key sends it.
 *
 * <p>Never {@code startActivity(new Intent(context, Dashboard.class))} for that. The desktop lives in
 * the system's home task, which a start by class name cannot reach: the system builds a SECOND
 * Dashboard in an ordinary task instead. Started from a screen that is the root of a task of its own
 * (Backup/restore or the desktop manager opened from a desktop shortcut), that second desktop lands
 * inside that screen's task and keeps it alive — rooted at the screen, showing a desktop. Every later
 * launch of the screen then matches that task and only brings it to the front, so the shortcut seems
 * to do nothing until the system happens to drop the task (白い熊, 2026-11-30; read off
 * {@code dumpsys activity activities}).
 *
 * <p>Intents that merely NAME Dashboard as data — a shortcut's or a gesture's "go to desktop", "run
 * script", … — are fine: the launcher runs those in-process and never starts them.
 */
public final class HomeScreen {

    private HomeScreen() {
    }

    /** True when the Home key leads to us. */
    public static boolean isDefaultHome(Context context) {
        ResolveInfo ri = context.getPackageManager().resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && context.getPackageName().equals(ri.activityInfo.packageName);
    }

    /**
     * Brings the real home screen forward.
     *
     * @return false when we are not the home app (nothing was started): there is no home task of ours
     */
    public static boolean go(Context context) {
        if (!isDefaultHome(context)) {
            return false;
        }
        try {
            context.startActivity(homeIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * {@link #go}, and when we are not the home app the desktop as an ordinary task — the only form
     * it has then. For restarts and for "show the desktop now".
     */
    public static void goOrStart(Context context) {
        if (go(context)) {
            return;
        }
        try {
            context.startActivity(new Intent(context, Dashboard.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            // nothing to show the desktop with
        }
    }

    private static Intent homeIntent() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }
}
