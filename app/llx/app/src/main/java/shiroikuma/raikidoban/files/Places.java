package shiroikuma.raikidoban.files;

import android.content.Context;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import androidx.annotation.NonNull;

import shiroikuma.raikidoban.LOG;
import net.pierrox.lightning_launcher_extreme.R;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Where the file dialog can go: the storages of the phone. */
final class Places {

    static final class Storage {
        final File root;
        final String name;

        Storage(File root, String name) {
            this.root = root;
            this.name = name;
        }
    }

    private Places() {
    }

    static boolean holds(@NonNull File root, @NonNull File f) {
        String r = root.getAbsolutePath();
        String p = f.getAbsolutePath();
        return p.equals(r) || p.startsWith(r.endsWith("/") ? r : r + "/");
    }

    /** The phone's own storage, then every card or stick that is in. */
    static List<Storage> storages(@NonNull Context c) {
        List<Storage> out = new ArrayList<>();
        File own = Environment.getExternalStorageDirectory();
        out.add(new Storage(own, c.getString(R.string.rkd_fd_internal)));
        StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
        File[] dirs = c.getExternalFilesDirs(null);
        if (dirs == null) return out;
        for (File d : dirs) {
            if (d == null) continue;
            int at = d.getAbsolutePath().indexOf("/Android/");
            if (at <= 0) continue;
            File root = new File(d.getAbsolutePath().substring(0, at));
            if (root.equals(own) || !root.isDirectory()) continue;
            String name = c.getString(R.string.rkd_fd_card);
            try {
                StorageVolume v = sm == null ? null : sm.getStorageVolume(root);
                if (v != null) name = v.getDescription(c);
            } catch (Exception e) {
                LOG.e(e);
            }
            out.add(new Storage(root, name));
        }
        return out;
    }

    /** The storage {@code f} lies in; the root of the file system when it is in none. */
    static Storage of(@NonNull Context c, @NonNull File f) {
        for (Storage s : storages(c)) if (holds(s.root, f)) return s;
        return new Storage(new File("/"), "/");
    }

    static File downloads() {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    }
}
