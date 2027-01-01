package shiroikuma.raikidoban;

import android.util.Log;

/** Error lines only: the phone drops every lower level. */
public final class LOG {
    private LOG() {
    }

    public static void e(Throwable t) {
        Log.e("raikidoban", String.valueOf(t.getMessage()), t);
    }
}
