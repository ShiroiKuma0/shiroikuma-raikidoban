package shiroikuma.raikidoban;

import android.graphics.Typeface;

import androidx.annotation.NonNull;

import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;

/** The font of the dialogs, as the UI page sets it. */
public final class RkFonts {
    private RkFonts() {
    }

    @NonNull
    public static Typeface dialog(boolean bold) {
        return UiTheme.typeface(UiSlot.DIALOG_TEXT, bold ? Typeface.BOLD : Typeface.NORMAL);
    }
}
