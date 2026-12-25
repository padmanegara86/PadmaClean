package id.padmanegara.padmaclean;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

/**
 * Integrasi Shizuku 13.1.5. API diverifikasi FOX dari jar asli (javap):
 * pingBinder/checkSelfPermission/requestPermission/listener/bindUserService ada;
 * Shizuku.newProcess TIDAK ada di versi ini, jadi shell lewat UserService AIDL.
 *
 * Keamanan: hanya perintah yang dirancang di kelas ini yang bisa jalan.
 * Nama paket divalidasi regex, path rm divalidasi pola cache/corpse persis,
 * semua argumen di-single-quote. Tidak ada rm bebas dari input pengguna.
 */
public class ShizukuHelper {

    public interface ExecCallback {
        void onResult(boolean ok, int exitCode, String output);
    }

    public interface StatusListener {
        void onStatusChanged();
    }

    private static final int REQ_PERMISSION = 1001;
    private static final Pattern PKG_PATTERN =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$");
    private static final Pattern CACHE_PATH_PATTERN = Pattern.compile(
            "^/storage/emulated/0/Android/data/[a-zA-Z][a-zA-Z0-9_.]*/(cache|code_cache)$");
    private static final Pattern CORPSE_PATH_PATTERN = Pattern.compile(
            "^/storage/emulated/0/Android/(data|obb)/[a-zA-Z][a-zA-Z0-9_.]*$");

    // v1.5: routing mode akses. 0=Otomatis, 1=Shizuku, 2=Root.
    // Satu permukaan perintah terdesain di kelas ini; RootShell hanya
    // menerima perintah yang sudah lolos validasi di sini.
    public static volatile int accessMode = 0;
    public static volatile RootShell rootShell;

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private IShellService service;
    private boolean binding;

    private static final class Pending {
        final String cmd;
        final ExecCallback cb;

        Pending(String cmd, ExecCallback cb) { this.cmd = cmd; this.cb = cb; }
    }

    private final Queue<Pending> pending = new ArrayDeque<>();
    private StatusListener statusListener;

    private final Shizuku.OnBinderReceivedListener binderReceived = this::notifyStatus;
    private final Shizuku.OnBinderDeadListener binderDead = () -> {
        service = null;
        binding = false;
        failPending("Shizuku berhenti di tengah jalan.");
        notifyStatus();
    };
    private final Shizuku.OnRequestPermissionResultListener permissionResult =
            (requestCode, grantResult) -> notifyStatus();

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = IShellService.Stub.asInterface(binder);
            binding = false;
            Pending p;
            while ((p = pending.poll()) != null) runExec(p.cmd, p.cb);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            binding = false;
            failPending("Layanan Shizuku terputus.");
        }
    };

    public ShizukuHelper(Context context) {
        this.ctx = context.getApplicationContext();
        // Anti-mental: kegagalan inisialisasi Shizuku tidak boleh menjatuhkan
        // aplikasi (v1.0 mental persis di jalur ini). Catat, lalu lanjut
        // dengan status "tidak aktif".
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceived, main);
            Shizuku.addBinderDeadListener(binderDead, main);
            Shizuku.addRequestPermissionResultListener(permissionResult, main);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("ShizukuHelper.init", t);
        }
    }

    public void setStatusListener(StatusListener l) { this.statusListener = l; }

    private void notifyStatus() {
        main.post(() -> { if (statusListener != null) statusListener.onStatusChanged(); });
    }

    public boolean isBinderAlive() {
        try { return Shizuku.pingBinder(); } catch (Throwable t) { return false; }
    }

    public boolean hasPermission() {
        try {
            return isBinderAlive()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean isReady() { return hasPermission(); }

    public boolean isShizukuAppInstalled() {
        try {
            ctx.getPackageManager().getApplicationInfo("moe.shizuku.privileged.api", 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Minta izin Shizuku. Mengembalikan false bila binder tidak hidup. */
    public boolean requestPermission() {
        if (!isBinderAlive()) return false;
        if (hasPermission()) { notifyStatus(); return true; }
        try {
            Shizuku.requestPermission(REQ_PERMISSION);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public void destroy() {
        failPending("Layanan mode kuat ditutup.");
        try {
            Shizuku.removeBinderReceivedListener(binderReceived);
            Shizuku.removeBinderDeadListener(binderDead);
            Shizuku.removeRequestPermissionResultListener(permissionResult);
        } catch (Throwable ignored) {
        }
        try {
            Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                    new ComponentName(ctx.getPackageName(), ShellService.class.getName()))
                    .daemon(false).processNameSuffix("shell")
                    .debuggable(false).version(1);
            Shizuku.unbindUserService(args, connection, true);
        } catch (Throwable ignored) {
        }
        service = null;
        binding = false;
    }

    // ---- Eksekusi shell lewat UserService ----

    private void exec(String cmd, ExecCallback cb) {
        RootShell root = rootShell;
        if (accessMode == 2 || (accessMode == 0 && !isReady()
                && root != null && root.isGranted())) {
            if (root == null) {
                main.post(() -> cb.onResult(false, -1,
                        "Root tidak aktif atau izin belum diberikan."));
            } else {
                root.exec(cmd, cb);
            }
            return;
        }
        if (!isReady()) {
            main.post(() -> cb.onResult(false, -1, "Shizuku tidak aktif atau izin belum diberikan."));
            return;
        }
        if (service != null && service.asBinder().isBinderAlive()) {
            runExec(cmd, cb);
        } else {
            service = null;
            pending.add(new Pending(cmd, cb));
            bindService(cb);
        }
    }

    private void failPending(String msg) {
        Pending p;
        while ((p = pending.poll()) != null) {
            ExecCallback cb = p.cb;
            main.post(() -> cb.onResult(false, -1, msg));
        }
    }

    private void runExec(String cmd, ExecCallback cb) {
        final IShellService svc = service;
        if (svc == null) {
            main.post(() -> cb.onResult(false, -1, "Layanan Shizuku belum terhubung."));
            return;
        }
        new Thread(() -> {
            try {
                String raw = svc.exec(cmd);
                int exit = -1;
                String output = raw == null ? "" : raw;
                if (output.startsWith("EXIT:")) {
                    int nl = output.indexOf('\n');
                    try { exit = Integer.parseInt(output.substring(5, nl).trim()); }
                    catch (Exception ignored) { }
                    output = nl >= 0 ? output.substring(nl + 1) : "";
                }
                final int e = exit;
                final String o = output;
                main.post(() -> cb.onResult(e == 0, e, o));
            } catch (Exception ex) {
                service = null;
                main.post(() -> cb.onResult(false, -1, String.valueOf(ex.getMessage())));
            }
        }).start();
    }

    private void bindService(ExecCallback cb) {
        if (binding) return;
        binding = true;
        try {
            Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                    new ComponentName(ctx.getPackageName(), ShellService.class.getName()))
                    .daemon(false)
                    .processNameSuffix("shell")
                    .debuggable(false)
                    .version(1);
            Shizuku.bindUserService(args, connection);
            // Bind tanpa timeout bisa menggantungkan semua callback
            // (UI busy selamanya). 15 detik: gagalkan antrean.
            main.postDelayed(() -> {
                if (binding && service == null) {
                    binding = false;
                    failPending("Layanan Shizuku tidak merespons.");
                }
            }, 15_000);
        } catch (Throwable t) {
            binding = false;
            failPending("Gagal menghubungkan layanan Shizuku: " + t.getMessage());
        }
    }

    // ---- Perintah yang dirancang (satu-satunya yang boleh jalan) ----

    /** Bersihkan cache SEMUA aplikasi: pm trim-caches. */
    public void trimCaches(long bytes, ExecCallback cb) {
        if (bytes <= 0) bytes = 999_999_999_999L;
        exec("pm trim-caches " + bytes, cb);
    }

    /** Hapus cache satu aplikasi saja. Tidak pernah fallback ke pm clear penuh. */
    public void clearAppCache(String pkg, ExecCallback cb) {
        if (!isValidPkg(pkg)) {
            main.post(() -> cb.onResult(false, -1, "Nama paket tidak valid."));
            return;
        }
        exec("pm clear --cache-only " + quote(pkg), cb);
    }

    public void forceStop(String pkg, ExecCallback cb) {
        if (!isValidPkg(pkg)) {
            main.post(() -> cb.onResult(false, -1, "Nama paket tidak valid."));
            return;
        }
        exec("am force-stop " + quote(pkg), cb);
    }

    /** Hapus isi folder cache aplikasi di penyimpanan bersama (folder dipertahankan). */
    public void deleteCacheContents(String path, ExecCallback cb) {
        if (path == null || !CACHE_PATH_PATTERN.matcher(path).matches()) {
            main.post(() -> cb.onResult(false, -1, "Jalur cache tidak valid, ditolak."));
            return;
        }
        exec("rm -rf " + quote(path) + "/* " + quote(path) + "/.[!.]* 2>/dev/null; echo selesai", cb);
    }

    /** Hapus folder corpse sisa aplikasi terhapus. */
    public void deleteCorpse(String path, ExecCallback cb) {
        if (path == null || !CORPSE_PATH_PATTERN.matcher(path).matches()) {
            main.post(() -> cb.onResult(false, -1, "Jalur sisa aplikasi tidak valid, ditolak."));
            return;
        }
        exec("rm -rf " + quote(path), cb);
    }

    /**
     * Pindai Android/data + Android/obb lewat shell (Android 11+ membatasi
     * akses File langsung ke folder ini meski izin semua file diberikan).
     * Output per baris: data|<pkg>|<cacheKB>|<codeCacheKB> dan obb|<pkg>|<totalKB>
     */
    public void scanAndroidDirs(ExecCallback cb) {
        String script =
                "for d in /storage/emulated/0/Android/data/*; do [ -d \"$d\" ] || continue; " +
                "c=$(du -sk \"$d/cache\" 2>/dev/null | cut -f1); " +
                "cc=$(du -sk \"$d/code_cache\" 2>/dev/null | cut -f1); " +
                "t=$(du -sk \"$d\" 2>/dev/null | cut -f1); " +
                "echo \"data|$(basename \"$d\")|${c:-0}|${cc:-0}|${t:-0}\"; done; " +
                "for d in /storage/emulated/0/Android/obb/*; do [ -d \"$d\" ] || continue; " +
                "t=$(du -sk \"$d\" 2>/dev/null | cut -f1); " +
                "echo \"obb|$(basename \"$d\")|${t:-0}\"; done";
        exec(script, cb);
    }

    // ---- Perintah Boost v1.2 (semua terdesain, tervalidasi) ----

    /** Bunuh proses latar/cache semua aplikasi (bukan force-stop). */
    public void killAllBackground(ExecCallback cb) {
        exec("cmd activity kill-all", cb);
    }

    /** Penggunaan CPU per proses dari sistem, untuk daftar aplikasi terberat. */
    public void dumpsysCpuinfo(ExecCallback cb) {
        exec("dumpsys cpuinfo", cb);
    }

    private static boolean isValidSettingKey(String key) {
        return "low_power".equals(key) || "auto_sync".equals(key);
    }

    public void settingsGet(String key, ExecCallback cb) {
        if (!isValidSettingKey(key)) {
            main.post(() -> cb.onResult(false, -1, "Kunci pengaturan tidak diizinkan."));
            return;
        }
        exec("settings get global " + key, cb);
    }

    public void settingsPut(String key, boolean on, ExecCallback cb) {
        if (!isValidSettingKey(key)) {
            main.post(() -> cb.onResult(false, -1, "Kunci pengaturan tidak diizinkan."));
            return;
        }
        exec("settings put global " + key + " " + (on ? "1" : "0"), cb);
    }

    /** Batasi (ignore) atau pulihkan (default) jalan-di-latar satu aplikasi. */
    public void appOpsRunInBackground(String pkg, boolean restrict, ExecCallback cb) {
        if (!isValidPkg(pkg)) {
            main.post(() -> cb.onResult(false, -1, "Nama paket tidak valid."));
            return;
        }
        exec("cmd appops set " + quote(pkg) + " RUN_IN_BACKGROUND "
                + (restrict ? "ignore" : "default"), cb);
    }

    /** Bucket standby: restricted (hemat) atau active (normal). */
    public void standbyBucket(String pkg, boolean restricted, ExecCallback cb) {
        if (!isValidPkg(pkg)) {
            main.post(() -> cb.onResult(false, -1, "Nama paket tidak valid."));
            return;
        }
        exec("am set-standby-bucket " + quote(pkg) + " "
                + (restricted ? "restricted" : "active"), cb);
    }

    /** Bekukan aplikasi (disable-user). Data tetap, ikon hilang sampai dicairkan. */
    public void disableUser(String pkg, ExecCallback cb) {
        if (!isValidPkg(pkg)) {
            main.post(() -> cb.onResult(false, -1, "Nama paket tidak valid."));
            return;
        }
        exec("pm disable-user --user 0 " + quote(pkg), cb);
    }

    public void enablePkg(String pkg, ExecCallback cb) {
        if (!isValidPkg(pkg)) {
            main.post(() -> cb.onResult(false, -1, "Nama paket tidak valid."));
            return;
        }
        exec("pm enable " + quote(pkg), cb);
    }

    /** Daftar paket nonaktif/beku. */
    public void listDisabled(ExecCallback cb) {
        exec("pm list packages -d", cb);
    }

    public void forceIdle(ExecCallback cb) {
        exec("dumpsys deviceidle force-idle", cb);
    }

    public void unforceIdle(ExecCallback cb) {
        exec("dumpsys deviceidle unforce", cb);
    }

    /** Mode Jangan Ganggu. Sintaks cmd notification set_dnd on|off. */
    public void setDnd(boolean on, ExecCallback cb) {
        exec("cmd notification set_dnd " + (on ? "on" : "off"), cb);
    }

    public static boolean isValidPkg(String pkg) {
        return pkg != null && PKG_PATTERN.matcher(pkg).matches();
    }

    static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
}
