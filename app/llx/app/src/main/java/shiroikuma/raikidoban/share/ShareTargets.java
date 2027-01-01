package shiroikuma.raikidoban.share;

import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * The other apps' side of direct targets: the contract of the black-yellow-theme skill (“Direct targets
 * in another app”). Both actions are named in the manifest's queries.
 */
public final class ShareTargets {

    static final String ACTION_PICK = "shiroikuma.action.PICK_SHARE_DESTINATION";
    static final String ACTION_SEND_TO = "shiroikuma.action.SEND_TO_DESTINATION";
    static final String EXTRA_DESTINATION = "shiroikuma.extra.SHARE_DESTINATION";
    static final String EXTRA_LABEL = "shiroikuma.extra.SHARE_DESTINATION_LABEL";
    static final String EXTRA_ICON = "shiroikuma.extra.SHARE_DESTINATION_ICON";
    static final String EXTRA_PROTECTED = "shiroikuma.extra.SHARE_DESTINATION_PROTECTED";
    /** On the activity for {@link #ACTION_SEND_TO}: it takes EXTRA_TEXT without a file. */
    private static final String META_TEXT = "shiroikuma.share.TEXT";

    private static final long DAY = 24 * 3600 * 1000L;

    private ShareTargets() {
    }

    /** The apps that have destinations of their own to offer: package and name. */
    static Map<String, String> offering(@NonNull Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, String> out = new LinkedHashMap<>();
        for (ResolveInfo i : pm.queryIntentActivities(new Intent(ACTION_PICK), PackageManager.MATCH_DEFAULT_ONLY)) {
            if (i.activityInfo.exported && !i.activityInfo.packageName.equals(c.getPackageName())) {
                out.put(i.activityInfo.packageName, i.activityInfo.applicationInfo.loadLabel(pm).toString());
            }
        }
        return out;
    }

    /** The files an intent shares. */
    static ArrayList<Uri> files(@NonNull Intent send) {
        ArrayList<Uri> out = new ArrayList<>();
        Object stream = send.getExtras() == null ? null : send.getExtras().get(Intent.EXTRA_STREAM);
        if (stream instanceof Uri) {
            out.add((Uri) stream);
        } else if (stream instanceof List) {
            for (Object o : (List<?>) stream) if (o instanceof Uri) out.add((Uri) o);
        }
        return out;
    }

    /**
     * Whether there is something for a direct target. A mail with a fixed receiver counts when it carries a
     * file or a text: the target gets that alone, never the address. Only an empty mail has nothing.
     */
    static boolean hasContent(@NonNull Intent send) {
        if (!isAddressed(send) || !files(send).isEmpty()) return true;
        CharSequence text = send.getCharSequenceExtra(Intent.EXTRA_TEXT);
        return text != null && !text.toString().trim().isEmpty();
    }

    /**
     * The type the files go under. That of a mail is the letter's, so its files are asked for their own:
     * the one they share, else the one kind (“image/*”), else any.
     */
    @NonNull
    static String typeOf(@NonNull Context c, @NonNull Intent send, @NonNull List<Uri> files) {
        String said = send.getType();
        if (!isAddressed(send) && !"message/rfc822".equals(said)) return TextUtils.isEmpty(said) ? "*/*" : said;
        String type = null;
        for (Uri file : files) {
            String own = c.getContentResolver().getType(file);
            if (own == null || own.indexOf('/') < 0) return "*/*";
            if (type == null || type.equals(own)) type = own;
            else if (type.startsWith(own.substring(0, own.indexOf('/') + 1))) type = own.substring(0, own.indexOf('/')) + "/*";
            else return "*/*";
        }
        return type == null ? "*/*" : type;
    }

    /** A mail that is already addressed to someone; an empty address is none. */
    private static boolean isAddressed(@NonNull Intent send) {
        if (Intent.ACTION_SENDTO.equals(send.getAction())) return true;
        String[] to = send.getStringArrayExtra(Intent.EXTRA_EMAIL);
        if (to != null) for (String each : to) if (!TextUtils.isEmpty(each)) return true;
        return false;
    }

    /**
     * The intent that sends a text or an address as it is; null when the app does not say that it takes
     * one. The type in its intent filter tells nothing: some that name every type take files only.
     */
    @Nullable
    static Intent sendingText(@NonNull Context c, @NonNull ShareStore.Link link, @Nullable String subject, @NonNull String text) {
        Intent intent = new Intent(ACTION_SEND_TO).setPackage(link.app).setType("text/plain");
        for (ResolveInfo i : c.getPackageManager().queryIntentActivities(intent,
                PackageManager.MATCH_DEFAULT_ONLY | PackageManager.GET_META_DATA)) {
            if (!i.activityInfo.exported || i.activityInfo.metaData == null
                    || !i.activityInfo.metaData.getBoolean(META_TEXT)) continue;
            intent.setComponent(new ComponentName(i.activityInfo.packageName, i.activityInfo.name));
            intent.putExtra(EXTRA_DESTINATION, link.destination).putExtra(Intent.EXTRA_TEXT, text);
            if (!TextUtils.isEmpty(subject)) intent.putExtra(Intent.EXTRA_SUBJECT, subject);
            return intent;
        }
        return null;
    }

    /** The intent that sends files to the target at once; null when the app is gone. */
    @Nullable
    static Intent sending(@NonNull Context c, @NonNull ShareStore.Link link, @NonNull ArrayList<Uri> files, @NonNull String type) {
        // First the app's own small dialog over our screen, else its ordinary share.
        String share = files.size() > 1 ? Intent.ACTION_SEND_MULTIPLE : Intent.ACTION_SEND;
        for (String action : new String[]{ACTION_SEND_TO, share}) {
            Intent intent = new Intent(action).setPackage(link.app).setType(type);
            for (ResolveInfo i : c.getPackageManager().queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)) {
                if (!i.activityInfo.exported) continue;
                intent.setComponent(new ComponentName(i.activityInfo.packageName, i.activityInfo.name));
                intent.putExtra(EXTRA_DESTINATION, link.destination);
                if (files.size() > 1) intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, files);
                else intent.putExtra(Intent.EXTRA_STREAM, files.get(0));
                // The system fills the clip data for its own send actions only, and the right to read
                // goes by the clip data.
                ClipData clip = ClipData.newRawUri("", files.get(0));
                for (Uri file : files.subList(1, files.size())) clip.addItem(new ClipData.Item(file));
                intent.setClipData(clip);
                return intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
        }
        return null;
    }

    // ---- a text as a file ------------------------------------------------------------------------

    /** An address becomes a small page that leads to it, so that a tap opens it; other text stays text. */
    static File textFile(@NonNull Context c, @Nullable String title, @NonNull String text) throws IOException {
        String t = text.trim();
        boolean address = t.matches("(?i)https?://\\S+");
        String content = text;
        if (address) {
            String url = TextUtils.htmlEncode(t);
            String head = TextUtils.isEmpty(title) ? url : TextUtils.htmlEncode(title);
            content = "<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\"><title>" + head + "</title>"
                    + "<meta http-equiv=\"refresh\" content=\"0;url=" + url + "\"></head>\n<body><p>" + head
                    + "</p><p><a href=\"" + url + "\">" + url + "</a></p></body></html>\n";
        }
        String name = !TextUtils.isEmpty(title) ? title : address ? String.valueOf(Uri.parse(t).getHost()) : t.split("\n", 2)[0];
        File file = new File(outgoing(c), fileName(name) + (address ? ".html" : ".txt"));
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    /** What is left of a text as a file name: one line, at most 60 characters and 180 bytes. */
    static String fileName(@NonNull String text) {
        String clean = text.replaceAll("[\\p{Cntrl}/\\\\:*?\"<>|]+", " ").replaceAll("\\s+", " ").trim();
        StringBuilder name = new StringBuilder();
        int bytes = 0;
        for (int i = 0, n = 0; i < clean.length() && n < 60; n++) {
            int cp = clean.codePointAt(i);
            bytes += cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4;
            if (bytes > 180) break;
            name.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        String out = name.toString().replaceAll("^[. ]+|[. ]+$", "");
        return out.isEmpty() ? "白い熊 雷起動盤" : out;
    }

    /** A new directory in the cache for a file on its way; those of earlier days are cleared away. */
    private static File outgoing(Context c) throws IOException {
        File root = new File(c.getCacheDir(), "share");
        long now = System.currentTimeMillis();
        File[] old = root.listFiles();
        if (old != null) {
            for (File d : old) {
                if (now - d.lastModified() <= DAY) continue;
                File[] files = d.listFiles();
                if (files != null) for (File f : files) f.delete();
                d.delete();
            }
        }
        File dir = new File(root, String.valueOf(now));
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException(dir.getPath());
        return dir;
    }

    public static ArrayList<Uri> uri(@NonNull Context c, @NonNull File file) {
        ArrayList<Uri> list = new ArrayList<>();
        list.add(FileProvider.getUriForFile(c, c.getPackageName() + ".provider", file));
        return list;
    }
}
