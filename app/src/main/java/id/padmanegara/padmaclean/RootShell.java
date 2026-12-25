package id.padmanegara.padmaclean;

import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Jalur Root (v1.5), sejajar Shizuku. Hanya perintah terdesain dari
 * ShizukuHelper yang sampai ke sini (validasi paket/path yang sama);
 * tidak ada shell bebas dari input pengguna.
 *
 * Pola anti-deadlock (review Antigravity): satu proses su persisten,
 * perintah diserialkan satu antrean, stderr digabung ke stdout
 * (redirectErrorStream), tiap perintah diakhiri token unik + kode keluar,
 * timeout membunuh dan mereset sesi (stream desync tidak dipakai ulang).
 * Prompt izin hanya muncul saat pengguna mengetuk Minta Akses Root,
 * tidak pernah diam-diam saat startup.
 */
public class RootShell {

    public static final int STATE_UNKNOWN = 0, STATE_NONE = 1,
            STATE_DETECTED = 2, STATE_GRANTED = 3, STATE_DENIED = 4;

    private static final String[] SU_PATHS = {
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
            "/magisk/.core/bin/su", "/data/adb/magisk/su", "/debug_ramdisk/su"
    };

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final AtomicLong counter = new AtomicLong();

    private volatile int state = STATE_UNKNOWN;
    private Process process;
    private BufferedWriter stdin;
    private BufferedReader stdout;

    /** Deteksi biner su tanpa memicu prompt apa pun. */
    public int detect() {
        if (state == STATE_GRANTED) return state;
        for (String p : SU_PATHS) {
            try {
                if (new File(p).exists()) {
                    if (state == STATE_UNKNOWN) state = STATE_DETECTED;
                    return state;
                }
            } catch (Throwable ignored) {
            }
        }
        // su bisa juga ada di PATH meski path umum tidak cocok.
        state = STATE_NONE;
        return state;
    }

    public int getState() { return state; }
    public boolean isGranted() { return state == STATE_GRANTED; }

    /**
     * Minta akses root: membuka sesi su dan memverifikasi uid=0.
     * Ini satu-satunya titik yang boleh memicu prompt Magisk/dll,
     * dan hanya dipanggil dari ketukan pengguna.
     */
    public void requestRoot(ShizukuHelper.ExecCallback cb) {
        try {
        exec.execute(() -> {
            boolean ok = ensureSession(60_000);
            main.post(() -> cb.onResult(ok, ok ? 0 : -1,
                    ok ? "uid=0" : "Root ditolak/tidak tersedia"));
        });
        } catch (Throwable t) {
            main.post(() -> cb.onResult(false, -1, "Root ditolak/tidak tersedia"));
        }
    }

    /** Jalankan perintah terdesain lewat sesi root. */
    public void exec(String cmd, ShizukuHelper.ExecCallback cb) {
        try {
        exec.execute(() -> {
            if (state != STATE_GRANTED && !ensureSession(30_000)) {
                main.post(() -> cb.onResult(false, -1,
                        "Root tidak aktif atau izin belum diberikan."));
                return;
            }
            Result r = runCommand(cmd, 30_000);
            if (r == null) {
                main.post(() -> cb.onResult(false, -1, "Perintah root gagal/timeout."));
            } else {
                main.post(() -> cb.onResult(r.exit == 0, r.exit, r.output));
            }
        });
        } catch (Throwable t) {
            main.post(() -> cb.onResult(false, -1, "Perintah root gagal/timeout."));
        }
    }

    public void destroy() {
        try { exec.execute(this::closeSession); } catch (Throwable ignored) { }
        exec.shutdown();
    }

    // ---- Sesi su persisten ----

    private static final class Result {
        final int exit;
        final String output;
        Result(int exit, String output) { this.exit = exit; this.output = output; }
    }

    /** Buka sesi (bila belum) lalu buktikan uid=0. Dipanggil di thread exec. */
    private boolean ensureSession(long timeoutMs) {
        try {
            if (process == null || !process.isAlive()) {
                closeSession();
                ProcessBuilder pb = new ProcessBuilder("su");
                pb.redirectErrorStream(true);
                process = pb.start();
                stdin = new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));
                stdout = new BufferedReader(new InputStreamReader(process.getInputStream()));
            }
            Result r = runCommand("id", timeoutMs);
            if (r != null && r.exit == 0 && r.output.contains("uid=0")) {
                state = STATE_GRANTED;
                return true;
            }
            state = detect() == STATE_NONE ? STATE_NONE : STATE_DENIED;
            closeSession();
            return false;
        } catch (Throwable t) {
            state = detect() == STATE_NONE ? STATE_NONE : STATE_DENIED;
            closeSession();
            return false;
        }
    }

    /**
     * Kirim satu perintah + penanda unik, baca sampai penanda terbaca.
     * Pembacaan di thread terpisah agar timeout benar-benar bisa memutus.
     */
    private Result runCommand(String cmd, long timeoutMs) {
        String token = "PADMACLEAN_END_" + counter.incrementAndGet()
                + "_" + System.nanoTime();
        ExecutorService reader = Executors.newSingleThreadExecutor();
        try {
            stdin.write(cmd + "\n");
            stdin.write("echo " + token + ":$?\n");
            stdin.flush();
            Future<Result> fut = reader.submit(() -> {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = stdout.readLine()) != null) {
                    if (line.startsWith(token + ":")) {
                        int exit;
                        try { exit = Integer.parseInt(line.substring(token.length() + 1).trim()); }
                        catch (Exception e) { exit = -1; }
                        return new Result(exit, sb.toString());
                    }
                    sb.append(line).append('\n');
                }
                return null; // EOF: sesi mati
            });
            Result r = fut.get(timeoutMs, TimeUnit.MILLISECONDS);
            if (r == null) closeSession();
            return r;
        } catch (Throwable t) {
            // Timeout/desync/broken pipe: hancurkan sesi, jangan dipakai ulang.
            closeSession();
            if (state == STATE_GRANTED) state = STATE_DETECTED;
            return null;
        } finally {
            reader.shutdownNow();
        }
    }

    private void closeSession() {
        try { if (stdin != null) stdin.close(); } catch (Throwable ignored) { }
        try { if (stdout != null) stdout.close(); } catch (Throwable ignored) { }
        try { if (process != null) process.destroy(); } catch (Throwable ignored) { }
        process = null;
        stdin = null;
        stdout = null;
    }
}
