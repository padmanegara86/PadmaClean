package id.padmanegara.padmaclean;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Logika pindai sampah. Basis kode: Antigravity (Gemini) 25 Des 2026,
 * diintegrasikan + diperbaiki FOX:
 * - package disesuaikan id.padmanegara.padmaclean
 * - cache aplikasi: hapus ISI folder cache saja, foldernya dipertahankan
 * - .thumbnails/cache pesan tetap masuk meski ekstensi gambar
 * - APK lama tidak dobel masuk kategori file besar
 * - cek canonical path wajib di dalam penyimpanan bersama sebelum hapus
 */
public class Scanner {

    public enum JunkCategory {
        APP_CACHE("Cache Aplikasi", true),
        CORPSE("Sisa Aplikasi Terhapus", true),
        EMPTY_FOLDER("Folder Kosong", true),
        TEMP_CACHE("File Sementara & Cache Pesan", true),
        OLD_APK("APK Lama di Unduhan", false),
        LARGE_FILE("File Besar (>50 MB)", false),
        DUPLICATE("File Duplikat", false);

        public final String title;
        public final boolean defaultSelected;

        JunkCategory(String t, boolean s) { this.title = t; this.defaultSelected = s; }
    }

    public static final class JunkItem {
        public final File file;
        public final JunkCategory category;
        public final long sizeBytes;
        public final boolean directory;
        public boolean selected;
        public String note;

        public JunkItem(File f, JunkCategory c, long size, boolean dir, String note) {
            this.file = f; this.category = c; this.sizeBytes = Math.max(0, size);
            this.directory = dir; this.selected = c.defaultSelected; this.note = note;
        }
    }

    public static final class DeleteResult {
        public final JunkItem item;
        public final boolean success;
        public final long freedBytes;

        public DeleteResult(JunkItem i, boolean ok, long bytes) {
            this.item = i; this.success = ok; this.freedBytes = bytes;
        }
    }

    public interface Callback {
        void onProgress(String status, int scannedFiles, long foundBytes);
        void onComplete(List<JunkItem> items);
        void onError(Exception e);
    }

    private static final int MAX_DEPTH = 6, MAX_FILES = 25000, DUP_MAX_FILES = 400;
    private static final long LARGE_BYTES = 50L * 1024 * 1024;
    private static final long DUP_MAX_SIZE = 100L * 1024 * 1024;
    private static final long OLD_LOG_MS = 7L * 24 * 3600 * 1000;
    private static final long OLD_APK_MS = 3L * 24 * 3600 * 1000;
    private static final Set<String> PROTECTED = new HashSet<>(Arrays.asList(
            "dcim", "pictures", "movies", "music", "documents", "download", "downloads",
            "alarms", "notifications", "ringtones", "podcasts", "audiobooks", "android"));
    private static final Set<String> MEDIA_DOC_EXT = new HashSet<>(Arrays.asList(
            "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "raw", "dng",
            "mp4", "mkv", "avi", "mov", "3gp", "webm", "wmv",
            "mp3", "m4a", "wav", "flac", "ogg", "aac", "opus",
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "odt",
            "zip", "rar", "7z"));

    private final Context ctx;
    private final String selfPkg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private volatile boolean safeOnly = false;
    private int scanned;
    private long foundBytes;

    public Scanner(Context context) {
        this.ctx = context.getApplicationContext();
        this.selfPkg = ctx.getPackageName();
    }

    public void cancel() { cancelled.set(true); }
    public void resetCancelled() { cancelled.set(false); }
    public boolean isCancelled() { return cancelled.get(); }

    public void startScan(Callback cb) { startScan(cb, false); }

    /** Pindai aman satu-tap: hanya kategori tercentang bawaan, tanpa
     *  menghash duplikat dan tanpa APK lama/file besar. */
    public void startScan(Callback cb, boolean safe) {
        safeOnly = safe;
        cancelled.set(false);
        exec.execute(() -> {
            try {
                scanned = 0; foundBytes = 0;
                File root = Environment.getExternalStorageDirectory();
                List<JunkItem> out = new ArrayList<>();
                Map<Long, List<File>> sizeGroups = new HashMap<>();
                scanAndroidDataAndObb(root, out, cb);
                walkStorage(root, root, 0, out, sizeGroups, cb, System.currentTimeMillis());
                if (!safeOnly && !cancelled.get()) scanDuplicates(sizeGroups, out, cb);
                if (!cancelled.get()) main.post(() -> cb.onComplete(out));
            } catch (Exception e) {
                main.post(() -> cb.onError(e));
            }
        });
    }

    private void scanAndroidDataAndObb(File root, List<JunkItem> out, Callback cb) {
        PackageManager pm = ctx.getPackageManager();
        for (String sub : new String[]{"Android/data", "Android/obb"}) {
            File base = new File(root, sub);
            if (!base.isDirectory() || isSymlink(base)) continue;
            File[] pkgs = base.listFiles();
            if (pkgs == null) continue;
            for (File d : pkgs) {
                if (cancelled.get() || scanned >= MAX_FILES) return;
                if (!d.isDirectory() || isSymlink(d)) continue;
                String pkg = d.getName();
                if (pkg.equals(selfPkg) || !pkg.contains(".")) continue;
                if (!isInstalled(pm, pkg)) {
                    addItem(out, new JunkItem(d, JunkCategory.CORPSE, dirSize(d, 0), true, sub + "/" + pkg));
                    report(cb, "Sisa aplikasi: " + pkg);
                    continue;
                }
                if ("Android/data".equals(sub)) {
                    for (String cName : new String[]{"cache", "code_cache"}) {
                        File cDir = new File(d, cName);
                        if (cDir.isDirectory() && !isSymlink(cDir)) {
                            long sz = dirSize(cDir, 0);
                            if (sz > 0) addItem(out, new JunkItem(cDir, JunkCategory.APP_CACHE, sz, true, pkg + "/" + cName));
                        }
                    }
                }
                report(cb, "Memindai " + sub + "/" + pkg);
            }
        }
    }

    private void walkStorage(File root, File dir, int depth, List<JunkItem> out,
                             Map<Long, List<File>> sizeGroups, Callback cb, long now) {
        if (cancelled.get() || depth > MAX_DEPTH || scanned >= MAX_FILES || isSymlink(dir)) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        String rel = relativeLower(root, dir);
        if (children.length == 0 && depth > 0 && !isProtected(root, dir) && !rel.startsWith("android/")) {
            addItem(out, new JunkItem(dir, JunkCategory.EMPTY_FOLDER, 0, true, "Folder kosong"));
            return;
        }
        boolean inDownload = rel.equals("download") || rel.startsWith("download/");
        boolean inThumb = rel.endsWith("/.thumbnails") || rel.contains("/.thumbnails/") || rel.equals(".thumbnails");
        boolean inMsgCache = (rel.contains("whatsapp") || rel.contains("telegram"))
                && (rel.endsWith("/cache") || rel.contains("/cache/"));
        for (File f : children) {
            if (cancelled.get() || scanned >= MAX_FILES) return;
            if (isSymlink(f)) continue;
            if (f.isDirectory()) {
                String name = f.getName().toLowerCase(Locale.ROOT);
                if (depth == 0 && name.equals("android")) continue;
                walkStorage(root, f, depth + 1, out, sizeGroups, cb, now);
            } else {
                scanned++;
                if (scanned % 250 == 0) report(cb, "Memindai: " + f.getName());
                long sz = f.length();
                if (sz <= 0) continue;
                String name = f.getName().toLowerCase(Locale.ROOT);
                String ext = extOf(name);
                boolean mediaOrDoc = MEDIA_DOC_EXT.contains(ext);
                // .thumbnails & cache pesan eksplisit boleh meski ekstensi gambar;
                // di luar itu foto/video/dokumen pengguna tidak pernah jadi sampah otomatis.
                if (inThumb || inMsgCache || (!mediaOrDoc && (name.endsWith(".tmp")
                        || (name.endsWith(".log") && now - f.lastModified() > OLD_LOG_MS)))) {
                    addItem(out, new JunkItem(f, JunkCategory.TEMP_CACHE, sz, false,
                            inMsgCache ? "Cache pesan" : (inThumb ? "Gambar mini" : ext)));
                    continue;
                }
                if (safeOnly) continue;
                boolean oldApk = inDownload && ext.equals("apk") && now - f.lastModified() > OLD_APK_MS;
                if (oldApk) {
                    addItem(out, new JunkItem(f, JunkCategory.OLD_APK, sz, false, "APK lebih dari 3 hari"));
                } else if (sz > LARGE_BYTES) {
                    addItem(out, new JunkItem(f, JunkCategory.LARGE_FILE, sz, false, "Ukuran >50 MB"));
                }
                if (!mediaOrDoc && sz <= DUP_MAX_SIZE && sz > 1024) {
                    sizeGroups.computeIfAbsent(sz, k -> new ArrayList<>()).add(f);
                }
            }
        }
    }

    private void scanDuplicates(Map<Long, List<File>> sizeGroups, List<JunkItem> out, Callback cb) {
        int hashed = 0;
        Map<String, List<File>> md5Groups = new HashMap<>();
        for (Map.Entry<Long, List<File>> e : sizeGroups.entrySet()) {
            if (e.getValue().size() < 2) continue;
            for (File f : e.getValue()) {
                if (cancelled.get() || hashed >= DUP_MAX_FILES) break;
                String h = md5(f);
                hashed++;
                if (h != null) md5Groups.computeIfAbsent(e.getKey() + ":" + h, k -> new ArrayList<>()).add(f);
                if (hashed % 20 == 0) report(cb, "Memeriksa duplikat: " + hashed);
            }
        }
        for (List<File> grp : md5Groups.values()) {
            if (grp.size() < 2) continue;
            String tag = "Grup " + grp.size() + " file sama persis";
            for (File f : grp) {
                addItem(out, new JunkItem(f, JunkCategory.DUPLICATE, f.length(), false, tag));
            }
        }
    }

    /** Hapus item tercentang secara lokal. Item yang gagal dikembalikan success=false
     *  agar pemanggil bisa mencoba jalur Shizuku untuk cache/corpse. */
    public List<DeleteResult> deleteSelected(List<JunkItem> items) {
        File root = Environment.getExternalStorageDirectory();
        List<DeleteResult> results = new ArrayList<>();
        for (JunkItem item : items) {
            if (cancelled.get()) break;
            if (!item.selected) continue;
            if (isSymlink(item.file) || isProtected(root, item.file)
                    || item.file.getAbsolutePath().contains("/" + selfPkg)
                    || !isInsideRoot(root, item.file)) {
                results.add(new DeleteResult(item, false, 0));
                continue;
            }
            long[] freed = {0};
            boolean ok;
            if (item.category == JunkCategory.APP_CACHE && item.file.isDirectory()) {
                // Hapus isi cache saja, folder cache dipertahankan.
                ok = true;
                File[] kids = item.file.listFiles();
                if (kids == null) ok = false;
                else for (File k : kids) if (!deleteSafe(root, k, freed)) ok = false;
            } else {
                ok = deleteSafe(root, item.file, freed);
            }
            results.add(new DeleteResult(item, ok, freed[0]));
        }
        return results;
    }

    private boolean deleteSafe(File root, File target, long[] freed) {
        if (target == null || !target.exists() || isSymlink(target)
                || isProtected(root, target) || !isInsideRoot(root, target)) return false;
        if (target.isDirectory()) {
            File[] kids = target.listFiles();
            if (kids != null) {
                for (File k : kids) {
                    if (!deleteSafe(root, k, freed)) return false;
                }
            }
            return target.delete();
        }
        long len = target.length();
        if (target.delete()) { freed[0] += len; return true; }
        return false;
    }

    private boolean isInsideRoot(File root, File f) {
        try {
            String rp = root.getCanonicalPath();
            String fp = f.getCanonicalPath();
            return fp.startsWith(rp + File.separator);
        } catch (Exception e) {
            return false;
        }
    }

    private long dirSize(File f, int depth) {
        if (depth > MAX_DEPTH || isSymlink(f) || cancelled.get()) return 0;
        if (f.isFile()) return f.length();
        File[] kids = f.listFiles();
        if (kids == null) return 0;
        long total = 0;
        for (File k : kids) total += dirSize(k, depth + 1);
        return total;
    }

    public boolean isInstalled(String pkg) {
        try { ctx.getPackageManager().getApplicationInfo(pkg, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private boolean isInstalled(PackageManager pm, String pkg) {
        try { pm.getApplicationInfo(pkg, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private boolean isProtected(File root, File f) {
        String rel = relativeLower(root, f);
        return rel.isEmpty() || PROTECTED.contains(rel);
    }

    private boolean isSymlink(File f) {
        try { return Files.isSymbolicLink(f.toPath()); }
        catch (Exception e) { return true; }
    }

    private String relativeLower(File root, File f) {
        String r = root.getAbsolutePath(), p = f.getAbsolutePath();
        if (p.equals(r)) return "";
        if (p.startsWith(r + File.separator)) return p.substring(r.length() + 1).toLowerCase(Locale.ROOT);
        return p.toLowerCase(Locale.ROOT);
    }

    private String extOf(String name) {
        int i = name.lastIndexOf('.');
        return (i >= 0 && i < name.length() - 1) ? name.substring(i + 1) : "";
    }

    private String md5(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancelled.get()) return null;
                md.update(buf, 0, n);
            }
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) { return null; }
    }

    private void addItem(List<JunkItem> out, JunkItem item) { out.add(item); foundBytes += item.sizeBytes; }

    private void report(Callback cb, String msg) {
        int s = scanned; long b = foundBytes;
        main.post(() -> cb.onProgress(msg, s, b));
    }

    public void shutdown() { cancel(); exec.shutdownNow(); }
}
