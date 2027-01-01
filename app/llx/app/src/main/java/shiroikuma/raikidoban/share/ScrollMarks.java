package shiroikuma.raikidoban.share;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Collections;

import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;

/**
 * What lies over the pills of the share dialog: the list fades into the ground where more of it follows;
 * a grip on a thin line stands in the gap at the right; and left of Cancel floats how far one is, bare
 * digits with the ground coming up softly around them (no frame: a framed one looks like a pill to be
 * tapped). Only the grip takes a touch, everything else goes through to the list.
 */
@SuppressLint("ViewConstructor")
final class ScrollMarks extends View {

    private static final float FADE_TOP = 48;
    private static final float FADE_BOTTOM = 80;
    private static final float GRIP = 72;
    private static final float WIDE = 6;
    private static final float WIDE_HELD = 8;
    private static final float LINE = 1.25f;
    private static final float ASIDE = 4;      // from the frame
    private static final float TOUCH = 20;
    private static final float TOUCH_MORE = 10;
    private static final int HALO_STEPS = 12;

    /** The space above and below a row, in pixels: all rows are equally high. */
    private final int rowGap;
    private final RecyclerView list;
    private final View cancel;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fade = new Paint();
    private final Paint digits;
    private final RectF box = new RectF();
    private final float density;
    private final int slop;
    private boolean shown;
    private float grip;
    private float gripTop;
    private boolean down;
    private boolean held;
    private float downY;
    private float heldAt;
    private float heldPart;

    ScrollMarks(@NonNull Context c, @NonNull RecyclerView list, @NonNull View cancel, int rowGap) {
        super(c);
        this.list = list;
        this.cancel = cancel;
        this.rowGap = rowGap;
        density = c.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        TextView text = RkViews.text(c, "", 17, 0, true);
        digits = new Paint(text.getPaint());
        digits.setTextAlign(Paint.Align.RIGHT);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                invalidate();
            }
        });
        list.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> invalidate());
    }

    private float px(float dp) {
        return dp * density;
    }

    private GridLayoutManager grid() {
        return (GridLayoutManager) list.getLayoutManager();
    }

    /** Pixels of the list above what is shown of it, or below. */
    private float hidden(boolean above) {
        View first = list.getChildCount() == 0 ? null : list.getChildAt(0);
        int at = first == null ? -1 : list.getChildAdapterPosition(first);
        if (at < 0 || list.getAdapter() == null) return 0;
        int columns = grid().getSpanCount();
        float row = first.getHeight() + 2 * rowGap;
        float gone = at / columns * row - (first.getTop() - rowGap - list.getPaddingTop());
        if (above) return list.canScrollVertically(-1) ? Math.max(0, gone) : 0;
        int rows = (list.getAdapter().getItemCount() + columns - 1) / columns;
        float all = rows * row + list.getPaddingTop() + list.getPaddingBottom();
        return list.canScrollVertically(1) ? Math.max(0, all - list.getHeight() - gone) : 0;
    }

    private void measureGrip(float above, float below) {
        shown = held || above + below > 0;
        grip = Math.min(px(GRIP), getHeight() / 3f);
        float part = held ? heldPart : above + below <= 0 ? 0 : above / (above + below);
        gripTop = part * (track() - grip);
    }

    // It ends where the corners of the frame begin.
    private float track() {
        return getHeight() - px(4);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float above = hidden(true);
        float below = hidden(false);
        int ground = RkUi.i(RkUi.C_DLG_BG);
        if (above > 0) band(canvas, 0, px(FADE_TOP), alpha(ground, above / px(FADE_TOP)), alpha(ground, 0));
        if (below > 0) band(canvas, getHeight() - px(FADE_BOTTOM), getHeight(), alpha(ground, 0), alpha(ground, below / px(FADE_BOTTOM)));
        measureGrip(above, below);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setSystemGestureExclusionRects(shown ? Collections.singletonList(new Rect((int) (getWidth() - px(TOUCH)),
                    (int) (gripTop - px(TOUCH_MORE)), getWidth(), (int) (gripTop + grip + px(TOUCH_MORE))))
                    : Collections.<Rect>emptyList());
        }
        if (!shown) return;
        float middle = getWidth() - px(ASIDE + WIDE / 2);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(RkUi.i(RkUi.C_MENU_DIVIDER));
        canvas.drawRect(middle - px(LINE / 2), 0, middle + px(LINE / 2), track(), paint);
        float half = px(held ? WIDE_HELD : WIDE) / 2;
        paint.setColor(RkUi.i(RkUi.C_SH_GRIP));
        box.set(middle - half, gripTop, middle + half, gripTop + grip);
        canvas.drawRoundRect(box, half, half, paint);
        drawCount(canvas);
    }

    private void band(Canvas canvas, float from, float to, int first, int last) {
        fade.setShader(new LinearGradient(0, from, 0, to, first, last, Shader.TileMode.CLAMP));
        canvas.drawRect(0, from, getWidth(), to, fade);
    }

    private static int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | Math.round(255 * Math.max(0, Math.min(1, a))) << 24;
    }

    // “Add…”, the last pill, is not counted.
    private void drawCount(Canvas canvas) {
        int last = grid().findLastVisibleItemPosition();
        int all = list.getAdapter() == null ? 0 : list.getAdapter().getItemCount() - 1;
        if (last < 0 || all <= 0 || cancel.getWidth() == 0) return;
        String text = Math.min(last + 1, all) + "/" + all;
        float right = cancel.getLeft() - px(12);
        float middle = cancel.getTop();
        halo(canvas, right - digits.measureText(text), right, middle);
        digits.setColor(RkUi.i(RkUi.C_SH_COUNT));
        canvas.drawText(text, right, middle - (digits.ascent() + digits.descent()) / 2, digits);
    }

    // The ground behind the digits, whole beneath them and gone 14 dp further out: laid down in layers from
    // the outside in, because a blur is not drawn by every version of the system.
    private void halo(Canvas canvas, float left, float right, float middle) {
        int ground = RkUi.i(RkUi.C_SH_COUNT_GROUND);
        float half = px(10);
        float covered = 0;
        for (int i = 1; i <= HALO_STEPS; i++) {
            float t = i / (float) HALO_STEPS;
            float cover = t * t * (3 - 2 * t) * 0.97f;
            float out = px(3) + px(11) * (1 - t);
            paint.setColor(alpha(ground, (cover - covered) / (1 - covered)));
            covered = cover;
            box.set(left - out, middle - half - out, right + out, middle + half + out);
            canvas.drawRoundRect(box, half + out, half + out, paint);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                measureGrip(hidden(true), hidden(false));
                if (!shown || e.getX() < getWidth() - px(TOUCH) || e.getY() < gripTop - px(TOUCH_MORE)
                        || e.getY() > gripTop + grip + px(TOUCH_MORE)) return false;
                down = true;
                downY = e.getY();
                list.stopScroll();
                getParent().requestDisallowInterceptTouchEvent(true);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!down) return false;
                if (!held) {
                    if (Math.abs(e.getY() - downY) < slop) return true;
                    float above = hidden(true);
                    float below = hidden(false);
                    measureGrip(above, below);
                    heldPart = above + below <= 0 ? 0 : above / (above + below);
                    heldAt = e.getY() - gripTop; // from here on, so that the grip does not jump
                    held = true;
                }
                heldPart = Math.max(0, Math.min(1, (e.getY() - heldAt) / Math.max(1f, track() - grip)));
                float above = hidden(true);
                list.scrollBy(0, Math.round(heldPart * (above + hidden(false)) - above));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                down = false;
                held = false;
                invalidate();
                return true;
            default:
                return down;
        }
    }
}
