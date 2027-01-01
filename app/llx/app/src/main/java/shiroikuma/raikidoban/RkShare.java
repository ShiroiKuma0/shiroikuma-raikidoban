package shiroikuma.raikidoban;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;

import java.io.File;

import shiroikuma.raikidoban.share.SharePanel;
import shiroikuma.raikidoban.share.ShareTargets;

/** The one way anything is shared from the app: our own dialog ({@link SharePanel}), never the system's sheet. */
public final class RkShare {

    private RkShare() {
    }

    /** @param send an ACTION_SEND, not wrapped into a chooser */
    public static void start(@NonNull Activity a, @NonNull Intent send) {
        Uri file = send.getParcelableExtra(Intent.EXTRA_STREAM);
        if (file != null && "file".equals(file.getScheme())) {
            // another app may not be handed a path
            send.putExtra(Intent.EXTRA_STREAM, ShareTargets.uri(a, new File(file.getPath())).get(0));
        }
        SharePanel.show(a, send);
    }
}
