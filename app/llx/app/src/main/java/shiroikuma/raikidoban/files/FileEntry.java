package shiroikuma.raikidoban.files;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import net.pierrox.lightning_launcher_extreme.R;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** One entry of the file dialog's list, with everything the list shows of it — read off the main thread. */
final class FileEntry {

    /** What a search is narrowed to; every entry is of exactly one kind. */
    enum Kind {
        PICTURES, VIDEOS, AUDIO, DOCUMENTS, ARCHIVES, APPS, DIRECTORIES, OTHER
    }

    private static Set<String> set(String... s) {
        return new HashSet<>(Arrays.asList(s));
    }

    private static final Set<String> PICTURE = set("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif",
            "svg", "tif", "tiff");
    private static final Set<String> VIDEO = set("mp4", "mkv", "webm", "avi", "mov", "m4v", "3gp", "ts", "mpg", "mpeg");
    private static final Set<String> SOUND = set("mp3", "m4a", "ogg", "oga", "opus", "flac", "wav", "aac", "wma", "mid");
    private static final Set<String> PACKAGE = set("apk", "apks", "xapk", "apkm");
    private static final Set<String> ARCHIVE = set("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "jar");
    private static final Set<String> FONT = set("ttf", "otf", "ttc", "woff", "woff2");
    private static final Set<String> TEXT = set("txt", "md", "org", "csv", "tsv", "json", "jsonl", "xml", "html", "htm",
            "log", "tex", "yaml", "yml", "ini", "conf", "sh", "py", "java", "kt", "js", "css");
    private static final Set<String> DOCUMENT = set("doc", "docx", "odt", "rtf", "xls", "xlsx", "ods", "ppt", "pptx",
            "odp", "epub", "mobi", "azw", "azw3", "djvu", "djv", "fb2", "fbz", "cbz", "cbr", "cb7", "cbt");

    final File file;
    final String name;
    final String ext;
    final boolean dir;
    final long size;
    final long modified;
    final Kind kind;

    FileEntry(@NonNull File file) {
        this.file = file;
        this.name = file.getName();
        this.dir = file.isDirectory();
        int dot = name.lastIndexOf('.');
        this.ext = dir || dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        this.size = dir ? 0 : file.length();
        this.modified = file.lastModified();
        this.kind = dir ? Kind.DIRECTORIES : PICTURE.contains(ext) ? Kind.PICTURES : VIDEO.contains(ext) ? Kind.VIDEOS
                : SOUND.contains(ext) ? Kind.AUDIO : PACKAGE.contains(ext) ? Kind.APPS
                : ARCHIVE.contains(ext) ? Kind.ARCHIVES
                : ext.equals("pdf") || TEXT.contains(ext) || DOCUMENT.contains(ext) ? Kind.DOCUMENTS : Kind.OTHER;
    }

    static boolean isPictureOrVideo(@NonNull String ext) {
        return PICTURE.contains(ext) || VIDEO.contains(ext);
    }

    boolean hasPicture() {
        return kind == Kind.PICTURES && !ext.equals("svg") || kind == Kind.VIDEOS || ext.equals("apk");
    }

    @DrawableRes
    int icon() {
        if (kind == Kind.DOCUMENTS) return iconFor(ext);
        if (kind == Kind.OTHER) return iconFor(ext);
        return kindIcon(kind);
    }

    @DrawableRes
    static int iconFor(@NonNull String ext) {
        if (ext.equals("pdf")) return R.drawable.rkd_fd_pdf;
        if (FONT.contains(ext)) return R.drawable.rkd_fd_font;
        if (TEXT.contains(ext)) return R.drawable.rkd_fd_text;
        if (DOCUMENT.contains(ext)) return R.drawable.rkd_fd_document;
        return R.drawable.rkd_fd_file;
    }

    @DrawableRes
    static int kindIcon(@NonNull Kind kind) {
        switch (kind) {
            case PICTURES:
                return R.drawable.rkd_fd_picture;
            case VIDEOS:
                return R.drawable.rkd_fd_video;
            case AUDIO:
                return R.drawable.rkd_fd_sound;
            case DOCUMENTS:
                return R.drawable.rkd_fd_document;
            case ARCHIVES:
                return R.drawable.rkd_fd_archive;
            case APPS:
                return R.drawable.rkd_fd_app;
            case DIRECTORIES:
                return R.drawable.rkd_fd_directory;
            default:
                return R.drawable.rkd_fd_file;
        }
    }

    /** Sorts by one of the four orders; directories always come first. */
    static void sort(@NonNull List<FileEntry> list, @NonNull final String order) {
        final Comparator<FileEntry> byName = (x, y) -> {
            int c = x.name.compareToIgnoreCase(y.name);
            return c != 0 ? c : x.name.compareTo(y.name);
        };
        Collections.sort(list, (x, y) -> {
            if (x.dir != y.dir) return x.dir ? -1 : 1;
            int c = 0;
            if ("newest".equals(order)) c = Long.compare(y.modified, x.modified);
            else if ("largest".equals(order)) c = Long.compare(y.size, x.size);
            else if ("kind".equals(order)) c = x.ext.compareTo(y.ext);
            return c != 0 ? c : byName.compare(x, y);
        });
    }
}
