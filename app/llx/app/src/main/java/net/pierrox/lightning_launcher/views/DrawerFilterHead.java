package net.pierrox.lightning_launcher.views;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import net.pierrox.lightning_launcher.activities.UiSettingsActivity;
import net.pierrox.lightning_launcher.configuration.UiConfig;
import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher.data.Item;
import net.pierrox.lightning_launcher.data.Utils;
import net.pierrox.lightning_launcher.util.UiDialogStyler;
import net.pierrox.lightning_launcher.util.UiIcons;
import net.pierrox.lightning_launcher.util.UiPills;
import net.pierrox.lightning_launcher.util.UiSectionIndex;
import net.pierrox.lightning_launcher_extreme.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 白い熊: the head of the app drawer in the family's one filter look (the black-yellow skill, section
 * "Filters"). From the top:
 * <ol>
 * <li>the search field, always visible — inside it the count "found / total", a ✕ that clears every
 * filter (shown only while something is on) and the ⋮ of the drawer's other actions;</li>
 * <li>the share bar of the exclusive states (shown / hidden): a tap on a segment chooses that state,
 * a tap on the chosen one goes back to "All"; held, a segment names itself with its count;</li>
 * <li>the filter row: 族 (sister apps only), what is on as tokens — or the pinned filters as thin
 * chips while nothing is on — and the fold button with the number of things that are on;</li>
 * <li>the fold-under, in place: one line per group ("State", "Sort by"), in two sizes.</li>
 * </ol>
 * Filtering is live. A chip held and carried moves within its group or is pinned up into the row; held
 * and let go, it says what it does. Order, pins, open state and size live in the "llui" preferences,
 * so they travel in the export.
 */
public class DrawerFilterHead extends LinearLayout {

    /** What the drawer does when a filter is operated. */
    public interface Host {
        void onFilterState(int handling);

        void onFilterSister(boolean on);

        void onFilterSort(int mode);

        void onFilterClear();

        void onFilterMore(View anchor);
    }

    /** What the head shows; compared by {@link #signature()} so an unchanged model rebuilds nothing. */
    public static final class Model {
        public int found;
        public int total;
        public int visible;
        public int hidden;
        public int handling = Item.APP_DRAWER_HIDDEN_ALL;
        public boolean sister;
        public int sort = Utils.LAYOUT_MODE_BY_NAME;
        public int defaultSort = Utils.LAYOUT_MODE_BY_NAME;
        public int[] sorts = new int[0];

        String signature() {
            return found + "/" + total + "/" + visible + "/" + hidden + "/" + handling + "/" + sister + "/" + sort
                    + "/" + defaultSort + "/" + Arrays.toString(sorts);
        }
    }

    // --- the look's measures: roles of the UI page, section "Filters" (dp, and one percentage) ---
    public static final String SIZE_ON_FRAME = "flt_on_frame";
    public static final int DEFAULT_ON_FRAME = 3;
    public static final String SIZE_GLOW = "flt_glow";
    public static final int DEFAULT_GLOW = 4;
    public static final String SIZE_BAR = "flt_bar_height";
    public static final int DEFAULT_BAR = 4;
    public static final String SIZE_DIM = "flt_bar_dim";
    public static final int DEFAULT_DIM = 38;

    private static final String PREF_OPEN = "flt_drawer_open";
    private static final String PREF_ALL = "flt_drawer_all";
    private static final String PREF_PINS = "flt_drawer_pins";
    private static final String PREF_ORDER_STATE = "flt_drawer_order_state";
    private static final String PREF_ORDER_SORT = "flt_drawer_order_sort";
    private static final String NONE = "-";

    private static final String KEY_ALL = "state:all";
    private static final String KEY_VISIBLE = "state:visible";
    private static final String KEY_HIDDEN = "state:hidden";
    private static final String SORT_PREFIX = "sort:";
    private static final String GROUP_STATE = "state";
    private static final String GROUP_SORT = "sort";
    private static final String GROUP_ROW = "row";
    private static final String DEFAULT_PINS = KEY_VISIBLE + "," + KEY_HIDDEN;

    private static final float THIN = 1.25f;

    /** What a chip is: its filter, its group, and whether it stands in the row (pinned) or the fold-under. */
    private static final class ChipTag {
        final String key;
        final String group;
        final boolean inRow;

        ChipTag(String key, String group, boolean inRow) {
            this.key = key;
            this.group = group;
            this.inRow = inRow;
        }
    }

    private final Host mHost;
    private Model mModel = new Model();
    private String mSignature = "";

    private final EditTextIme mSearch;
    private final View mTextClear;
    private final TextView mCount;
    private final View mClearAll;
    private final ShareBar mBar;
    private final TextView mSister;
    private final HorizontalScrollView mRowScroll;
    private final LinearLayout mRow;
    private final FrameLayout mFold;
    private final LinearLayout mPanel;

    private boolean mOpen;
    private boolean mAllSize;

    // one drag at a time
    private boolean mDragActive;
    private boolean mDragMoved;
    private boolean mDragStartSet;
    private float mDragStartX, mDragStartY;
    private View mDragOrigin;
    private String mPendingPin;
    private String mPendingUnpin;
    private boolean mRowShowsPins;
    private ViewGroup mStateBox;
    private ViewGroup mSortBox;

    public DrawerFilterHead(Context context, Host host) {
        super(context);
        mHost = host;
        setOrientation(VERTICAL);
        // takes the focus at start, so that the search field does not raise the keyboard by itself
        setFocusable(true);
        setFocusableInTouchMode(true);
        setPadding(dp(8), dp(6), dp(8), dp(4));

        mOpen = "1".equals(UiConfig.get().getString(PREF_OPEN));
        mAllSize = "1".equals(UiConfig.get().getString(PREF_ALL));

        int base = UiTheme.color(UiSlot.FILTER_BASE);
        int text = UiTheme.color(UiSlot.FILTER_TEXT);
        int note = UiTheme.color(UiSlot.NOTE);

        // 1. the search field
        LinearLayout field = new LinearLayout(context);
        field.setOrientation(HORIZONTAL);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(UiPills.background(context, base, 2f, 24f, 0));
        field.setPadding(dp(12), dp(1), dp(6), dp(1));

        ImageView glass = new ImageView(context);
        glass.setImageDrawable(UiIcons.drawable(context, UiIcons.Icon.SEARCH, base, 18f));
        field.addView(glass, new LayoutParams(dp(18), dp(18)));

        mSearch = new EditTextIme(context, null);
        mSearch.setBackground(null);
        mSearch.setSingleLine(true);
        mSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        mSearch.setImeOptions(EditorInfo.IME_ACTION_GO);
        mSearch.setTextSize(16);
        mSearch.setTextColor(text);
        mSearch.setHintTextColor(note);
        mSearch.setTypeface(UiTheme.typeface(UiSlot.FILTER_TEXT, Typeface.NORMAL));
        mSearch.setPadding(dp(8), dp(7), dp(4), dp(7));
        mSearch.setTag(R.id.llui_styled, Boolean.TRUE);
        field.addView(mSearch, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // the field's own ✕: empties the text only
        mTextClear = iconButton(UiIcons.Icon.CLOSE, note, 12f, 26);
        mTextClear.setVisibility(GONE);
        mTextClear.setOnClickListener(v -> mSearch.setText(""));
        field.addView(mTextClear);

        mCount = new TextView(context);
        mCount.setTextSize(14);
        mCount.setSingleLine(true);
        mCount.setPadding(dp(6), 0, dp(4), 0);
        field.addView(mCount);

        // the ✕ beside the count: clears every filter; shown only while something is on
        mClearAll = iconButton(UiIcons.Icon.CLOSE, base, 14f, 30);
        mClearAll.setVisibility(GONE);
        mClearAll.setOnClickListener(v -> mHost.onFilterClear());
        field.addView(mClearAll);

        final TextView more = new TextView(context);
        more.setText("\u22EE");
        more.setTextSize(18);
        more.setTypeface(Typeface.DEFAULT_BOLD);
        more.setTextColor(base);
        more.setGravity(Gravity.CENTER);
        more.setBackground(UiPills.background(context, base, THIN, 17f, 0));
        more.setOnClickListener(v -> mHost.onFilterMore(more));
        LayoutParams mlp = new LayoutParams(dp(34), dp(34));
        mlp.leftMargin = dp(4);
        field.addView(more, mlp);
        addView(field, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                mTextClear.setVisibility(s.length() > 0 ? VISIBLE : GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // 2. the share bar
        mBar = new ShareBar(context);
        addView(mBar, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(22)));

        // 3. the filter row
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        mSister = new TextView(context);
        mSister.setText("\u65CF"); // 族 — not translated
        mSister.setTextSize(17);
        mSister.setGravity(Gravity.CENTER);
        mSister.setTextColor(base);
        mSister.setOnClickListener(v -> mHost.onFilterSister(!mModel.sister));
        mSister.setOnLongClickListener(v -> {
            explain(getContext().getString(R.string.flt_sister), getContext().getString(R.string.flt_desc_sister));
            return true;
        });
        row.addView(mSister, new LayoutParams(dp(40), dp(40)));

        mRowScroll = new HorizontalScrollView(context);
        mRowScroll.setHorizontalScrollBarEnabled(false);
        mRowScroll.setFillViewport(true);
        mRow = new LinearLayout(context);
        mRow.setOrientation(HORIZONTAL);
        mRow.setGravity(Gravity.CENTER_VERTICAL);
        mRowScroll.addView(mRow, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LayoutParams rlp = new LayoutParams(0, dp(40), 1f);
        rlp.leftMargin = dp(4);
        rlp.rightMargin = dp(4);
        row.addView(mRowScroll, rlp);
        dragTarget(mRowScroll, mRow, GROUP_ROW);

        mFold = new FrameLayout(context);
        mFold.setOnClickListener(v -> {
            mOpen = !mOpen;
            UiConfig.get().setString(PREF_OPEN, mOpen ? "1" : null);
            rebuild();
        });
        mFold.setOnLongClickListener(v -> {
            explain(getContext().getString(R.string.flt_fold), getContext().getString(R.string.flt_desc_fold));
            return true;
        });
        row.addView(mFold, new LayoutParams(dp(44), dp(40)));
        addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4. the fold-under
        mPanel = new LinearLayout(context);
        mPanel.setOrientation(VERTICAL);
        LayoutParams plp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(2);
        plp.bottomMargin = dp(2);
        addView(mPanel, plp);

        rebuild();
    }

    public EditTextIme getSearchField() {
        return mSearch;
    }

    /** Shows {@code model}; nothing is rebuilt when it says what the head already shows. */
    public void update(Model model) {
        String signature = model.signature();
        if (signature.equals(mSignature)) {
            return;
        }
        mSignature = signature;
        mModel = model;
        rebuild();
    }

    /** "Reset filter order" of the UI page's Maintenance: the default order and the default pins. */
    public static void resetOrder() {
        UiConfig.get().setString(PREF_PINS, null);
        UiConfig.get().setString(PREF_ORDER_STATE, null);
        UiConfig.get().setString(PREF_ORDER_SORT, null);
    }

    // ---------------------------------------------------------------------------------------------

    private int onCount() {
        return (mModel.handling != Item.APP_DRAWER_HIDDEN_ALL ? 1 : 0) + (mModel.sister ? 1 : 0)
                + (mModel.sort != mModel.defaultSort ? 1 : 0);
    }

    private void rebuild() {
        Context context = getContext();
        int base = UiTheme.color(UiSlot.FILTER_BASE);
        int note = UiTheme.color(UiSlot.NOTE);
        int on = onCount();

        // the count: found bold, total dim
        SpannableStringBuilder count = new SpannableStringBuilder();
        String found = String.valueOf(mModel.found);
        count.append(found);
        count.setSpan(new StyleSpan(Typeface.BOLD), 0, found.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        count.setSpan(new ForegroundColorSpan(UiTheme.color(UiSlot.FILTER_TEXT)), 0, found.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int from = count.length();
        count.append(" / ").append(String.valueOf(mModel.total));
        count.setSpan(new ForegroundColorSpan(note), from, count.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        mCount.setText(count);
        mClearAll.setVisibility(on > 0 ? VISIBLE : GONE);

        // the share bar
        int chosen = mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_VISIBLE ? 0
                : mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_HIDDEN ? 1 : -1;
        mBar.set(new int[]{mModel.visible, mModel.hidden},
                new int[]{UiTheme.color(UiSlot.FILTER_VISIBLE), UiTheme.color(UiSlot.FILTER_HIDDEN)}, chosen);

        // 族
        mSister.setBackground(new PillDrawable(base, mModel.sister ? onFrame() : THIN, mModel.sister ? glow() : 0, glow()));
        mSister.setTypeface(Typeface.DEFAULT, mModel.sister ? Typeface.BOLD : Typeface.NORMAL);
        if (mModel.sister) {
            mSister.setShadowLayer(dpf(glow()), 0, 0, base);
        } else {
            mSister.setShadowLayer(0, 0, 0, 0);
        }

        // the row: what is on as tokens; the pinned filters while nothing is on
        mRow.removeAllViews();
        mRowShowsPins = false;
        if (mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_VISIBLE || mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_HIDDEN) {
            boolean visible = mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_VISIBLE;
            TextView token = chip(visible ? KEY_VISIBLE : KEY_HIDDEN, null, true, true);
            token.setOnClickListener(v -> mHost.onFilterState(Item.APP_DRAWER_HIDDEN_ALL));
            mRow.addView(token);
        }
        if (mModel.sort != mModel.defaultSort) {
            TextView token = chip(SORT_PREFIX + mModel.sort, null, true, true);
            token.setOnClickListener(v -> mHost.onFilterSort(mModel.defaultSort));
            mRow.addView(token);
        }
        if (mRow.getChildCount() == 0) {
            mRowShowsPins = true;
            for (String key : pins()) {
                if (!exists(key)) continue;
                TextView pinned = chip(key, null, false, false);
                pinned.setTag(new ChipTag(key, GROUP_ROW, true));
                pinned.setOnClickListener(v -> switchOn(key));
                pinned.setOnLongClickListener(mLift);
                mRow.addView(pinned);
            }
            if (mRow.getChildCount() == 0) {
                TextView none = new TextView(context);
                none.setText(R.string.flt_none);
                none.setTextSize(12);
                none.setTextColor(note);
                none.setPadding(dp(6), 0, dp(6), 0);
                mRow.addView(none);
            }
        }

        // the fold button: chevron, 3 dp frame while unfolded, the badge with the number of things on
        mFold.removeAllViews();
        ImageView ring = new ImageView(context);
        ring.setBackground(new PillDrawable(base, mOpen ? onFrame() : THIN, 0, glow()));
        ring.setScaleType(ImageView.ScaleType.CENTER);
        ring.setImageDrawable(UiIcons.drawable(context, mOpen ? UiIcons.Icon.UP : UiIcons.Icon.DOWN, base, 16f));
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(dp(40), dp(40));
        ringLp.gravity = Gravity.BOTTOM | Gravity.START;
        mFold.addView(ring, ringLp);
        if (on > 0) {
            TextView badge = new TextView(context);
            badge.setText(String.valueOf(on));
            badge.setTextSize(10);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setGravity(Gravity.CENTER);
            badge.setTextColor(UiTheme.color(UiSlot.FILTER_BG));
            badge.setBackground(new DotDrawable(UiTheme.color(UiSlot.FILTER_BADGE)));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(16), dp(16));
            blp.gravity = Gravity.TOP | Gravity.END;
            mFold.addView(badge, blp);
        }

        // the fold-under
        mPanel.removeAllViews();
        mStateBox = null;
        mSortBox = null;
        if (!mOpen) {
            mPanel.setVisibility(GONE);
            return;
        }
        mPanel.setVisibility(VISIBLE);
        mPanel.setBackground(UiPills.background(context, UiTheme.color(UiSlot.FILTER_PANEL_BORDER),
                UiTheme.borderWidthDp(UiSlot.FILTER_PANEL_BORDER), UiTheme.cornerRadiusDp(UiSlot.FILTER_PANEL_BORDER), 0));
        mPanel.setPadding(dp(10), dp(6), dp(10), dp(6));

        List<String> stateKeys = new ArrayList<>();
        stateKeys.add(KEY_ALL); // fixed: the first state
        stateKeys.addAll(ordered(PREF_ORDER_STATE, Arrays.asList(KEY_VISIBLE, KEY_HIDDEN)));
        mStateBox = groupLine(GROUP_STATE, UiIcons.Icon.GRID, R.string.flt_group_state, stateKeys);

        List<String> sortKeys = new ArrayList<>();
        for (int mode : mModel.sorts) {
            sortKeys.add(SORT_PREFIX + mode);
        }
        mSortBox = groupLine(GROUP_SORT, UiIcons.Icon.SORT, R.string.flt_group_sort, ordered(PREF_ORDER_SORT, sortKeys));

        // the foot: the size, one dim line of help, "Clear"
        LinearLayout foot = new LinearLayout(context);
        foot.setOrientation(HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        TextView size = footPill(mAllSize ? UiIcons.Icon.UP : UiIcons.Icon.DOWN, mAllSize ? R.string.flt_less : R.string.flt_state_all);
        size.setOnClickListener(v -> {
            mAllSize = !mAllSize;
            UiConfig.get().setString(PREF_ALL, mAllSize ? "1" : null);
            rebuild();
        });
        foot.addView(size);
        TextView help = new TextView(context);
        help.setText(R.string.flt_help);
        help.setTextSize(11);
        help.setTextColor(note);
        help.setPadding(dp(10), 0, dp(10), 0);
        foot.addView(help, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = footPill(UiIcons.Icon.CLOSE, R.string.flt_clear);
        clear.setOnClickListener(v -> mHost.onFilterClear());
        foot.addView(clear);
        LayoutParams flp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(4);
        mPanel.addView(foot, flp);
    }

    /** One group of the fold-under: its heading, then its chips — on one scrolling line, or wrapping. */
    private ViewGroup groupLine(String group, UiIcons.Icon icon, int nameRes, List<String> keys) {
        Context context = getContext();
        int base = UiTheme.color(UiSlot.FILTER_BASE);

        TextView heading = new TextView(context);
        heading.setText(nameRes);
        heading.setTextSize(13);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(base);
        heading.setSingleLine(true);
        heading.setCompoundDrawablesRelative(UiIcons.drawable(context, icon, base, 14f), null, null, null);
        heading.setCompoundDrawablePadding(dp(6));

        View chosen = null;
        final ViewGroup box;
        if (mAllSize) {
            mPanel.addView(heading, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box = new UiSectionIndex.Flow(context, dp(2));
            mPanel.addView(box, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dragTarget(box, box, group);
        } else {
            LinearLayout line = new LinearLayout(context);
            line.setOrientation(HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            heading.setMinWidth(dp(76));
            line.addView(heading, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            final HorizontalScrollView scroll = new HorizontalScrollView(context);
            scroll.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = new LinearLayout(context);
            chips.setOrientation(HORIZONTAL);
            scroll.addView(chips);
            line.addView(scroll, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mPanel.addView(line, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box = chips;
            dragTarget(scroll, box, group);
        }
        for (String key : keys) {
            boolean isOn = isOn(key);
            TextView chip = chip(key, GROUP_STATE.equals(group) ? countOf(key) : null, isOn, false);
            chip.setTag(new ChipTag(key, group, false));
            chip.setOnClickListener(v -> switchOn(key));
            if (KEY_ALL.equals(key)) {
                chip.setOnLongClickListener(v -> { // fixed in its place: it only says what it does
                    explainKey(key);
                    return true;
                });
            } else {
                chip.setOnLongClickListener(mLift);
            }
            box.addView(chip);
            if (isOn) chosen = chip;
        }
        // on opening, a line scrolls to its chosen chip
        if (!mAllSize && chosen != null && box.getParent() instanceof HorizontalScrollView) {
            final View target = chosen;
            final HorizontalScrollView scroll = (HorizontalScrollView) box.getParent();
            scroll.post(() -> scroll.scrollTo(Math.max(0, target.getLeft() - dp(8)), 0));
        }
        return box;
    }

    private boolean isOn(String key) {
        if (KEY_ALL.equals(key)) return mModel.handling == Item.APP_DRAWER_HIDDEN_ALL;
        if (KEY_VISIBLE.equals(key)) return mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_VISIBLE;
        if (KEY_HIDDEN.equals(key)) return mModel.handling == Item.APP_DRAWER_HIDDEN_ONLY_HIDDEN;
        return key.equals(SORT_PREFIX + mModel.sort);
    }

    private boolean exists(String key) {
        if (key.startsWith(SORT_PREFIX)) {
            for (int mode : mModel.sorts) {
                if (key.equals(SORT_PREFIX + mode)) return true;
            }
            return false;
        }
        return KEY_VISIBLE.equals(key) || KEY_HIDDEN.equals(key);
    }

    private String countOf(String key) {
        if (KEY_ALL.equals(key)) return String.valueOf(mModel.visible + mModel.hidden);
        if (KEY_VISIBLE.equals(key)) return String.valueOf(mModel.visible);
        return String.valueOf(mModel.hidden);
    }

    private void switchOn(String key) {
        if (KEY_ALL.equals(key)) {
            mHost.onFilterState(Item.APP_DRAWER_HIDDEN_ALL);
        } else if (KEY_VISIBLE.equals(key)) {
            mHost.onFilterState(Item.APP_DRAWER_HIDDEN_ONLY_VISIBLE);
        } else if (KEY_HIDDEN.equals(key)) {
            mHost.onFilterState(Item.APP_DRAWER_HIDDEN_ONLY_HIDDEN);
        } else if (key.startsWith(SORT_PREFIX)) {
            mHost.onFilterSort(Integer.parseInt(key.substring(SORT_PREFIX.length())));
        }
    }

    private int colorOf(String key) {
        if (KEY_VISIBLE.equals(key)) return UiTheme.color(UiSlot.FILTER_VISIBLE);
        if (KEY_HIDDEN.equals(key)) return UiTheme.color(UiSlot.FILTER_HIDDEN);
        return UiTheme.color(UiSlot.FILTER_BASE);
    }

    private UiIcons.Icon iconOf(String key) {
        if (KEY_ALL.equals(key)) return UiIcons.Icon.GRID;
        if (KEY_VISIBLE.equals(key)) return UiIcons.Icon.EYE;
        if (KEY_HIDDEN.equals(key)) return UiIcons.Icon.PRIVACY;
        switch (sortOf(key)) {
            case Utils.LAYOUT_MODE_CUSTOM:
                return UiIcons.Icon.DESKTOP;
            case Utils.LAYOUT_MODE_FREQUENTLY_USED:
                return UiIcons.Icon.STAR;
            case Utils.LAYOUT_MODE_RECENT_APPS:
                return UiIcons.Icon.HISTORY;
            case Utils.LAYOUT_MODE_RECENTLY_UPDATED:
                return UiIcons.Icon.SPARK;
            default:
                return UiIcons.Icon.TEXT;
        }
    }

    private static int sortOf(String key) {
        try {
            return Integer.parseInt(key.substring(SORT_PREFIX.length()));
        } catch (Exception e) {
            return Utils.LAYOUT_MODE_BY_NAME;
        }
    }

    private String labelOf(String key) {
        Context c = getContext();
        if (KEY_ALL.equals(key)) return c.getString(R.string.flt_state_all);
        if (KEY_VISIBLE.equals(key)) return c.getString(R.string.flt_state_visible);
        if (KEY_HIDDEN.equals(key)) return c.getString(R.string.flt_state_hidden);
        switch (sortOf(key)) {
            case Utils.LAYOUT_MODE_CUSTOM:
                return c.getString(R.string.mi_mode_custom);
            case Utils.LAYOUT_MODE_FREQUENTLY_USED:
                return c.getString(R.string.mi_mode_frequently_used);
            case Utils.LAYOUT_MODE_RECENT_APPS:
                return c.getString(R.string.mi_mode_recent_apps);
            case Utils.LAYOUT_MODE_RECENTLY_UPDATED:
                return c.getString(R.string.mi_mode_recently_updated);
            default:
                return c.getString(R.string.mi_mode_by_name);
        }
    }

    private void explainKey(String key) {
        Context c = getContext();
        String what;
        if (KEY_ALL.equals(key)) {
            what = c.getString(R.string.flt_desc_state_all);
        } else if (KEY_VISIBLE.equals(key)) {
            what = c.getString(R.string.flt_desc_state_visible);
        } else if (KEY_HIDDEN.equals(key)) {
            what = c.getString(R.string.flt_desc_state_hidden);
        } else {
            what = c.getString(R.string.flt_desc_sort, labelOf(key));
        }
        explain(labelOf(key), what);
    }

    /** A control held and let go says what it does, with a way to the UI page that styles it. */
    private void explain(String title, String what) {
        final Context context = getContext();
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(title);
        builder.setMessage(what);
        builder.setPositiveButton(android.R.string.ok, null);
        builder.setNeutralButton(R.string.llui_title, (dialog, which) ->
                context.startActivity(new Intent(context, UiSettingsActivity.class)));
        UiDialogStyler.show(builder);
    }

    // --- chips ---------------------------------------------------------------------------------

    /**
     * A filter chip: icon and frame in the filter's colour. On = the thick frame, bold text and the soft
     * glow — never a fill. A token carries a ✕.
     */
    private TextView chip(String key, String count, boolean on, boolean token) {
        Context context = getContext();
        int color = colorOf(key);
        TextView t = new TextView(context);
        SpannableStringBuilder text = new SpannableStringBuilder(labelOf(key));
        if (count != null) {
            int from = text.length();
            text.append("  ").append(count);
            text.setSpan(new ForegroundColorSpan(color), from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new StyleSpan(Typeface.BOLD), from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (token) {
            text.append("  \u2715");
        }
        t.setText(text);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setMaxWidth(dp(220));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTextColor(UiTheme.color(UiSlot.FILTER_TEXT));
        UiTheme.applyFont(t, UiSlot.FILTER_TEXT);
        if (!UiConfig.get().hasFontSize(UiSlot.FILTER_TEXT.key)) {
            t.setTextSize(13);
        }
        t.setTypeface(t.getTypeface(), on ? Typeface.BOLD : Typeface.NORMAL);
        t.setCompoundDrawablesRelative(UiIcons.drawable(context, iconOf(key), color, 14f), null, null, null);
        t.setCompoundDrawablePadding(dp(5));
        int pad = Math.round(dpf(glow()));
        t.setPadding(dp(10) + pad, dp(5) + pad, dp(10) + pad, dp(5) + pad);
        t.setBackground(new PillDrawable(color, on ? onFrame() : THIN, on ? glow() : 0, glow()));
        if (on) {
            t.setShadowLayer(dpf(glow()), 0, 0, color);
        }
        t.setClickable(true);
        t.setTag(R.id.llui_styled, Boolean.TRUE);
        return t;
    }

    private TextView footPill(UiIcons.Icon icon, int labelRes) {
        Context context = getContext();
        int base = UiTheme.color(UiSlot.FILTER_BASE);
        TextView t = new TextView(context);
        t.setText(labelRes);
        t.setTextSize(12);
        t.setSingleLine(true);
        t.setTextColor(UiTheme.color(UiSlot.FILTER_TEXT));
        t.setCompoundDrawablesRelative(UiIcons.drawable(context, icon, base, 12f), null, null, null);
        t.setCompoundDrawablePadding(dp(5));
        t.setPadding(dp(12), dp(5), dp(12), dp(5));
        t.setBackground(UiPills.background(context, base, THIN, 16f, 0));
        t.setClickable(true);
        return t;
    }

    private View iconButton(UiIcons.Icon icon, int color, float iconDp, int boxDp) {
        ImageView v = new ImageView(getContext());
        v.setImageDrawable(UiIcons.drawable(getContext(), icon, color, iconDp));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setLayoutParams(new LayoutParams(dp(boxDp), dp(34)));
        v.setClickable(true);
        return v;
    }

    // --- order and pins ------------------------------------------------------------------------

    private static List<String> split(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null || NONE.equals(csv)) return out;
        for (String s : csv.split(",")) {
            if (s.length() > 0) out.add(s);
        }
        return out;
    }

    /** {@code built} in the stored order; a key the store does not know keeps its built place at the end. */
    private static List<String> ordered(String pref, List<String> built) {
        List<String> out = new ArrayList<>();
        for (String k : split(UiConfig.get().getString(pref))) {
            if (built.contains(k) && !out.contains(k)) out.add(k);
        }
        for (String k : built) {
            if (!out.contains(k)) out.add(k);
        }
        return out;
    }

    private static List<String> pins() {
        String stored = UiConfig.get().getString(PREF_PINS);
        return split(stored == null ? DEFAULT_PINS : stored);
    }

    private static void store(String pref, List<String> keys) {
        UiConfig.get().setString(pref, keys.isEmpty() ? NONE : TextUtils.join(",", keys));
    }

    private static List<String> keysIn(ViewGroup box, boolean skipAll) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < box.getChildCount(); i++) {
            Object tag = box.getChildAt(i).getTag();
            if (tag instanceof ChipTag) {
                String key = ((ChipTag) tag).key;
                if (skipAll && KEY_ALL.equals(key)) continue;
                out.add(key);
            }
        }
        return out;
    }

    // --- dragging ------------------------------------------------------------------------------

    private final OnLongClickListener mLift = v -> {
        Object tag = v.getTag();
        if (!(tag instanceof ChipTag)) return false;
        mDragActive = true;
        mDragMoved = false;
        mDragStartSet = false;
        mDragOrigin = (View) v.getParent();
        mPendingPin = null;
        mPendingUnpin = null;
        v.setAlpha(0.3f);
        // the tick of a drag that starts: given once, by the head — the chip's own long-click feedback,
        // which the framework would add after this listener returns, is switched off
        v.setHapticFeedbackEnabled(false);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        v.startDragAndDrop(ClipData.newPlainText("flt", ((ChipTag) tag).key), new DragShadowBuilder(v), v, 0);
        return true;
    };

    /** {@code target} takes the drag events for the chips that live in {@code box}. */
    private void dragTarget(final View target, final ViewGroup box, final String group) {
        target.setOnDragListener((host, event) -> onDrag(target, box, group, event));
    }

    private boolean onDrag(View target, ViewGroup box, String group, DragEvent event) {
        View dragged = event.getLocalState() instanceof View ? (View) event.getLocalState() : null;
        if (dragged == null || !(dragged.getTag() instanceof ChipTag) || !mDragActive) {
            return false; // another drag (a desktop item, another app's) is not ours to answer
        }
        ChipTag tag = (ChipTag) dragged.getTag();
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_ENTERED:
                if (box != mDragOrigin) mDragMoved = true;
                break;
            case DragEvent.ACTION_DRAG_LOCATION: {
                float x = event.getX() + target.getScrollX(), y = event.getY() + target.getScrollY();
                if (box == mDragOrigin) {
                    if (!mDragStartSet) {
                        mDragStartSet = true;
                        mDragStartX = x;
                        mDragStartY = y;
                    } else if (Math.hypot(x - mDragStartX, y - mDragStartY) > ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2) {
                        mDragMoved = true;
                    }
                }
                // inside its own box a chip moves, the others making room under the finger
                if (mDragMoved && dragged.getParent() == box) {
                    int to = insertionIndex(box, x, y);
                    if (GROUP_STATE.equals(group)) to = Math.max(1, to); // "All" stays the first state
                    int from = box.indexOfChild(dragged);
                    if (to >= 0 && to != from) {
                        try {
                            box.removeView(dragged);
                            box.addView(dragged, Math.min(to, box.getChildCount()));
                        } catch (Exception ignored) {
                            // the tree was mid-change; the next location event retries
                        }
                    }
                }
                break;
            }
            case DragEvent.ACTION_DROP:
                if (GROUP_ROW.equals(group) && !tag.inRow) {
                    mPendingPin = tag.key; // carried up into the row: pinned
                } else if (!GROUP_ROW.equals(group) && tag.inRow) {
                    mPendingUnpin = tag.key; // carried back down: unpinned
                }
                break;
            case DragEvent.ACTION_DRAG_ENDED:
                if (mDragActive) {
                    mDragActive = false;
                    final View chip = dragged;
                    post(() -> finishDrag(chip)); // the drag is still being dispatched to the chips a rebuild replaces
                }
                break;
            default:
                break;
        }
        return true;
    }

    private void finishDrag(View dragged) {
        dragged.setAlpha(1f);
        ChipTag tag = (ChipTag) dragged.getTag();
        if (!mDragMoved) {
            explainKey(tag.key); // held and let go: it says what it does
            return;
        }
        if (mStateBox != null) store(PREF_ORDER_STATE, keysIn(mStateBox, true));
        if (mSortBox != null) store(PREF_ORDER_SORT, keysIn(mSortBox, false));
        List<String> pins = mRowShowsPins ? keysIn(mRow, false) : pins();
        if (mPendingPin != null && !pins.contains(mPendingPin)) pins.add(mPendingPin);
        if (mPendingUnpin != null) pins.remove(mPendingUnpin);
        store(PREF_PINS, pins);
        rebuild();
    }

    private static int insertionIndex(ViewGroup box, float x, float y) {
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < box.getChildCount(); i++) {
            View ch = box.getChildAt(i);
            if (x >= ch.getLeft() && x <= ch.getRight() && y >= ch.getTop() && y <= ch.getBottom()) {
                return i;
            }
            double d = Math.hypot(x - (ch.getLeft() + ch.getRight()) / 2.0, y - (ch.getTop() + ch.getBottom()) / 2.0);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    // --- measures ------------------------------------------------------------------------------

    private static int size(String key, int def) {
        int v = UiConfig.get().getSize(key);
        return v < 0 ? def : v;
    }

    private static float onFrame() {
        return size(SIZE_ON_FRAME, DEFAULT_ON_FRAME);
    }

    private static float glow() {
        return size(SIZE_GLOW, DEFAULT_GLOW);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private float dpf(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    // --- drawables -----------------------------------------------------------------------------

    /** An outlined pill, never filled; with {@code glowDp > 0} a soft glow of its own colour around the frame. */
    private final class PillDrawable extends Drawable {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float pad;
        private final boolean glows;

        PillDrawable(int color, float strokeDp, float glowDp, float padDp) {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dpf(strokeDp));
            stroke.setColor(color);
            pad = dpf(padDp);
            glows = glowDp > 0;
            if (glows) {
                halo.setStyle(Paint.Style.STROKE);
                halo.setStrokeWidth(dpf(strokeDp) + dpf(glowDp) * 0.6f);
                halo.setColor(color);
                halo.setAlpha(150);
                halo.setMaskFilter(new BlurMaskFilter(Math.max(1f, dpf(glowDp)), BlurMaskFilter.Blur.NORMAL));
            }
        }

        @Override
        public void draw(Canvas canvas) {
            float half = stroke.getStrokeWidth() / 2f;
            rect.set(getBounds());
            rect.inset(pad + half, pad + half);
            float r = rect.height() / 2f;
            if (glows) canvas.drawRoundRect(rect, r, r, halo);
            canvas.drawRoundRect(rect, r, r, stroke);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** The small filled badge on the fold button. */
    private static final class DotDrawable extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotDrawable(int color) {
            fill.setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            canvas.drawOval(new RectF(getBounds()), fill);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // --- the share bar -------------------------------------------------------------------------

    /**
     * A thin bar of rounded segments, one per state, each as wide as its share. The chosen segment is
     * thicker and glows, the others dim; with "All" every segment is bright.
     */
    private final class ShareBar extends View {
        private int[] counts = new int[0];
        private int[] colors = new int[0];
        private int chosen = -1;
        private final float[] edges = new float[8];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private PopupWindow bubble;

        private final GestureDetector detector = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                int i = segmentAt(e.getX());
                if (i >= 0) {
                    // a tap on the chosen one goes back to "All"
                    mHost.onFilterState(i == chosen ? Item.APP_DRAWER_HIDDEN_ALL
                            : i == 0 ? Item.APP_DRAWER_HIDDEN_ONLY_VISIBLE : Item.APP_DRAWER_HIDDEN_ONLY_HIDDEN);
                }
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                int i = segmentAt(e.getX());
                if (i >= 0) showBubble(i, e.getX());
            }
        });

        ShareBar(Context context) {
            super(context);
        }

        void set(int[] counts, int[] colors, int chosen) {
            this.counts = counts;
            this.colors = colors;
            this.chosen = chosen;
            invalidate();
        }

        private void layoutSegments() {
            int n = counts.length;
            float gap = dpf(4), min = dpf(28);
            float width = getWidth() - dpf(8) - gap * (n - 1);
            int total = 0;
            for (int c : counts) total += c;
            float[] w = new float[n];
            float used = 0;
            for (int i = 0; i < n; i++) {
                w[i] = total == 0 ? width / n : Math.max(min, width * counts[i] / total);
                used += w[i];
            }
            // a segment has a smallest width; the widest gives up what the small ones took
            if (used > width && n > 0) {
                int widest = 0;
                for (int i = 1; i < n; i++) if (w[i] > w[widest]) widest = i;
                w[widest] = Math.max(min, w[widest] - (used - width));
            }
            float x = dpf(4);
            for (int i = 0; i < n && i * 2 + 1 < edges.length; i++) {
                edges[i * 2] = x;
                edges[i * 2 + 1] = x + w[i];
                x += w[i] + gap;
            }
        }

        private int segmentAt(float x) {
            layoutSegments();
            for (int i = 0; i < counts.length; i++) {
                if (x >= edges[i * 2] - dpf(2) && x <= edges[i * 2 + 1] + dpf(2)) return i;
            }
            return -1;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            layoutSegments();
            float thin = dpf(size(SIZE_BAR, DEFAULT_BAR));
            float dim = size(SIZE_DIM, DEFAULT_DIM) / 100f;
            float cy = getHeight() / 2f;
            for (int i = 0; i < counts.length; i++) {
                boolean isChosen = i == chosen;
                float h = isChosen ? thin * 2.2f : thin;
                rect.set(edges[i * 2], cy - h / 2f, edges[i * 2 + 1], cy + h / 2f);
                paint.setColor(colors[i]);
                paint.setAlpha(chosen >= 0 && !isChosen ? Math.round(255 * dim) : 255);
                if (isChosen && glow() > 0) {
                    halo.setColor(colors[i]);
                    halo.setAlpha(170);
                    halo.setMaskFilter(new BlurMaskFilter(Math.max(1f, dpf(glow())), BlurMaskFilter.Blur.NORMAL));
                    canvas.drawRoundRect(rect, h / 2f, h / 2f, halo);
                }
                canvas.drawRoundRect(rect, h / 2f, h / 2f, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (bubble != null) {
                    bubble.dismiss();
                    bubble = null;
                }
            }
            return detector.onTouchEvent(event) || true;
        }

        /** Held, a segment shows a small bubble with the state's icon, name and count. */
        private void showBubble(int i, float x) {
            String key = i == 0 ? KEY_VISIBLE : KEY_HIDDEN;
            TextView chip = chip(key, String.valueOf(counts[i]), true, false);
            FrameLayout holder = new FrameLayout(getContext());
            holder.setBackground(new ColorDrawable(UiTheme.color(UiSlot.FILTER_BG)));
            holder.addView(chip);
            holder.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            bubble = new PopupWindow(holder, holder.getMeasuredWidth(), holder.getMeasuredHeight(), false);
            bubble.setTouchable(false);
            int xoff = Math.round(Math.max(0, Math.min(getWidth() - holder.getMeasuredWidth(), x - holder.getMeasuredWidth() / 2f)));
            bubble.showAsDropDown(this, xoff, 0);
        }
    }
}
