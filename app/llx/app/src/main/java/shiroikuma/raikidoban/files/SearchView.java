package shiroikuma.raikidoban.files;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import net.pierrox.lightning_launcher_extreme.R;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import shiroikuma.raikidoban.RkTheme;
import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.RkViews;

/**
 * The search of the file dialog, the same in every sister app (ported from 白い熊 書類管理,
 * {@code SkFileDialogSearch.kt}): the field; a line of pills — Name, Tags, Regular expression, one of
 * them always in use, and “How to search”; while tags are typed, a line of tags to complete the word
 * and “All tags”. The info and the panel of all tags are built here and shown by the dialog.
 *
 * <p>How the query is read follows from the query: with a “ -- ” in it, by tags. Only a regular
 * expression is switched on by its pill.
 */
@SuppressLint("ViewConstructor")
final class SearchView extends LinearLayout {

    enum Way {
        NAME, TAGS, REGEX
    }

    interface Host {
        void onQuery(@NonNull String query, boolean regex);

        void onEnd();

        void onInfo();

        void onAllTags();

        /** Another way of searching now: what is open under the pills belongs to it. */
        void onWayChanged();

        /** The field got or lost the focus. */
        void onTyping();
    }

    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int SUGGESTIONS_MOST = 20;
    private static final int TAGS_MOST = 150;

    private final Host host;
    private final EditText edit;
    private final TextView namePill;
    private final TextView tagsPill;
    private final TextView regexPill;
    private final TextView infoPill;
    private final TextView allTagsPill;
    private final TextView error;
    private final LinearLayout suggestionLine;
    private final HorizontalScrollView suggestionScroll;
    private final LinearLayout suggestions;

    private boolean regex;
    private Way shownWay = Way.NAME;
    /** The tags of a query that was switched back to Name, for a second thought. */
    private String droppedTags = "";
    private boolean filling;
    private boolean infoOpen;
    private boolean tagPanelOpen;
    @Nullable
    private SearchSession.AllTags allTags;

    SearchView(@NonNull Context c, @NonNull final Host host) {
        super(c);
        this.host = host;
        setOrientation(VERTICAL);
        setPadding(dp(14), 0, dp(14), 0);
        int ink = RkUi.i(RkUi.C_DLG_TEXT);

        LinearLayout field = new LinearLayout(c);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setPadding(dp(12), 0, dp(4), 0);
        field.setBackground(Look.box(c, RkViews.ground(), RkViews.border(), 1.25f, 100));
        LayoutParams il = new LayoutParams(dp(19), dp(19));
        il.setMarginEnd(dp(8));
        field.addView(Look.icon(c, R.drawable.rkd_fl_search, ink), il);
        edit = new EditText(c);
        edit.setBackground(null);
        edit.setPadding(0, dp(7), 0, dp(7));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        edit.setTextColor(ink);
        edit.setHintTextColor(RkUi.i(RkUi.C_DLG_TEXT2));
        Look.weight(edit, false);
        Look.cursor(edit);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        edit.setSingleLine(true);
        edit.setHint(R.string.rkd_fd_search_hint);
        edit.setOnEditorActionListener((v, id, ev) -> {
            stopTyping();
            return true;
        });
        edit.setOnFocusChangeListener((v, on) -> host.onTyping());
        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                colourTags(s);
                if (!filling) queryChanged();
            }
        });
        field.addView(edit, new LayoutParams(0, WRAP, 1f));
        ImageView clear = Look.icon(c, R.drawable.rkd_fl_close, ink);
        clear.setPadding(dp(10), dp(10), dp(10), dp(10));
        clear.setContentDescription(c.getString(R.string.rkd_fd_search_clear));
        clear.setOnClickListener(v -> {
            if (query().isEmpty()) host.onEnd();
            else setQuery("");
        });
        field.addView(clear, new LayoutParams(dp(38), dp(38)));
        addView(field, new LayoutParams(MATCH, WRAP));

        Look.Flow pills = new Look.Flow(c, dp(5));
        namePill = pillText(pills, v -> useName());
        tagsPill = pillText(pills, v -> useTags());
        regexPill = pillText(pills, v -> useRegex());
        infoPill = pillText(pills, v -> host.onInfo());
        LayoutParams pl = new LayoutParams(MATCH, WRAP);
        pl.topMargin = dp(5);
        addView(pills, pl);

        suggestionLine = new LinearLayout(c);
        suggestionLine.setGravity(Gravity.CENTER_VERTICAL);
        suggestionScroll = new shiroikuma.raikidoban.SideScroll(c);
        suggestionScroll.setHorizontalScrollBarEnabled(false);
        suggestions = new LinearLayout(c);
        suggestionScroll.addView(suggestions);
        suggestionLine.addView(suggestionScroll, new LayoutParams(0, WRAP, 1f));
        allTagsPill = pillText(suggestionLine, v -> host.onAllTags());
        ((LayoutParams) allTagsPill.getLayoutParams()).setMarginStart(dp(5));
        LayoutParams sl = new LayoutParams(MATCH, WRAP);
        sl.topMargin = dp(5);
        addView(suggestionLine, sl);

        error = RkViews.text(c, "", 14, RkUi.i(RkUi.C_WARN), false);
        error.setPadding(dp(4), dp(5), dp(4), 0);
        error.setVisibility(GONE);
        addView(error, new LayoutParams(MATCH, WRAP));
        addView(new View(c), new LayoutParams(MATCH, dp(8))); // the space above the path
        stylePills();
        updateSuggestions();
    }

    private int dp(float v) {
        return Look.dp(getContext(), v);
    }

    private TextView pillText(ViewGroup parent, OnClickListener onTap) {
        TextView t = new TextView(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setOnClickListener(onTap);
        parent.addView(t, new LayoutParams(WRAP, WRAP));
        return t;
    }

    // ---- the state -------------------------------------------------------------------------------

    @NonNull
    String query() {
        return edit.getText().toString();
    }

    @NonNull
    Way way() {
        return regex ? Way.REGEX : TagNames.Query.divider(query()) != null ? Way.TAGS : Way.NAME;
    }

    boolean isTyping() {
        return edit.isFocused();
    }

    boolean isInfoOpen() {
        return infoOpen;
    }

    boolean isTagPanelOpen() {
        return tagPanelOpen;
    }

    void setOpen(boolean info, boolean tagPanel) {
        infoOpen = info;
        tagPanelOpen = tagPanel;
        stylePills();
    }

    void setAllTags(@Nullable SearchSession.AllTags tags) {
        allTags = tags;
        updateSuggestions();
    }

    void setError(@Nullable String text) {
        error.setText(text);
        error.setVisibility(text == null || text.isEmpty() ? GONE : VISIBLE);
    }

    /** A new search: it begins with Name and an empty field. */
    void begin() {
        filling = true;
        regex = false;
        droppedTags = "";
        allTags = null;
        edit.setText("");
        filling = false;
        setError(null);
        updateWay();
    }

    void startTyping() {
        edit.requestFocus();
        edit.post(() -> imm().showSoftInput(edit, 0));
    }

    void stopTyping() {
        imm().hideSoftInputFromWindow(edit.getWindowToken(), 0);
        edit.clearFocus();
    }

    private InputMethodManager imm() {
        return (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    void setQuery(@NonNull String query) {
        edit.setText(query);
        edit.setSelection(edit.length());
    }

    private void queryChanged() {
        updateWay();
        host.onQuery(query(), regex);
    }

    private void updateWay() {
        stylePills();
        updateSuggestions();
        Way way = way();
        if (way != shownWay) {
            shownWay = way;
            host.onWayChanged();
        }
    }

    private void useName() {
        regex = false;
        int[] at = TagNames.Query.divider(query());
        if (at != null) {
            droppedTags = query().substring(at[0]);
            setQuery(query().substring(0, at[0]));
        } else {
            colourTags(edit.getText());
            queryChanged();
        }
    }

    private void useTags() {
        if (way() == Way.TAGS) return;
        regex = false;
        String q = query();
        if (TagNames.Query.divider(q) != null) {
            colourTags(edit.getText());
            queryChanged();
        } else {
            String dropped = droppedTags;
            droppedTags = "";
            setQuery(dropped.isEmpty() ? TagNames.Typing.withDivider(q) : q + dropped);
        }
    }

    private void useRegex() {
        if (regex) return;
        regex = true;
        colourTags(edit.getText());
        queryChanged();
    }

    // ---- drawing ---------------------------------------------------------------------------------

    private static final class TagColour extends ForegroundColorSpan {
        TagColour(int colour) {
            super(colour);
        }
    }

    private static final class TagBold extends StyleSpan {
        TagBold() {
            super(Typeface.BOLD);
        }
    }

    // From “ -- ” on the text is bold and in the colour of the tags.
    private void colourTags(Editable s) {
        for (TagColour x : s.getSpans(0, s.length(), TagColour.class)) s.removeSpan(x);
        for (TagBold x : s.getSpans(0, s.length(), TagBold.class)) s.removeSpan(x);
        int[] at = TagNames.Query.divider(s.toString());
        if (at == null || regex) return;
        s.setSpan(new TagColour(RkUi.i(RkUi.C_FD_TAGS)), at[0], s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new TagBold(), at[0], s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void stylePills() {
        Way way = way();
        style(namePill, "Aa", RkUi.C_FD_SIGN_NAME, R.string.rkd_fd_mode_name, way == Way.NAME);
        style(tagsPill, "--", RkUi.C_FD_TAGS, R.string.rkd_fd_mode_tags, way == Way.TAGS);
        style(regexPill, "^…$", RkUi.C_FD_SIGN_REGEX, R.string.rkd_fd_mode_regex, way == Way.REGEX);
        style(infoPill, null, null, R.string.rkd_fd_mode_how, infoOpen);
        Look.startIcon(infoPill, R.drawable.rkd_fd_book, RkUi.i(RkUi.C_FD_HELP), 5);
        style(allTagsPill, null, null, R.string.rkd_fd_all_tags, tagPanelOpen);
        Drawable arrow = RkTheme.tinted(getContext(), R.drawable.rkd_fd_drop_down,
                RkUi.i(RkUi.C_DLG_BTN_TEXT), dp(16));
        allTagsPill.setCompoundDrawablesRelative(null, null, arrow, null);
        allTagsPill.setCompoundDrawablePadding(0);
        allTagsPill.setPaddingRelative(dp(11), dp(5), dp(7), dp(5));
    }

    // The sign in its colour stands where another pill has its icon.
    private void style(TextView pill, @Nullable String sign, @Nullable String role, @StringRes int label, boolean on) {
        SpannableStringBuilder s = new SpannableStringBuilder();
        if (sign != null) {
            s.append(sign).append(" ");
            s.setSpan(new ForegroundColorSpan(RkUi.i(role)), 0, sign.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), 0, sign.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        s.append(getContext().getString(label));
        pill.setText(s);
        Look.pill(pill, on, 11, 5);
    }

    private Map<String, TagNames.Tag> listed() {
        Map<String, TagNames.Tag> out = new LinkedHashMap<>();
        for (TagNames.Tag t : TagStore.tags(getContext())) out.put(t.name, t);
        return out;
    }

    // The tags that begin with the word that is typed; the most used ones while there is none.
    private void updateSuggestions() {
        boolean shown = way() == Way.TAGS;
        suggestionLine.setVisibility(shown ? VISIBLE : GONE);
        if (!shown) return;
        String word = TagNames.fold(TagNames.Typing.word(query()));
        List<String> terms = TagNames.Typing.terms(query());
        Map<String, TagNames.Tag> listed = listed();
        LinkedHashMap<String, Integer> all = new LinkedHashMap<>();
        if (allTags != null) all.putAll(allTags.all);
        for (String name : listed.keySet()) if (!all.containsKey(name)) all.put(name, 0);
        suggestions.removeAllViews();
        for (Map.Entry<String, Integer> e : all.entrySet()) {
            final String tag = e.getKey();
            if (word.isEmpty() ? terms.contains(tag) : !begins(tag, listed.get(tag), word)) continue;
            LayoutParams lp = new LayoutParams(WRAP, WRAP);
            if (suggestions.getChildCount() > 0) lp.setMarginStart(dp(5));
            suggestions.addView(chip(tag, listed.get(tag), e.getValue(), false,
                    () -> setQuery(TagNames.Typing.complete(query(), tag))), lp);
            if (suggestions.getChildCount() >= SUGGESTIONS_MOST) break;
        }
        suggestionScroll.scrollTo(0, 0);
    }

    private static boolean begins(String tag, @Nullable TagNames.Tag listed, String word) {
        String folded = TagNames.fold(tag);
        // “227” offers “[227]”, “2019” offers “(2019)”
        if (folded.startsWith(word) || folded.replaceFirst("^[\\[(]+", "").startsWith(word)) return true;
        if (listed != null) for (String w : listed.also) if (TagNames.fold(w).startsWith(word)) return true;
        return false;
    }

    // A tag, a word of the list that finds it, and in how many names it stands.
    private TextView chip(String tag, @Nullable TagNames.Tag listed, int count, boolean on, final Runnable onTap) {
        SpannableStringBuilder s = new SpannableStringBuilder(tag);
        if (listed != null && !listed.also.isEmpty()) add(s, listed.also.get(0), RkUi.i(RkUi.C_DLG_TEXT2));
        if (count > 0) add(s, String.valueOf(count), RkUi.i(RkUi.C_FD_TAGS));
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        Look.pill(t, on, 11, 5, RkUi.i(RkUi.C_FD_TAGS));
        t.setOnClickListener(v -> onTap.run());
        return t;
    }

    private static void add(SpannableStringBuilder s, String more, int colour) {
        int at = s.length();
        s.append(" ").append(more);
        s.setSpan(new ForegroundColorSpan(colour), at, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    // ---- the panel “All tags” --------------------------------------------------------------------

    /** What is chosen, the groups of the tag list, then codes, years and the tags that are not in the list. */
    @NonNull
    Card buildTagPanel(@NonNull Runnable onClose, @NonNull Runnable onChanged) {
        LinearLayout content = column();
        Map<String, TagNames.Tag> listed = listed();
        group(content, getContext().getString(R.string.rkd_fd_chosen), TagNames.Typing.terms(query()), true, listed,
                onChanged);
        String tags = getContext().getString(R.string.rkd_fd_mode_tags);
        Map<String, List<String>> groups = new LinkedHashMap<>();
        for (TagNames.Tag t : listed.values()) {
            String title = t.group.isEmpty() ? tags : t.group;
            List<String> g = groups.get(title);
            if (g == null) {
                g = new ArrayList<>();
                groups.put(title, g);
            }
            g.add(t.name);
        }
        for (Map.Entry<String, List<String>> g : groups.entrySet()) {
            group(content, g.getKey(), g.getValue(), false, listed, onChanged);
        }
        SearchSession.AllTags all = allTags != null ? allTags : new SearchSession.AllTags();
        group(content, getContext().getString(R.string.rkd_fd_codes), most(all.codes, listed), false, listed, onChanged);
        group(content, getContext().getString(R.string.rkd_fd_years), most(all.years, listed), false, listed, onChanged);
        group(content, listed.isEmpty() ? tags : getContext().getString(R.string.rkd_fd_unlisted),
                most(all.words, listed), false, listed, onChanged);
        return new Card(getContext(), getContext().getString(R.string.rkd_fd_tags_title),
                getContext().getString(R.string.rkd_fd_tags_help), content, onClose);
    }

    private static List<String> most(Map<String, Integer> counts, Map<String, TagNames.Tag> listed) {
        List<String> out = new ArrayList<>();
        for (String t : counts.keySet()) if (!listed.containsKey(t) && out.size() < TAGS_MOST) out.add(t);
        return out;
    }

    private void group(LinearLayout content, String title, Collection<String> tags, boolean raw,
                       Map<String, TagNames.Tag> listed, final Runnable onChanged) {
        if (tags.isEmpty()) return;
        content.addView(heading(title));
        Look.Flow flow = new Look.Flow(getContext(), dp(6));
        Map<String, Integer> counts = allTags != null ? allTags.all : new HashMap<>();
        List<TagNames.Tag> list = TagStore.tags(getContext());
        for (final String tag : tags) {
            // the chosen ones stand as they are written in the field, “-” and “|” included
            final List<String> terms = raw ? Collections.singletonList(tag) : TagNames.Typing.termsOf(query(), tag, list);
            Integer n = counts.get(tag);
            flow.addView(chip(tag, listed.get(tag), n == null ? 0 : n, !terms.isEmpty(), () -> {
                setQuery(terms.isEmpty() ? TagNames.Typing.add(query(), tag) : TagNames.Typing.remove(query(), terms));
                onChanged.run();
            }));
        }
        content.addView(flow, new LayoutParams(MATCH, WRAP));
    }

    // ---- the info --------------------------------------------------------------------------------

    /** The info of the way that is in use; {@code wide}: the explanation beside its example, else under it. */
    @NonNull
    Card buildInfo(boolean wide, @NonNull Runnable onClose) {
        LinearLayout c = column();
        int title;
        switch (way()) {
            case NAME:
                title = R.string.rkd_fd_info_name_title;
                paragraph(c, R.string.rkd_fd_info_name, RkUi.C_DLG_TEXT);
                paragraph(c, R.string.rkd_fd_info_name_tags, RkUi.C_DLG_TEXT);
                paragraph(c, R.string.rkd_fd_info_name_case, RkUi.C_DLG_TEXT);
                break;
            case TAGS:
                title = R.string.rkd_fd_info_tags_title;
                paragraph(c, R.string.rkd_fd_info_tags, RkUi.C_DLG_TEXT);
                paragraph(c, R.string.rkd_fd_info_tags_form, RkUi.C_DLG_TEXT);
                c.addView(heading(getContext().getString(R.string.rkd_fd_info_examples)));
                example(c, wide, onClose, "sumo -- 相撲", R.string.rkd_fd_info_tags_1);
                example(c, wide, onClose, "-- [227]", R.string.rkd_fd_info_tags_2);
                example(c, wide, onClose, "-- 2019", R.string.rkd_fd_info_tags_3);
                example(c, wide, onClose, "-- 相撲 歴史", R.string.rkd_fd_info_tags_4);
                example(c, wide, onClose, "-- 相撲|歴史", R.string.rkd_fd_info_tags_5);
                example(c, wide, onClose, "-- 相撲 -歴史", R.string.rkd_fd_info_tags_6);
                example(c, wide, onClose, "--", R.string.rkd_fd_info_tags_7);
                c.addView(new View(getContext()), new LayoutParams(MATCH, dp(8)));
                paragraph(c, R.string.rkd_fd_info_tags_list, RkUi.C_DLG_TEXT2);
                paragraph(c, R.string.rkd_fd_info_tags_without, RkUi.C_DLG_TEXT2);
                break;
            default:
                title = R.string.rkd_fd_info_regex_title;
                paragraph(c, R.string.rkd_fd_info_regex, RkUi.C_DLG_TEXT);
                c.addView(heading(getContext().getString(R.string.rkd_fd_info_signs)));
                sign(c, wide, ".   .*", R.string.rkd_fd_info_regex_1);
                sign(c, wide, "^   $", R.string.rkd_fd_info_regex_2);
                sign(c, wide, "[abc]   [0-9]   \\d", R.string.rkd_fd_info_regex_3);
                sign(c, wide, "*   +   ?   {4}", R.string.rkd_fd_info_regex_4);
                sign(c, wide, "a|b   ( )", R.string.rkd_fd_info_regex_5);
                sign(c, wide, "\\.   \\[   \\(", R.string.rkd_fd_info_regex_6);
                c.addView(heading(getContext().getString(R.string.rkd_fd_info_examples)));
                example(c, wide, onClose, "\\.pdf$", R.string.rkd_fd_info_regex_7);
                example(c, wide, onClose, "^IMG_2026", R.string.rkd_fd_info_regex_8);
                example(c, wide, onClose, "\\.(jpg|png)$", R.string.rkd_fd_info_regex_9);
                example(c, wide, onClose, "\\[227\\]", R.string.rkd_fd_info_regex_10);
        }
        return new Card(getContext(), getContext().getString(title), null, c, onClose);
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(getContext());
        c.setOrientation(VERTICAL);
        return c;
    }

    private TextView heading(String s) {
        TextView t = RkViews.text(getContext(), s, 13, RkUi.i(RkUi.C_DLG_TEXT2), true);
        t.setPadding(dp(2), dp(10), 0, dp(4));
        return t;
    }

    private void paragraph(LinearLayout c, @StringRes int res, String role) {
        TextView t = RkViews.text(getContext(), getContext().getString(res), 14, RkUi.i(role), false);
        t.setPadding(0, dp(2), 0, 0);
        c.addView(t);
    }

    private void sign(LinearLayout c, boolean wide, String sign, @StringRes int res) {
        TextView t = RkViews.text(getContext(), sign, 14, RkUi.i(RkUi.C_FD_TAGS), true);
        t.setPadding(dp(11), 0, dp(11), 0);
        row(c, wide, t, res);
    }

    private void example(LinearLayout c, boolean wide, final Runnable onClose, final String example, @StringRes int res) {
        TextView t = new TextView(getContext());
        t.setText(example);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        Look.pill(t, false, 11, 4);
        t.setTextColor(RkUi.i(RkUi.C_FD_TAGS));
        Look.weight(t, true);
        t.setOnClickListener(v -> {
            onClose.run();
            setQuery(example);
        });
        row(c, wide, t, res);
    }

    private void row(LinearLayout c, boolean wide, View head, @StringRes int res) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(wide ? HORIZONTAL : VERTICAL);
        row.setGravity(wide ? Gravity.CENTER_VERTICAL : Gravity.START);
        row.setPadding(0, dp(3), 0, dp(3));
        LinearLayout box = new LinearLayout(getContext());
        box.addView(head, new LayoutParams(WRAP, WRAP));
        row.addView(box, new LayoutParams(wide ? dp(210) : MATCH, WRAP));
        LayoutParams lp = new LayoutParams(wide ? 0 : MATCH, WRAP, wide ? 1f : 0f);
        if (!wide) {
            lp.setMarginStart(dp(11));
            lp.topMargin = dp(2);
        }
        row.addView(RkViews.text(getContext(), getContext().getString(res), 14, RkUi.i(RkUi.C_DLG_TEXT), false), lp);
        c.addView(row, new LayoutParams(MATCH, WRAP));
    }

    /** A card with a title and ✕; what it holds scrolls when the room is short. */
    @SuppressLint("ViewConstructor")
    static final class Card extends LinearLayout {
        final ScrollView scroll;

        Card(@NonNull Context c, @NonNull String title, @Nullable String help, @NonNull View content,
             @NonNull final Runnable onClose) {
            super(c);
            setOrientation(VERTICAL);
            setClickable(true); // touches do not go through to what lies under the card
            setClipToOutline(true);
            setBackground(Look.box(c, RkViews.ground(), RkUi.i(RkUi.C_MENU_FRAME), 1.5f, 16));
            LinearLayout head = new LinearLayout(c);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(Look.dp(c, 14), Look.dp(c, 4), Look.dp(c, 4), 0);
            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(VERTICAL);
            texts.addView(RkViews.text(c, title, 19, RkUi.i(RkUi.C_DLG_TEXT), true));
            if (help != null) texts.addView(RkViews.text(c, help, 13, RkUi.i(RkUi.C_DLG_TEXT2), false));
            head.addView(texts, new LayoutParams(0, WRAP, 1f));
            ImageView x = Look.icon(c, R.drawable.rkd_fl_close, RkUi.i(RkUi.C_FD_TOOL));
            x.setPadding(Look.dp(c, 10), Look.dp(c, 10), Look.dp(c, 10), Look.dp(c, 10));
            x.setContentDescription(c.getString(R.string.rkd_fd_close));
            x.setOnClickListener(v -> onClose.run());
            head.addView(x, new LayoutParams(Look.dp(c, 44), Look.dp(c, 44)));
            addView(head, new LayoutParams(MATCH, WRAP));
            content.setPadding(Look.dp(c, 14), 0, Look.dp(c, 14), Look.dp(c, 14));
            scroll = new ScrollView(c);
            scroll.addView(content);
            addView(scroll, new LayoutParams(MATCH, 0, 1f));
        }
    }
}
