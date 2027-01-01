package shiroikuma.raikidoban.files;

import android.os.Handler;
import android.os.Looper;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * One search of a directory tree: walked once, filtered many times (ported from 白い熊 書類管理,
 * {@code SkSearchSession}). The names under the directory are kept in memory while the search is open;
 * every further key and chip filters that list. Results appear while the walk is still running.
 * Nothing here runs on the main thread; what is found is handed over there.
 */
final class SearchSession {

    static final String CHIP_KIND = "k:";
    static final String CHIP_TAG = "t:";
    static final String CHIP_UNTAGGED = "u";

    /** A line of the list: an entry, or the heading of what was found in one directory. */
    static final class Item {
        @Nullable
        final FileEntry entry;
        final File directory;
        final String label;
        final int count;

        Item(@NonNull FileEntry entry) {
            this.entry = entry;
            this.directory = null;
            this.label = null;
            this.count = 0;
        }

        Item(@NonNull File directory, @NonNull String label, int count) {
            this.entry = null;
            this.directory = directory;
            this.label = label;
            this.count = count;
        }
    }

    /** What was found, counted. The kinds are counted before a kind narrows: they are the shares of the bar. */
    static final class Result {
        final List<Item> items = new ArrayList<>();
        int found;
        int total;
        boolean done;
        String error;
        final Map<FileEntry.Kind, Integer> kinds = new EnumMap<>(FileEntry.Kind.class);
        LinkedHashMap<String, Integer> codes = new LinkedHashMap<>();
        LinkedHashMap<String, Integer> years = new LinkedHashMap<>();
        LinkedHashMap<String, Integer> words = new LinkedHashMap<>();
        int untagged;
    }

    /** The tags of all names under the directory, whatever is looked for: the most used first. */
    static final class AllTags {
        LinkedHashMap<String, Integer> codes = new LinkedHashMap<>();
        LinkedHashMap<String, Integer> years = new LinkedHashMap<>();
        LinkedHashMap<String, Integer> words = new LinkedHashMap<>();
        /** The three together. */
        LinkedHashMap<String, Integer> all = new LinkedHashMap<>();
        boolean done;
    }

    interface Listener {
        void onResult(@NonNull Result result);

        void onAllTags(@NonNull AllTags tags);
    }

    private static final class Spec {
        final TagNames.Query query;
        final Set<String> chips;
        final String order;

        Spec(TagNames.Query query, Set<String> chips, String order) {
            this.query = query;
            this.chips = chips;
            this.order = order;
        }
    }

    private static final long PUBLISH_MILLIS = 400;

    private final File root;
    private final boolean hidden;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService filter = Executors.newSingleThreadExecutor();
    private volatile boolean closed;
    private volatile int wanted;

    // The walked tree, appended to by the walk under the lock.
    private final Object lock = new Object();
    private final List<File> files = new ArrayList<>();
    private boolean walked;

    // Everything below belongs to the filter thread.
    private Spec spec;
    private int running = -1;
    private int scanned;
    private List<FileEntry> found = new ArrayList<>();
    private TagNames.Counts counts = new TagNames.Counts();
    private Map<FileEntry.Kind, Integer> kinds = new EnumMap<>(FileEntry.Kind.class);
    private final Map<File, FileEntry> entries = new HashMap<>();
    private int counted;
    private boolean allDone;
    private final TagNames.Counts all = new TagNames.Counts();

    SearchSession(@NonNull File root, boolean hidden, @NonNull Listener listener) {
        this.root = root;
        this.hidden = hidden;
        this.listener = listener;
        Thread walk = new Thread(this::walk, "rkd-fd-walk");
        walk.setPriority(Thread.MIN_PRIORITY + 2);
        walk.start();
    }

    /** Look for this from now on; a null query looks for nothing (the tags are counted all the same). */
    void search(@Nullable final TagNames.Query query, @NonNull final Set<String> chips, @NonNull final String order) {
        final int id = ++wanted;
        post(() -> {
            spec = query == null ? null : new Spec(query, chips, order);
            running = id;
            scanned = 0;
            found = new ArrayList<>();
            counts = new TagNames.Counts();
            kinds = new EnumMap<>(FileEntry.Kind.class);
            advance();
        });
    }

    void close() {
        closed = true;
        filter.shutdownNow();
    }

    private void post(Runnable r) {
        if (closed) return;
        try {
            filter.execute(r);
        } catch (RejectedExecutionException e) {
            // closed in between
        }
    }

    private void walk() {
        ArrayDeque<File> open = new ArrayDeque<>();
        open.add(root);
        List<File> batch = new ArrayList<>();
        long last = System.currentTimeMillis();
        while (!open.isEmpty() && !closed) {
            File[] children = open.poll().listFiles();
            if (children == null) continue;
            for (File f : children) {
                if (!hidden && f.getName().startsWith(".")) continue;
                batch.add(f);
                if (f.isDirectory() && !isLink(f)) open.add(f);
            }
            if (System.currentTimeMillis() - last >= PUBLISH_MILLIS) {
                last = System.currentTimeMillis();
                hand(batch, false);
            }
        }
        hand(batch, true);
    }

    /** A link is found by its name but not gone into: it can lead back up, and the walk would never end. */
    private static boolean isLink(File f) {
        try {
            return OsConstants.S_ISLNK(Os.lstat(f.getPath()).st_mode);
        } catch (ErrnoException e) {
            return true;
        }
    }

    private void hand(List<File> batch, boolean done) {
        synchronized (lock) {
            files.addAll(batch);
            walked = done;
        }
        batch.clear();
        post(this::advance);
    }

    private boolean stale() {
        return closed || running != wanted;
    }

    // Filters the names that came since the last time, and hands over what there is.
    private void advance() {
        countAllTags();
        if (spec == null || stale()) return;
        List<File> fresh;
        boolean done;
        synchronized (lock) {
            fresh = new ArrayList<>(files.subList(scanned, files.size()));
            done = walked;
        }
        String kindChip = null;
        List<String> tagChips = new ArrayList<>();
        for (String c : spec.chips) {
            if (c.startsWith(CHIP_KIND)) kindChip = c.substring(CHIP_KIND.length());
            else if (c.startsWith(CHIP_TAG)) tagChips.add(TagNames.fold(c.substring(CHIP_TAG.length())));
        }
        boolean untagged = spec.chips.contains(CHIP_UNTAGGED);
        int i = 0;
        for (File f : fresh) {
            if ((i++ & 0xFF) == 0 && stale()) return;
            if (!spec.query.matches(f.getName())) continue;
            TagNames.Name name = new TagNames.Name(f.getName());
            if (untagged && !name.tags.isEmpty()) continue;
            boolean fits = true;
            for (String t : tagChips) fits &= name.hasTag(t);
            if (!fits) continue;
            FileEntry e = entries.get(f);
            if (e == null) {
                e = new FileEntry(f);
                entries.put(f, e);
            }
            Integer n = kinds.get(e.kind);
            kinds.put(e.kind, n == null ? 1 : n + 1);
            if (kindChip != null && !kindChip.equals(e.kind.name())) continue;
            found.add(e);
            counts.add(name);
        }
        scanned += fresh.size();
        final Result r = new Result();
        r.found = found.size();
        r.total = scanned;
        r.done = done;
        r.error = spec.query.error;
        r.kinds.putAll(kinds);
        r.codes = TagNames.Counts.sorted(counts.codes);
        r.years = TagNames.Counts.sorted(counts.years);
        r.words = TagNames.Counts.sorted(counts.words);
        r.untagged = counts.untagged;
        group(r.items);
        final int id = running;
        main.post(() -> {
            if (!closed && id == wanted) listener.onResult(r);
        });
    }

    // Grouped by directory: a heading with the directory and its count, then its entries.
    private void group(List<Item> out) {
        Map<File, List<FileEntry>> groups = new HashMap<>();
        for (FileEntry e : found) {
            File parent = e.file.getParentFile();
            List<FileEntry> g = groups.get(parent);
            if (g == null) {
                g = new ArrayList<>();
                groups.put(parent, g);
            }
            g.add(e);
        }
        List<Item> heads = new ArrayList<>();
        for (Map.Entry<File, List<FileEntry>> g : groups.entrySet()) {
            heads.add(new Item(g.getKey(), label(g.getKey()), g.getValue().size()));
        }
        Collections.sort(heads, (x, y) -> String.CASE_INSENSITIVE_ORDER.compare(x.label, y.label));
        for (Item head : heads) {
            out.add(head);
            List<FileEntry> g = groups.get(head.directory);
            FileEntry.sort(g, spec.order);
            for (FileEntry e : g) out.add(new Item(e));
        }
    }

    private String label(File directory) {
        String base = root.getAbsolutePath();
        String path = directory.getAbsolutePath();
        String rel = path.length() > base.length() && path.startsWith(base) ? path.substring(base.length()) : "";
        StringBuilder sb = new StringBuilder();
        for (String part : rel.split("/")) if (!part.isEmpty()) sb.append(sb.length() > 0 ? " / " : "/ ").append(part);
        return sb.length() == 0 ? "/" : sb.toString();
    }

    private void countAllTags() {
        if (allDone) return;
        List<File> fresh;
        synchronized (lock) {
            fresh = new ArrayList<>(files.subList(counted, files.size()));
            allDone = walked;
        }
        counted += fresh.size();
        for (File f : fresh) {
            if (f.getName().contains(TagNames.SEPARATOR)) all.add(new TagNames.Name(f.getName()));
        }
        final AllTags t = new AllTags();
        t.codes = TagNames.Counts.sorted(all.codes);
        t.years = TagNames.Counts.sorted(all.years);
        t.words = TagNames.Counts.sorted(all.words);
        t.all = TagNames.Counts.together(all.codes, all.years, all.words);
        t.done = allDone;
        main.post(() -> {
            if (!closed) listener.onAllTags(t);
        });
    }
}
