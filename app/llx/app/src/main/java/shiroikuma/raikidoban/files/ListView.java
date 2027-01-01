package shiroikuma.raikidoban.files;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;

/**
 * The list of the file dialog: its entries in five looks, the thin lines between them and the scroll
 * grip (ported from 白い熊 書類管理, {@code SkFileDialogList.kt}). The measures are 白い熊's (“make it
 * tight”) and the same in every sister app; none is made larger without asking.
 */
final class ListView {

    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private ListView() {
    }

    interface Host {
        /** Whether the entry is what is chosen here: full yellow; else it stands back. */
        boolean isBright(@NonNull FileEntry e);

        boolean isTappable(@NonNull FileEntry e);

        void onDirectory(@NonNull File dir);

        void onFile(@NonNull FileEntry e);
    }

    static boolean isTiles(@NonNull String look) {
        return "tiles".equals(look) || "large".equals(look);
    }

    /** As many entries side by side as the box holds. */
    static int columns(@NonNull String look, float widthDp) {
        int least = "columns".equals(look) ? 300 : "tiles".equals(look) ? 104 : "large".equals(look) ? 168 : 0;
        return least == 0 ? 1 : Math.max(1, (int) (widthDp / least));
    }

    // ---- the entries -----------------------------------------------------------------------------

    @SuppressLint("NotifyDataSetChanged")
    static final class Adapter extends RecyclerView.Adapter<Holder> {
        private static final int ROW = 0;
        private static final int COMPACT = 1;
        private static final int TILE = 2;
        private static final int LARGE = 3;
        private static final int HEADING = 4;
        private static final Object MARK = new Object();

        private final Host host;
        private List<SearchSession.Item> items = Collections.emptyList();
        private String look = "columns";
        private boolean wide;
        @Nullable
        private File marked;

        Adapter(@NonNull Host host) {
            this.host = host;
        }

        void submit(@NonNull List<SearchSession.Item> items) {
            this.items = items;
            notifyDataSetChanged();
        }

        void setLook(@NonNull String look, boolean wide) {
            if (this.look.equals(look) && this.wide == wide) return;
            this.look = look;
            this.wide = wide;
            notifyDataSetChanged();
        }

        void setMarked(@Nullable File file) {
            File before = marked;
            marked = file;
            for (int i = 0; i < items.size(); i++) {
                FileEntry e = items.get(i).entry;
                if (e != null && (e.file.equals(before) || e.file.equals(file))) notifyItemChanged(i, MARK);
            }
        }

        boolean isHeading(int position) {
            return position >= 0 && position < items.size() && items.get(position).entry == null;
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public int getItemViewType(int position) {
            if (isHeading(position)) return HEADING;
            switch (look) {
                case "compact":
                    return COMPACT;
                case "tiles":
                    return TILE;
                case "large":
                    return LARGE;
                default:
                    return ROW;
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            Context c = parent.getContext();
            switch (type) {
                case COMPACT:
                case HEADING:
                    return line(c, type == HEADING);
                case TILE:
                case LARGE:
                    return tile(c, type == LARGE);
                default:
                    return row(c);
            }
        }

        // The place of an entry with the entry in it: as high as the highest of its line, which the grid
        // sees to. The mark and the touch cover the entry, the thin line stands under the whole place.
        private static Holder holder(LinearLayout inner, int side, int above, float markDp, TextView name, ImageView icon,
                                     @Nullable TextView info, @Nullable ImageView picture) {
            FrameLayout place = new FrameLayout(inner.getContext());
            place.setLayoutParams(new RecyclerView.LayoutParams(MATCH, WRAP));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(MATCH, MATCH);
            lp.setMargins(side, above, side, above);
            place.addView(inner, lp);
            return new Holder(place, inner, markDp, name, icon, info, picture);
        }

        private static Holder row(Context c) {
            ImageView icon = new ImageView(c);
            TextView name = text(c, 16, 19, 2);
            TextView info = text(c, 13, 15, 1);
            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(name);
            texts.addView(info);
            LinearLayout inner = new LinearLayout(c);
            inner.setGravity(Gravity.CENTER_VERTICAL);
            inner.setMinimumHeight(Look.dp(c, 40));
            inner.setPadding(Look.dp(c, 10), Look.dp(c, 3), Look.dp(c, 10), Look.dp(c, 3));
            inner.addView(icon, new LinearLayout.LayoutParams(Look.dp(c, 24), Look.dp(c, 24)));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, WRAP, 1f);
            tl.setMarginStart(Look.dp(c, 12));
            inner.addView(texts, tl);
            return holder(inner, Look.dp(c, 4), 0, 3, name, icon, info, null);
        }

        // One line; also the heading of a group, which is a little higher and bold.
        private static Holder line(Context c, boolean heading) {
            ImageView icon = new ImageView(c);
            TextView name = heading ? text(c, 15, 19, 2) : text(c, 14, 17, 1);
            if (!heading) {
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            }
            TextView info = text(c, 12, 16, 1);
            LinearLayout inner = new LinearLayout(c);
            inner.setGravity(Gravity.CENTER_VERTICAL);
            inner.setMinimumHeight(Look.dp(c, heading ? 32 : 19));
            int side = Look.dp(c, heading ? 10 : 8);
            int above = Look.dp(c, heading ? 4 : 1);
            inner.setPadding(side, above, side, above);
            int size = Look.dp(c, heading ? 20 : 16);
            inner.addView(icon, new LinearLayout.LayoutParams(size, size));
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, WRAP, 1f);
            nl.setMarginStart(Look.dp(c, 8));
            inner.addView(name, nl);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(WRAP, WRAP);
            il.setMarginStart(Look.dp(c, 10));
            inner.addView(info, il);
            return holder(inner, Look.dp(c, 4), 0, 2, name, icon, info, null);
        }

        private static Holder tile(Context c, final boolean large) {
            ImageView icon = new ImageView(c);
            ImageView picture = new ImageView(c);
            FrameLayout box = new FrameLayout(c) {
                @Override
                protected void onMeasure(int w, int h) {
                    int width = MeasureSpec.getSize(w);
                    int height = Math.round(large ? width * 3f / 4f : width * 4f / 5f);
                    super.onMeasure(w, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
                }
            };
            final float radius = 8 * c.getResources().getDisplayMetrics().density;
            box.setClipToOutline(true);
            box.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
                }
            });
            box.addView(icon, new FrameLayout.LayoutParams(MATCH, MATCH));
            box.addView(picture, new FrameLayout.LayoutParams(MATCH, MATCH));
            TextView name = text(c, 13, 15, 2);
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout inner = new LinearLayout(c);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(Look.dp(c, 4), Look.dp(c, 4), Look.dp(c, 4), Look.dp(c, 2));
            inner.addView(box, new LinearLayout.LayoutParams(MATCH, WRAP));
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(MATCH, WRAP);
            nl.topMargin = Look.dp(c, 1);
            inner.addView(name, nl);
            TextView info = null;
            if (large) {
                info = text(c, 12, 14, 1);
                info.setGravity(Gravity.CENTER_HORIZONTAL);
                inner.addView(info, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            return holder(inner, Look.dp(c, 1), Look.dp(c, 1), 3, name, icon, info, picture);
        }

        private static TextView text(Context c, int sizeSp, float lineSp, int lines) {
            TextView t = RkViews.text(c, "", sizeSp, RkUi.i(RkUi.C_DLG_TEXT), false);
            t.setIncludeFontPadding(false);
            // another script in the name does not make the line higher
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) t.setFallbackLineSpacing(false);
            t.setMaxLines(lines);
            t.setEllipsize(TextUtils.TruncateAt.END);
            TextViewCompat.setLineHeight(t, Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, lineSp,
                    c.getResources().getDisplayMetrics())));
            return t;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            onBindViewHolder(h, position, Collections.emptyList());
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position, @NonNull List<Object> payloads) {
            SearchSession.Item item = items.get(position);
            final FileEntry e = item.entry;
            if (e == null) {
                heading(h, item);
                return;
            }
            boolean isMarked = e.file.equals(marked);
            h.inner.setForeground(touch(h.inner, h.markDp, isMarked));
            h.inner.setSelected(isMarked);
            if (!payloads.isEmpty()) return;
            boolean bright = host.isBright(e);
            int ink = RkUi.i(bright ? RkUi.C_DLG_TEXT : RkUi.C_FD_STAND_BACK);
            h.name.setText(e.name);
            h.name.setTextColor(ink);
            h.icon.setImageResource(e.icon());
            Look.tint(h.icon, e.dir ? RkUi.i(RkUi.C_FD_DIRECTORY) : ink);
            if (h.info != null) {
                String s = describe(h.inner.getContext(), e, h.getItemViewType());
                h.info.setText(s);
                h.info.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
                h.info.setTextColor(RkUi.i(RkUi.C_DLG_TEXT2));
            }
            if (h.picture != null) picture(h, e, bright);
            if (host.isTappable(e)) {
                h.inner.setOnClickListener(v -> {
                    if (e.dir) host.onDirectory(e.file);
                    else host.onFile(e);
                });
            } else {
                h.inner.setOnClickListener(null);
                h.inner.setClickable(false);
            }
        }

        private void heading(Holder h, final SearchSession.Item item) {
            h.icon.setImageResource(directoryIcon());
            Look.tint(h.icon, RkUi.i(RkUi.C_FD_DIRECTORY));
            SpannableStringBuilder s = new SpannableStringBuilder(item.label);
            s.setSpan(new StyleSpan(Typeface.BOLD), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int at = s.length();
            s.append("  ").append(String.valueOf(item.count));
            s.setSpan(new ForegroundColorSpan(RkUi.i(RkUi.C_DLG_TEXT2)), at, s.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            h.name.setText(s);
            h.name.setTextColor(RkUi.i(RkUi.C_DLG_TEXT));
            h.info.setVisibility(View.GONE);
            h.inner.setForeground(touch(h.inner, h.markDp, false));
            h.inner.setSelected(false);
            h.inner.setOnClickListener(v -> host.onDirectory(item.directory));
        }

        private static int directoryIcon() {
            return FileEntry.kindIcon(FileEntry.Kind.DIRECTORIES);
        }

        private String describe(Context app, FileEntry e, int type) {
            String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date(e.modified));
            String size = e.dir ? null : Formatter.formatFileSize(app, e.size);
            if (type == COMPACT && !wide) return size == null ? "" : size;
            if (type == LARGE) return size == null ? stamp : size;
            return size == null ? stamp : stamp + " · " + size;
        }

        // A picture or video as it looks, a package by its icon, all else the icon of its kind.
        private static void picture(Holder h, FileEntry e, boolean bright) {
            // an icon is drawn with a margin inside its square: it is enlarged by just that margin
            float scale = e.dir ? 1.5f : 1.2f;
            h.icon.setScaleX(scale);
            h.icon.setScaleY(scale);
            h.icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            h.icon.setVisibility(View.VISIBLE);
            h.picture.setAlpha(bright ? 1f : 0.45f);
            Thumbs.clear(h.picture);
            if (e.hasPicture()) {
                Thumbs.load(h.picture, h.icon, e, Look.dp(h.inner.getContext(), h.getItemViewType() == LARGE ? 220 : 140));
            }
        }

        // The touch feedback, and over it the frame of the marked file.
        private static Drawable touch(View v, float markDp, boolean marked) {
            Context c = v.getContext();
            int mark = RkUi.i(RkUi.C_FD_MARK);
            GradientDrawable mask = new GradientDrawable();
            mask.setCornerRadius(Look.dp(c, 12));
            mask.setColor(Color.WHITE);
            RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf((mark & 0x00FFFFFF) | 0x4D000000), null, mask);
            if (!marked) return ripple;
            return new LayerDrawable(new Drawable[]{ripple, Look.box(c, Color.TRANSPARENT, mark, markDp, 12)});
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final LinearLayout inner;
        final float markDp;
        final TextView name;
        final ImageView icon;
        @Nullable
        final TextView info;
        @Nullable
        final ImageView picture;

        Holder(View place, LinearLayout inner, float markDp, TextView name, ImageView icon, @Nullable TextView info,
               @Nullable ImageView picture) {
            super(place);
            this.inner = inner;
            this.markDp = markDp;
            this.name = name;
            this.icon = icon;
            this.info = info;
            this.picture = picture;
        }
    }

    // ---- the thin lines --------------------------------------------------------------------------

    /** The thin line under each entry and between two columns; the tiles have none. */
    static final class Lines extends RecyclerView.ItemDecoration {
        private final Paint paint = new Paint();
        private final Adapter adapter;

        Lines(@NonNull Adapter adapter) {
            this.adapter = adapter;
        }

        @Override
        public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView list, @NonNull RecyclerView.State state) {
            boolean lines = !isTiles(adapter.look);
            int columns = ((GridLayoutManager) list.getLayoutManager()).getSpanCount();
            float thick = Math.max(1f, list.getResources().getDisplayMetrics().density);
            paint.setColor(RkUi.i(RkUi.C_FD_ROW_LINE));
            for (int i = 0; i < list.getChildCount(); i++) {
                View v = list.getChildAt(i);
                if (!lines && !adapter.isHeading(list.getChildAdapterPosition(v))) continue;
                float top = v.getTop() + v.getTranslationY();
                float bottom = v.getBottom() + v.getTranslationY();
                canvas.drawRect(v.getLeft(), bottom - thick, v.getRight(), bottom, paint);
                GridLayoutManager.LayoutParams p = (GridLayoutManager.LayoutParams) v.getLayoutParams();
                if (p.getSpanIndex() + p.getSpanSize() < columns) {
                    canvas.drawRect(v.getRight() - thick, top, v.getRight(), bottom, paint);
                }
            }
        }
    }

    // ---- the grip --------------------------------------------------------------------------------

    /**
     * The scroll grip over the right edge: a grip on a thin line. Only the grip is dragged, every other
     * touch goes through to the list. Nothing is drawn where everything fits.
     */
    @SuppressLint("ViewConstructor")
    static final class Grip extends View {
        private final RecyclerView list;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final float density;
        private boolean shown;
        private float gripHeight;
        private float gripTop;
        private boolean down;
        private boolean held;
        private float downY;
        private float heldAt;
        private float heldPart;

        Grip(@NonNull Context c, @NonNull RecyclerView list) {
            super(c);
            this.list = list;
            density = c.getResources().getDisplayMetrics().density;
            list.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                    invalidate();
                }
            });
            list.addOnLayoutChangeListener((v, a, b, d, e, f, g, h, i) -> invalidate());
        }

        private float px(float dp) {
            return dp * density;
        }

        private void measureGrip() {
            int more = list.computeVerticalScrollRange() - list.computeVerticalScrollExtent();
            shown = held || (more > 0 && (list.canScrollVertically(1) || list.canScrollVertically(-1)));
            gripHeight = Math.min(px(72), getHeight() / 3f);
            float part = held ? heldPart : more <= 0 ? 0 : !list.canScrollVertically(1) ? 1
                    : Math.max(0, Math.min(1, list.computeVerticalScrollOffset() / (float) more));
            gripTop = part * (getHeight() - gripHeight);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            measureGrip();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setSystemGestureExclusionRects(shown ? Collections.singletonList(new Rect((int) (getWidth() - px(20)),
                        (int) (gripTop - px(10)), getWidth(), (int) (gripTop + gripHeight + px(10)))) : new ArrayList<Rect>());
            }
            if (!shown) return;
            float right = getWidth() - px(2);
            float middle = right - px(3);
            paint.setColor(RkUi.i(RkUi.C_MENU_DIVIDER));
            canvas.drawRect(middle - px(0.625f), 0, middle + px(0.625f), getHeight(), paint);
            float wide = px(held ? 8 : 6);
            paint.setColor(RkUi.i(RkUi.C_FD_GRIP));
            box.set(right - wide, gripTop, right, gripTop + gripHeight);
            canvas.drawRoundRect(box, wide / 2, wide / 2, paint);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    measureGrip();
                    if (!shown || ev.getX() < getWidth() - px(20) || ev.getY() < gripTop - px(10)
                            || ev.getY() > gripTop + gripHeight + px(10)) return false;
                    down = true;
                    downY = ev.getY();
                    getParent().requestDisallowInterceptTouchEvent(true);
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!down) return false;
                    if (!held) {
                        if (Math.abs(ev.getY() - downY) < px(4)) return true;
                        measureGrip();
                        // from here on, so that the grip does not jump
                        heldAt = ev.getY() - gripTop;
                        held = true;
                    }
                    heldPart = Math.max(0, Math.min(1, (ev.getY() - heldAt) / Math.max(1f, getHeight() - gripHeight)));
                    scrollTo(heldPart);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    down = false;
                    held = false;
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }

        private void scrollTo(float part) {
            GridLayoutManager m = (GridLayoutManager) list.getLayoutManager();
            int total = list.getAdapter() == null ? 0 : list.getAdapter().getItemCount();
            int more = total - Math.max(0, m.findLastVisibleItemPosition() - m.findFirstVisibleItemPosition());
            if (more <= 0) return;
            list.stopScroll();
            if (part >= 1f) list.scrollToPosition(total - 1);
            else m.scrollToPositionWithOffset(Math.round(part * more), 0);
        }
    }
}
