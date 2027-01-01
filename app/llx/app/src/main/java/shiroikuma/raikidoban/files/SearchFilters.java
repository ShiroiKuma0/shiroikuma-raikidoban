package shiroikuma.raikidoban.files;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import net.pierrox.lightning_launcher_extreme.R;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import shiroikuma.raikidoban.RkUi;
import shiroikuma.raikidoban.filter.FilterHead;
import shiroikuma.raikidoban.filter.FilterLookPrefs;
import shiroikuma.raikidoban.filter.FilterModel;

/**
 * The filters of the file dialog's search, for the house {@link FilterHead} (ported from 白い熊 書類管理,
 * {@code SkSearchFilters.kt}): the kinds of file as the exclusive states, then one line each for codes,
 * years and tags — what was found, the most used first. A chip that is on or pinned is always there, else
 * it could not be switched off.
 */
final class SearchFilters {

    /** The screen key — stored (pins, open state): never rename. */
    static final String SCREEN = "files";
    /** Chips of one line: the most used; the rest is reached by typing. */
    private static final int CHIPS_MOST = 80;

    private SearchFilters() {
    }

    @NonNull
    static FilterModel model(@NonNull Context c, @Nullable SearchSession.Result r, @NonNull Set<String> on) {
        if (r == null) r = new SearchSession.Result();
        FilterModel m = new FilterModel();
        m.found = r.found;
        m.total = r.total;
        m.stateLabel = c.getString(R.string.rkd_fd_group_kind);
        m.allColor = RkUi.i(RkUi.C_FL_BASE);
        for (String chip : on) if (chip.startsWith(SearchSession.CHIP_KIND)) m.chosenState = chip;
        List<String> pins = FilterLookPrefs.pins(c, SCREEN);
        for (FileEntry.Kind k : FileEntry.Kind.values()) {
            String id = SearchSession.CHIP_KIND + k.name();
            Integer n = r.kinds.get(k);
            boolean pinned = pins != null && pins.contains(FilterLookPrefs.pin(FilterHead.GROUP_STATE, id));
            if (n == null && !id.equals(m.chosenState) && !pinned) continue;
            m.states.add(new FilterModel.State(id, c.getString(label(k)), FileEntry.kindIcon(k), RkUi.i(colour(k)),
                    n == null ? 0 : n));
        }
        group(c, m, "codes", R.string.rkd_fd_codes, R.drawable.rkd_fd_code, RkUi.C_FL_ORANGE, r.codes, on, pins, -1);
        group(c, m, "years", R.string.rkd_fd_years, R.drawable.rkd_fd_year, RkUi.C_FL_GREEN, r.years, on, pins, -1);
        group(c, m, "tags", R.string.rkd_fd_mode_tags, R.drawable.rkd_fd_tag, RkUi.C_FD_TAGS, r.words, on, pins,
                r.untagged);
        return m;
    }

    private static void group(Context c, FilterModel m, String id, @StringRes int label, int icon, String role,
                              Map<String, Integer> counts, Set<String> on, @Nullable List<String> pins, int untagged) {
        int ink = RkUi.i(role);
        FilterModel.Group g = new FilterModel.Group(id, c.getString(label), icon, ink);
        if (untagged > 0 || id.equals("tags") && on.contains(SearchSession.CHIP_UNTAGGED)) {
            FilterModel.Chip chip = new FilterModel.Chip(SearchSession.CHIP_UNTAGGED, c.getString(R.string.rkd_fd_untagged),
                    icon, ink).count(untagged).on(on.contains(SearchSession.CHIP_UNTAGGED))
                    .help(c.getString(R.string.rkd_fd_untagged_help));
            chip.movable = false;
            g.add(chip);
        }
        Set<String> tags = new LinkedHashSet<>();
        for (String t : counts.keySet()) if (tags.size() < CHIPS_MOST) tags.add(t);
        for (String chip : on) {
            if (!chip.startsWith(SearchSession.CHIP_TAG)) continue;
            String t = chip.substring(SearchSession.CHIP_TAG.length());
            if (id.equals(TagNames.isCode(t) ? "codes" : TagNames.isYear(t) ? "years" : "tags")) tags.add(t);
        }
        if (pins != null) {
            String prefix = FilterLookPrefs.pin(id, SearchSession.CHIP_TAG);
            for (String p : pins) if (p.startsWith(prefix)) tags.add(p.substring(prefix.length()));
        }
        for (String t : tags) {
            Integer n = counts.get(t);
            FilterModel.Chip chip = new FilterModel.Chip(SearchSession.CHIP_TAG + t, t, icon, ink).count(n == null ? 0 : n)
                    .on(on.contains(SearchSession.CHIP_TAG + t)).help(c.getString(R.string.rkd_fd_tag_help, t));
            // what was found, the most used first: the order is not one to set
            chip.movable = false;
            g.add(chip);
        }
        if (!g.chips.isEmpty()) m.groups.add(g);
    }

    @StringRes
    private static int label(FileEntry.Kind k) {
        switch (k) {
            case PICTURES:
                return R.string.rkd_fd_kind_pictures;
            case VIDEOS:
                return R.string.rkd_fd_kind_videos;
            case AUDIO:
                return R.string.rkd_fd_kind_audio;
            case DOCUMENTS:
                return R.string.rkd_fd_kind_documents;
            case ARCHIVES:
                return R.string.rkd_fd_kind_archives;
            case APPS:
                return R.string.rkd_fd_kind_apps;
            case DIRECTORIES:
                return R.string.rkd_fd_kind_directories;
            default:
                return R.string.rkd_fd_kind_other;
        }
    }

    private static String colour(FileEntry.Kind k) {
        switch (k) {
            case PICTURES:
                return RkUi.C_FL_ROSE;
            case VIDEOS:
                return RkUi.C_FL_VIOLET;
            case AUDIO:
                return RkUi.C_FL_ORANGE;
            case DOCUMENTS:
                return RkUi.C_FL_LIGHT_BLUE;
            case ARCHIVES:
                return RkUi.C_FL_RED;
            case APPS:
                return RkUi.C_FL_GREEN;
            case DIRECTORIES:
                return RkUi.C_FL_BLUE;
            default:
                return RkUi.C_FL_BASE;
        }
    }
}
