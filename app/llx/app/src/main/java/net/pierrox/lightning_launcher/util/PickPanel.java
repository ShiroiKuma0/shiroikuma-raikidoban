package net.pierrox.lightning_launcher.util;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import net.pierrox.lightning_launcher.configuration.UiSlot;
import net.pierrox.lightning_launcher.configuration.UiTheme;
import net.pierrox.lightning_launcher_extreme.R;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 白い熊: the one body of “Select an action” and “Add an item” (14.6.0+001). Title and search, a chip for
 * every group, then the groups: each a frame in its own colour that folds to one line, with a grid of
 * entries inside. Every entry has the same two lines, a short name and what it does, so the rhythm never
 * breaks; two columns where the width allows it, one on the folded phone.
 * <p>
 * It is the dialog's whole view, the title included: the dialog looks for a text field in that view to
 * decide whether it may take the keyboard.
 */
@SuppressLint("ViewConstructor")
public final class PickPanel extends LinearLayout {

    /** Two columns from this width on. */
    private static final int TWO_COLUMNS_DP = 480;
    private static final int NAME_SP = 18;
    private static final int NOTE_SP = 13;
    private static final int ICON_DP = 34;
    private static final int SIGN_DP = 38;
    private static final String FOLDED = "pick_folded_";

    /** One thing to choose. */
    public static final class Entry {
        final CharSequence name;
        final CharSequence note;
        /** What it is called elsewhere in the launcher; only the search reads it. */
        final CharSequence fullName;
        final Drawable icon;
        final Runnable onPick;
        Runnable onHold;
        boolean enabled = true;
        /** 自由作業盤's sign is finer than the line icons, so it is drawn a little larger in the same place. */
        boolean sign;

        public Entry(Context c, CharSequence name, CharSequence note, CharSequence fullName, UiIcons.Icon icon,
                     UiIcons.Does does, Runnable onPick) {
            this(name, note, fullName, UiIcons.drawable(c, icon, UiIcons.color(does),
                    icon == UiIcons.Icon.JIYU ? SIGN_DP : ICON_DP), onPick);
            this.sign = icon == UiIcons.Icon.JIYU;
        }

        public Entry(CharSequence name, CharSequence note, CharSequence fullName, Drawable icon, Runnable onPick) {
            this.name = name;
            this.note = note;
            this.fullName = fullName;
            this.icon = icon;
            this.onPick = onPick;
        }

        public Entry hold(Runnable onHold) {
            this.onHold = onHold;
            return this;
        }

        public Entry enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }
    }

    private final int accent = UiTheme.color(UiSlot.ACCENT);
    private final TextView title;
    private final EditText query;
    private final ImageView searchPill;
    private final UiSectionIndex.Flow chips;
    private final ScrollView scroll;
    private final LinearLayout body;
    private final TextView nothing;
    private final List<Grid> loose = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private boolean searching;

    public PickPanel(Context c, CharSequence heading) {
        super(c);
        setOrientation(VERTICAL);

        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(dp(14), dp(8), dp(12), dp(4));
        title = new TextView(c);
        title.setText(heading);
        UiTheme.applyTo(title, UiSlot.DIALOG_TITLE);
        if (UiTheme.size(UiSlot.DIALOG_TITLE) <= 0) {
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        }
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        query = new EditText(c);
        query.setSingleLine(true);
        query.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        query.setHint(R.string.pick_find);
        query.setTextColor(UiTheme.color(UiSlot.DIALOG_TEXT));
        query.setHintTextColor(UiTheme.color(UiSlot.NOTE));
        query.setTextSize(TypedValue.COMPLEX_UNIT_SP, NAME_SP);
        query.setBackground(UiPills.background(c, accent, false));
        query.setPaddingRelative(dp(14), dp(3), dp(14), dp(3));
        query.setVisibility(GONE);
        query.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter();
            }
        });
        LayoutParams qp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        qp.setMarginEnd(dp(6));
        top.addView(query, qp);

        searchPill = new ImageView(c);
        searchPill.setScaleType(ImageView.ScaleType.CENTER);
        searchPill.setBackground(UiPills.background(c, accent, false));
        searchPill.setPadding(dp(14), dp(4), dp(14), dp(4));
        searchPill.setOnClickListener(v -> search(!searching));
        top.addView(searchPill);
        addView(top);

        chips = new UiSectionIndex.Flow(c, dp(6));
        chips.setPadding(dp(12), dp(4), dp(12), dp(8));
        addView(chips);
        View line = new View(c);
        line.setBackgroundColor(UiPills.divider());
        addView(line, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

        scroll = new ScrollView(c);
        body = new LinearLayout(c);
        body.setOrientation(VERTICAL);
        body.setPadding(dp(12), dp(2), dp(12), dp(6));
        scroll.addView(body);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        nothing = new TextView(c);
        nothing.setText(R.string.pick_none);
        UiTheme.applyTo(nothing, UiSlot.DIALOG_TEXT);
        nothing.setTextSize(TypedValue.COMPLEX_UNIT_SP, NAME_SP);
        nothing.setPadding(dp(2), dp(8), dp(2), dp(8));
        nothing.setVisibility(GONE);
        body.addView(nothing);
        showSearchPill();
    }

    /** Entries that belong to no group; they stand above the frames. */
    public void addLoose(List<Entry> entries) {
        Grid grid = new Grid(getContext(), entries, 0);
        loose.add(grid);
        body.addView(grid);
    }

    /** @param key under which it is remembered that the group is folded */
    public void addGroup(String key, CharSequence label, UiIcons.Icon icon, UiIcons.Does does, List<Entry> entries) {
        if (entries.isEmpty()) {
            return;
        }
        Context c = getContext();
        int color = UiIcons.color(does);
        final Card card = new Card(c, FOLDED + key, label, icon, color, entries);
        cards.add(card);
        body.addView(card);

        card.chip = UiPills.chip(c, label, accent);
        card.chip.setCompoundDrawablesRelative(UiIcons.drawable(c, icon, color, 16f), null, null, null);
        card.chip.setCompoundDrawablePadding(dp(5));
        card.chip.setPaddingRelative(dp(8), dp(4), dp(11), dp(4));
        card.chip.setOnClickListener(v -> {
            card.fold(false);
            body.post(() -> scroll.smoothScrollTo(0, card.getTop()));
        });
        chips.addView(card.chip);
        if (searching) {
            filter();
        }
    }

    // ---- the search ------------------------------------------------------------------------------

    private void showSearchPill() {
        searchPill.setImageDrawable(UiIcons.drawable(getContext(),
                searching ? UiIcons.Icon.CLOSE : UiIcons.Icon.SEARCH, accent, 22f));
        searchPill.setContentDescription(getContext().getString(
                searching ? R.string.pick_find_end : R.string.pick_find));
    }

    private void search(boolean on) {
        searching = on;
        title.setVisibility(on ? GONE : VISIBLE);
        query.setVisibility(on ? VISIBLE : GONE);
        showSearchPill();
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (on) {
            query.requestFocus();
            query.post(() -> imm.showSoftInput(query, 0));
        } else {
            imm.hideSoftInputFromWindow(getWindowToken(), 0);
            query.setText("");
        }
        filter();
    }

    private void filter() {
        String wanted = searching ? plain(query.getText()) : "";
        boolean any = false;
        for (Grid grid : loose) {
            boolean hit = grid.filter(wanted);
            grid.setVisibility(hit ? VISIBLE : GONE);
            any |= hit;
        }
        for (Card card : cards) {
            boolean hit = card.grid.filter(wanted);
            card.setVisibility(hit ? VISIBLE : GONE);
            card.chip.setVisibility(hit ? VISIBLE : GONE);
            // what was found shows even in a folded frame
            card.show(!wanted.isEmpty() || !UiPageState.isOpen(card.key));
            any |= hit;
        }
        nothing.setVisibility(any ? GONE : VISIBLE);
        scroll.scrollTo(0, 0);
    }

    /** Without case, accents, widths, and the difference between hiragana and katakana. */
    static String plain(CharSequence s) {
        String t = Normalizer.normalize(s, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
        StringBuilder b = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            b.append(ch >= 'ァ' && ch <= 'ヶ' ? (char) (ch - 0x60) : ch);
        }
        return b.toString();
    }

    // ---- a group ---------------------------------------------------------------------------------

    /** The frame: open, the heading sits in its top edge; folded, the frame closes around the heading. */
    private final class Card extends LinearLayout {
        final String key;
        final Grid grid;
        TextView chip;
        private final LinearLayout head;
        private final LinearLayout name;
        private final ImageView chevron;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private boolean open = true;

        Card(Context c, String key, CharSequence label, UiIcons.Icon icon, int color, List<Entry> entries) {
            super(c);
            this.key = key;
            this.color = color;
            setOrientation(VERTICAL);
            setWillNotDraw(false);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(color);

            head = new LinearLayout(c);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPaddingRelative(dp(12), 0, dp(12), 0);
            name = new LinearLayout(c);
            name.setGravity(Gravity.CENTER_VERTICAL);
            name.setPaddingRelative(dp(6), 0, dp(8), 0);
            ImageView sign = new ImageView(c);
            sign.setImageDrawable(UiIcons.drawable(c, icon, color, 26f));
            name.addView(sign, new LayoutParams(dp(26), dp(26)));
            TextView text = new TextView(c);
            text.setText(label);
            text.setTextColor(accent);
            text.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TEXT, Typeface.BOLD), Typeface.BOLD);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, NAME_SP);
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            tight(text);
            text.setPaddingRelative(dp(6), 0, 0, 0);
            name.addView(text);
            LinearLayout room = new LinearLayout(c);
            room.addView(name);
            head.addView(room, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            chevron = new ImageView(c);
            chevron.setImageDrawable(UiIcons.drawable(c, UiIcons.Icon.CHEVRON, accent, 18f));
            head.addView(chevron, new LayoutParams(dp(26), dp(26)));
            chevron.setScaleType(ImageView.ScaleType.CENTER);
            head.setContentDescription(label);
            head.setOnClickListener(v -> fold(open));
            addView(head);
            head.setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setContentDescription(host.getContentDescription() + ", "
                            + getContext().getString(open ? R.string.pick_open : R.string.pick_closed));
                }
            });

            grid = new Grid(c, entries, UiPills.blend(UiTheme.color(UiSlot.DIALOG_BG), color, 0.55f));
            LayoutParams gp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gp.setMargins(dp(1), 0, dp(1), dp(2));
            addView(grid, gp);
            show(!UiPageState.isOpen(key));
        }

        void fold(boolean folded) {
            // the list of this class keeps what was unfolded; here every group is open at first
            UiPageState.setOpen(key, folded);
            show(!folded);
        }

        void show(boolean open) {
            this.open = open;
            grid.setVisibility(open ? VISIBLE : GONE);
            chevron.setRotation(open ? 90 : 0);
            int edge = open ? 0 : dp(2);
            head.setPaddingRelative(dp(12), edge, dp(12), edge);
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(open ? 2 : 6);
            setLayoutParams(lp);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float half = paint.getStrokeWidth() / 2f;
            float top = open ? head.getTop() + head.getHeight() / 2f : half;
            canvas.save();
            if (open) {
                gap(canvas, name);
                gap(canvas, chevron);
            }
            canvas.drawRoundRect(half, top, getWidth() - half, getHeight() - half, dp(12), dp(12), paint);
            canvas.restore();
        }

        // The edge leaves the heading and its chevron free.
        private void gap(Canvas canvas, View over) {
            int left = 0;
            for (View v = over; v != this; v = (View) v.getParent()) left += v.getLeft();
            canvas.clipOutRect(left, 0, left + over.getWidth(), head.getBottom());
        }
    }

    // ---- the entries -----------------------------------------------------------------------------

    /** Entries of one height in one or two columns, with lines between them in {@code lines}; 0: none. */
    private final class Grid extends ViewGroup {
        private final List<Entry> entries;
        private final Paint paint = new Paint();
        private final int lines;
        private int columns = 1;
        private int rowHeight;

        Grid(Context c, List<Entry> entries, int lines) {
            super(c);
            this.entries = entries;
            this.lines = lines;
            paint.setColor(lines);
            setWillNotDraw(lines == 0);
            for (Entry e : entries) addView(cell(c, e));
        }

        boolean filter(String wanted) {
            boolean any = false;
            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);
                boolean hit = wanted.isEmpty() || plain(e.name + "\n" + e.note + "\n" + e.fullName).contains(wanted);
                getChildAt(i).setVisibility(hit ? VISIBLE : GONE);
                any |= hit;
            }
            return any;
        }

        private List<View> shown() {
            List<View> out = new ArrayList<>();
            for (int i = 0; i < getChildCount(); i++) {
                if (getChildAt(i).getVisibility() != GONE) out.add(getChildAt(i));
            }
            return out;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            columns = width >= dp(TWO_COLUMNS_DP) ? 2 : 1;
            List<View> shown = shown();
            rowHeight = 0;
            for (View v : shown) {
                v.measure(MeasureSpec.makeMeasureSpec(width / columns, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                rowHeight = Math.max(rowHeight, v.getMeasuredHeight());
            }
            for (View v : shown) {
                v.measure(MeasureSpec.makeMeasureSpec(width / columns, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(width, (shown.size() + columns - 1) / columns * rowHeight);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            int w = getWidth() / columns, i = 0;
            for (View v : shown()) {
                int column = i % columns, y = i / columns * rowHeight;
                int x = (rtl ? columns - 1 - column : column) * w;
                v.layout(x, y, x + w, y + rowHeight);
                i++;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int line = Math.max(1, dp(1));
            for (int y = rowHeight; rowHeight > 0 && y < getHeight(); y += rowHeight) {
                canvas.drawRect(0, y, getWidth(), y + line, paint);
            }
            if (columns == 2) {
                canvas.drawRect(getWidth() / 2f, 0, getWidth() / 2f + line, getHeight(), paint);
            }
        }
    }

    private View cell(Context c, Entry e) {
        LinearLayout cell = new LinearLayout(c);
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.setPaddingRelative(dp(10), dp(1), dp(4), dp(1));
        cell.setMinimumHeight(dp(44));
        ImageView icon = new ImageView(c);
        icon.setImageDrawable(e.icon);
        int size = dp(e.sign ? SIGN_DP : ICON_DP);
        LayoutParams ip = new LayoutParams(size, size);
        int over = (dp(ICON_DP) - size) / 2;
        ip.setMargins(over, over, over, over);
        cell.addView(icon, ip);

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        int own = UiTheme.size(UiSlot.DIALOG_TEXT);
        TextView name = line(c, e.name, UiTheme.color(UiSlot.DIALOG_TEXT), own > 0 ? own : NAME_SP);
        if (Build.VERSION.SDK_INT >= 28) {
            name.setTypeface(Typeface.create(name.getTypeface(), 500, false));
        }
        words.addView(name);
        words.addView(line(c, e.note, UiTheme.color(UiSlot.NOTE), own > 0 ? own * (float) NOTE_SP / NAME_SP : NOTE_SP));
        LayoutParams wp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wp.setMarginStart(dp(9));
        cell.addView(words, wp);

        if (e.enabled) {
            TypedValue press = new TypedValue();
            c.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, press, true);
            cell.setBackgroundResource(press.resourceId);
            cell.setOnClickListener(v -> e.onPick.run());
            if (e.onHold != null) {
                cell.setOnLongClickListener(v -> {
                    e.onHold.run();
                    return true;
                });
            }
        } else {
            cell.setAlpha(0.38f);
            cell.setEnabled(false);
        }
        return cell;
    }

    private TextView line(Context c, CharSequence text, int color, float sp) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTypeface(UiTheme.typeface(UiSlot.DIALOG_TEXT, Typeface.NORMAL));
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        tight(t);
        return t;
    }

    /** No room above and below the letters beyond what they need. */
    private static void tight(TextView t) {
        t.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= 28) {
            t.setFallbackLineSpacing(false);
            t.setLineHeight(Math.round(t.getTextSize() * 1.17f));
        }
    }

    private int dp(float v) {
        return UiPills.dp(getContext(), v);
    }
}
