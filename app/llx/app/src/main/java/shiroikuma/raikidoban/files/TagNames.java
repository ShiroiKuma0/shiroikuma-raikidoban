package shiroikuma.raikidoban.files;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * The tags of a file name and the searches over them, in plain Java — no Android in this file, so that
 * it can be tested on the PC. Ported from 白い熊 書類管理 ({@code skui/SkTagNames.kt}), rule for rule:
 * all sister apps read names alike, so a rule is changed there first and carried over here.
 *
 * <p>白い熊 names files {@code Title (Author) -- [codes] (year) tags.ext}: everything after the LAST
 * " -- " and before the extension is the tag part. Tags are separated by blanks or commas; "_" is the
 * sign of a sub-tag ({@code dogs_ficek} is found by {@code dogs}); {@code [06][277]} is ONE code;
 * years are {@code (2023)}, {@code (2020~2023)}, {@code (2020~)}. Matching ignores case and the marks
 * above Latin letters, never those of Kana.
 */
public final class TagNames {

    public static final String SEPARATOR = " -- ";

    private static final Pattern BREAKS = Pattern.compile("[\\s,、\u3000]+");
    private static final Pattern MARKS = Pattern.compile("[\u0300-\u036F]+");

    private TagNames() {
    }

    /** Lower case and without the marks above Latin letters, so that “sumo” finds “Sumō”. */
    public static String fold(String text) {
        boolean ascii = true;
        for (int i = 0; i < text.length() && ascii; i++) ascii = text.charAt(i) < 0x80;
        if (ascii) return text.toLowerCase(Locale.ROOT);
        String bare = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        return Normalizer.normalize(bare, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    /** One tag is one word: what is inside it is joined by “-”. */
    static String clean(String tag) {
        return tag.trim().replaceAll("\\s+", "-").replace(",", "");
    }

    public static boolean isCode(String tag) {
        return tag.startsWith("[");
    }

    public static boolean isYear(String tag) {
        return Years.ofTag(tag) != null;
    }

    /** The tag itself and what stands before each “_” of it: {@code a_b_c}, {@code a_b}, {@code a}. */
    static List<String> heads(String tag) {
        List<String> heads = new ArrayList<>();
        heads.add(tag);
        int end = tag.lastIndexOf('_');
        while (end > 0) {
            heads.add(tag.substring(0, end));
            end = tag.lastIndexOf('_', end - 1);
        }
        return heads;
    }

    /** Whether the folded tag is {@code form}, or a sub-tag of it. */
    static boolean fits(String folded, String form) {
        return folded.equals(form) || (folded.length() > form.length() && folded.startsWith(form)
                && folded.charAt(form.length()) == '_');
    }

    private static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        for (String w : BREAKS.split(text)) if (!w.isEmpty()) out.add(w);
        return out;
    }

    // ---- years ---------------------------------------------------------------------------------

    /** A year, or a span of years; an open end is the least or the greatest number. */
    static final class Years {
        private static final Pattern SPAN = Pattern.compile("(\\d{4})?(?:\\s*([~\\-–〜～])\\s*(\\d{4})?)?");
        final int from;
        final int to;

        Years(int from, int to) {
            this.from = from;
            this.to = to;
        }

        boolean overlaps(Years o) {
            return from <= o.to && o.from <= to;
        }

        static Years ofTag(String tag) {
            return tag.length() > 2 && tag.startsWith("(") && tag.endsWith(")")
                    ? of(tag.substring(1, tag.length() - 1)) : null;
        }

        /** A term of a query: as a tag, or bare — 2019, 2019~2022, 2019~. */
        static Years ofTerm(String term) {
            Years y = ofTag(term);
            return y != null ? y : of(term);
        }

        private static Years of(String text) {
            Matcher m = SPAN.matcher(text);
            if (!m.matches()) return null;
            Integer first = m.group(1) == null ? null : Integer.valueOf(m.group(1));
            Integer last = m.group(3) == null ? null : Integer.valueOf(m.group(3));
            if (first == null && last == null) return null;
            if (m.group(2) == null) return new Years(first, first);
            Years y = new Years(first == null ? Integer.MIN_VALUE : first, last == null ? Integer.MAX_VALUE : last);
            return y.from <= y.to ? y : null;
        }
    }

    // ---- names ---------------------------------------------------------------------------------

    /** A file name taken apart, with what the search needs of it. */
    public static final class Name {
        final String name;
        final String base;
        public final List<String> tags;
        final String foldedBase;
        final List<String> foldedTags = new ArrayList<>();
        final List<Years> years = new ArrayList<>();

        public Name(String name) {
            this.name = name;
            String stem = name.substring(0, extensionStart(name));
            int at = stem.lastIndexOf(SEPARATOR);
            base = at < 0 ? stem : stem.substring(0, at);
            tags = at < 0 ? Collections.<String>emptyList() : words(stem.substring(at + SEPARATOR.length()));
            foldedBase = fold(base);
            for (String t : tags) {
                foldedTags.add(fold(t));
                Years y = Years.ofTag(t);
                if (y != null) years.add(y);
            }
        }

        /** Whether the name has this tag (folded), or a sub-tag of it. */
        public boolean hasTag(String form) {
            for (String t : foldedTags) if (fits(t, form)) return true;
            return false;
        }

        // At the last dot, when a short run of letters and digits with a letter in it follows — “v1.2”
        // at the end of a name is none; “.tar.gz” and its kin count as one.
        static int extensionStart(String name) {
            int dot = name.lastIndexOf('.');
            if (dot <= 0 || !isExtension(name, dot)) return name.length();
            int before = name.lastIndexOf('.', dot - 1);
            return before > 0 && dot - before == 4 && name.regionMatches(true, before, ".tar", 0, 4) ? before : dot;
        }

        private static boolean isExtension(String name, int dot) {
            int length = name.length() - dot - 1;
            if (length < 1 || length > 8) return false;
            boolean letter = false;
            for (int i = dot + 1; i < name.length(); i++) {
                char c = name.charAt(i);
                if (!Character.isLetterOrDigit(c)) return false;
                letter |= Character.isLetter(c);
            }
            return letter;
        }
    }

    // ---- the tag list ----------------------------------------------------------------------------

    /** One tag of the list: the form written into names, the other words that find it, its group. */
    public static final class Tag {
        public final String name;
        public final List<String> also;
        public final String group;

        Tag(String name, List<String> also, String group) {
            this.name = name;
            this.also = also;
            this.group = group;
        }
    }

    /** The tag list, an Org file: “* Group” headlines, “- 相撲 :: Sumō sumo” items. */
    public static List<Tag> parseList(String text) {
        String group = "";
        Map<String, Tag> out = new LinkedHashMap<>();
        for (String raw : text.split("\r?\n")) {
            String line = raw.trim();
            if (line.startsWith("* ") || line.startsWith("** ")) {
                group = line.replaceFirst("^\\*+", "").trim();
            } else if (line.startsWith("- ") || line.startsWith("+ ")) {
                String item = line.substring(2).trim();
                int sep = item.indexOf("::");
                String name = clean(sep < 0 ? item : item.substring(0, sep));
                List<String> also = sep < 0 ? Collections.<String>emptyList() : words(item.substring(sep + 2));
                if (!name.isEmpty() && !out.containsKey(name)) out.put(name, new Tag(name, also, group));
            }
        }
        return new ArrayList<>(out.values());
    }

    /** Every folded form that means the same as {@code term}: itself, and its tag's other words. */
    static Set<String> forms(List<Tag> list, String term) {
        String folded = fold(term);
        Set<String> forms = new LinkedHashSet<>();
        forms.add(folded);
        for (Tag tag : list) {
            List<String> own = new ArrayList<>();
            own.add(fold(tag.name));
            for (String w : tag.also) own.add(fold(w));
            if (own.contains(folded)) forms.addAll(own);
        }
        return forms;
    }

    // ---- the query -------------------------------------------------------------------------------

    /**
     * A search as it is typed, written like a name: {@code sumo -- [227] 2019 相撲}. All terms must fit;
     * {@code -term} must not; {@code a|b} is either; “ -- ” with nothing after it finds everything
     * tagged. Without “ -- ” the text is looked for in the whole name; as a regular expression the
     * whole query is one expression over the whole name.
     */
    public static final class Query {
        private static final Pattern DIVIDE = Pattern.compile("(?:^|\\s)--(?:\\s|$)");

        private static final class Choice {
            final Set<String> forms;
            final Years years;

            Choice(Set<String> forms, Years years) {
                this.forms = forms;
                this.years = years;
            }
        }

        private static final class Term {
            final boolean excludes;
            final List<Choice> choices = new ArrayList<>();

            Term(boolean excludes) {
                this.excludes = excludes;
            }
        }

        private Pattern expression;
        private String plain;
        private String base = "";
        private final List<Term> terms = new ArrayList<>();
        /** Why nothing can be found: a regular expression that cannot be read. */
        public String error;

        private Query() {
        }

        /** Where the last “ -- ” of a query stands, with the blanks beside it; null without one. */
        static int[] divider(String query) {
            Matcher m = DIVIDE.matcher(query);
            int[] at = null;
            while (m.find()) at = new int[]{m.start(), m.end()};
            return at;
        }

        public static Query parse(String text, boolean regex, List<Tag> list) {
            Query q = new Query();
            if (regex) {
                try {
                    q.expression = Pattern.compile(text, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                } catch (PatternSyntaxException e) {
                    q.error = e.getDescription() != null ? e.getDescription() : String.valueOf(e.getMessage());
                }
                return q;
            }
            int[] divide = divider(text);
            if (divide == null) {
                q.plain = fold(text);
                return q;
            }
            q.base = fold(text.substring(0, divide[0]).trim());
            for (String word : words(text.substring(divide[1]))) {
                if (word.equals("-")) continue;
                Term term = new Term(word.startsWith("-"));
                for (String c : (term.excludes ? word.substring(1) : word).split("\\|")) {
                    if (!c.isEmpty()) term.choices.add(choice(c, list));
                }
                if (!term.choices.isEmpty()) q.terms.add(term);
            }
            return q;
        }

        private static Choice choice(String text, List<Tag> list) {
            // A code is a whole tag, and nothing else: “[06]” is not “[06][277]”.
            if (isCode(text)) return new Choice(Collections.singleton(fold(text)), null);
            Years years = Years.ofTerm(text);
            // A bare number may also be a word tag (“1984”); a year in its parentheses is a year only.
            Set<String> forms = years != null && text.startsWith("(")
                    ? Collections.<String>emptySet() : forms(list, text);
            return new Choice(forms, years);
        }

        public boolean matches(String name) {
            if (error != null) return false;
            if (expression != null) return expression.matcher(name).find();
            if (plain != null) return fold(name).contains(plain);
            if (!name.contains(SEPARATOR)) return false;
            Name n = new Name(name);
            if (n.tags.isEmpty() || !n.foldedBase.contains(base)) return false;
            for (Term term : terms) {
                boolean any = false;
                for (Choice c : term.choices) any |= fits(n, c);
                if (any == term.excludes) return false;
            }
            return true;
        }

        private static boolean fits(Name n, Choice c) {
            for (String form : c.forms) if (n.hasTag(form)) return true;
            if (c.years != null) {
                for (Years y : n.years) if (y.overlaps(c.years)) return true;
            }
            return false;
        }
    }

    // ---- typing ----------------------------------------------------------------------------------

    /** What the tag help of the search field does to the query. */
    public static final class Typing {
        private static final String BLANKS = " \t,、\u3000";

        private Typing() {
        }

        private static String tagPart(String query) {
            int[] at = Query.divider(query);
            return at == null ? null : query.substring(at[1]);
        }

        private static String trimEnd(String s) {
            return s.replaceFirst("\\s+$", "");
        }

        /** The query with a “ -- ” in it, ready for a tag to be typed. */
        static String withDivider(String query) {
            if (Query.divider(query) != null) return query;
            return query.trim().isEmpty() ? "-- " : trimEnd(query) + SEPARATOR;
        }

        /** The word at the end of the tag part that is still being typed; empty after a blank. */
        static String word(String query) {
            String part = tagPart(query);
            if (part == null) return "";
            int at = part.length();
            while (at > 0 && BLANKS.indexOf(part.charAt(at - 1)) < 0) at--;
            String word = part.substring(at);
            if (word.startsWith("-")) word = word.substring(1);
            return word.substring(word.lastIndexOf('|') + 1);
        }

        /** The word being typed replaced by the whole tag, and a blank after it. */
        static String complete(String query, String tag) {
            String q = withDivider(query);
            String before = q.substring(0, q.length() - word(q).length());
            // right after the “--” a blank is still missing
            return before + (before.endsWith("--") ? " " : "") + tag + " ";
        }

        static List<String> terms(String query) {
            String part = tagPart(query);
            List<String> out = new ArrayList<>();
            if (part != null) {
                for (String w : words(part)) if (!w.equals("-")) out.add(w);
            }
            return out;
        }

        /** The terms, without “-” and “|”, that stand for {@code tag}: itself or a word of the list. */
        static List<String> termsOf(String query, String tag, List<Tag> list) {
            List<String> out = new ArrayList<>();
            String folded = fold(tag);
            for (String term : terms(query)) {
                if (term.startsWith("-") || term.indexOf('|') >= 0) continue;
                if (isCode(term) ? fold(term).equals(folded) : forms(list, term).contains(folded)) out.add(term);
            }
            return out;
        }

        static String add(String query, String tag) {
            return trimEnd(withDivider(query)) + " " + tag + " ";
        }

        static String remove(String query, Collection<String> gone) {
            int[] at = Query.divider(query);
            if (at == null) return query;
            StringBuilder sb = new StringBuilder(query.substring(0, at[0])).append(at[0] == 0 ? "-- " : SEPARATOR);
            for (String t : terms(query)) if (!gone.contains(t)) sb.append(t).append(' ');
            return sb.toString();
        }
    }

    // ---- counts ----------------------------------------------------------------------------------

    /** In how many names each code, year and word stands. */
    public static final class Counts {
        final Map<String, Integer> codes = new LinkedHashMap<>();
        final Map<String, Integer> years = new LinkedHashMap<>();
        final Map<String, Integer> words = new LinkedHashMap<>();
        int untagged;

        void add(Name name) {
            if (name.tags.isEmpty()) {
                untagged++;
                return;
            }
            // Each word once for a name: “a_b a_c” is one name with “a”, not two.
            Set<String> here = new LinkedHashSet<>();
            for (String tag : new LinkedHashSet<>(name.tags)) {
                if (isCode(tag)) inc(codes, tag);
                else if (isYear(tag)) inc(years, tag);
                else here.addAll(heads(tag));
            }
            for (String w : here) inc(words, w);
        }

        private static void inc(Map<String, Integer> m, String k) {
            Integer n = m.get(k);
            m.put(k, n == null ? 1 : n + 1);
        }

        /** The most used first; of equally used ones the earlier in the alphabet. */
        static LinkedHashMap<String, Integer> sorted(List<Map<String, Integer>> maps) {
            List<Map.Entry<String, Integer>> all = new ArrayList<>();
            for (Map<String, Integer> m : maps) all.addAll(m.entrySet());
            Collections.sort(all, (x, y) -> {
                int c = y.getValue().compareTo(x.getValue());
                return c != 0 ? c : String.CASE_INSENSITIVE_ORDER.compare(x.getKey(), y.getKey());
            });
            LinkedHashMap<String, Integer> out = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : all) out.put(e.getKey(), e.getValue());
            return out;
        }

        static LinkedHashMap<String, Integer> sorted(Map<String, Integer> m) {
            return sorted(Collections.singletonList(m));
        }

        @SafeVarargs
        static LinkedHashMap<String, Integer> together(Map<String, Integer>... maps) {
            return sorted(Arrays.asList(maps));
        }
    }
}
