package shiroikuma.raikidoban;

import android.content.Context;
import android.graphics.Rect;
import android.widget.HorizontalScrollView;

import androidx.annotation.NonNull;

/**
 * A line that scrolls sideways, clipped at its own edge, so that nothing of it ever runs over what stands
 * beside it, whatever the views around it do (black-yellow-theme skill, “Filters”, the filter row).
 */
public final class SideScroll extends HorizontalScrollView {

    public SideScroll(@NonNull Context c) {
        super(c);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        setClipBounds(new Rect(0, 0, w, h));
    }
}
