package id.padmanegara.padmaclean;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * UserService Shizuku: berjalan sebagai shell (uid 2000) bila Shizuku dimulai
 * lewat wireless debugging/ADB, atau root bila perangkat di-root.
 * Hanya menerima perintah yang dibangun ShizukuHelper (sudah tervalidasi);
 * tidak ada input bebas dari pengguna yang sampai ke sini.
 */
public class ShellService extends IShellService.Stub {

    public ShellService() {
    }

    public ShellService(Context context) {
        // Konstruktor yang dipakai Shizuku saat membuat UserService.
    }

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public String exec(String cmd) {
        // Pola thread pembaca dari Antigravity: timeout benar-benar bekerja
        // meski proses menggantung tanpa menutup stdout.
        StringBuilder out = new StringBuilder();
        Process p = null;
        try {
            p = new ProcessBuilder("sh", "-c", cmd)
                    .redirectErrorStream(true)
                    .start();
            final Process proc = p;
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (out) {
                            out.append(line).append('\n');
                            if (out.length() > 512 * 1024) break;
                        }
                    }
                } catch (Exception ignored) {
                }
            });
            reader.start();
            boolean done = p.waitFor(120, TimeUnit.SECONDS);
            if (!done) p.destroyForcibly();
            reader.join(2000);
            synchronized (out) {
                return "EXIT:" + (done ? p.exitValue() : -1) + "\n"
                        + (done ? "" : "TIMEOUT\n") + out;
            }
        } catch (Exception e) {
            return "EXIT:-1\n" + e.getMessage() + "\n" + out;
        } finally {
            if (p != null) p.destroy();
        }
    }
}
