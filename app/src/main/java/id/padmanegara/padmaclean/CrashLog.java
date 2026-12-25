package id.padmanegara.padmaclean;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Penangkap error terakhir. v1.0 mental tanpa jejak di HP pengguna;
 * v1.1 menyimpan stack trace ke file internal agar bisa ditampilkan
 * di tab Lainnya dan di-screenshot untuk diagnosis revisi berikutnya.
 */
final class CrashLog {

    private static boolean installed = false;
    private static Context appCtx;

    private CrashLog() { }

    static synchronized void install(Context ctx) {
        try {
            appCtx = ctx.getApplicationContext();
            if (installed) return;
            installed = true;
            final Thread.UncaughtExceptionHandler prev =
                    Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
                try { write("CRASH", thread, error); } catch (Throwable ignored) { }
                if (prev != null) prev.uncaughtException(thread, error);
            });
        } catch (Throwable ignored) {
        }
    }

    static void writeNonFatal(String tag, Throwable error) {
        try { write(tag, Thread.currentThread(), error); } catch (Throwable ignored) { }
    }

    private static void write(String tag, Thread thread, Throwable error) {
        if (appCtx == null) return;
        StringWriter sw = new StringWriter();
        error.printStackTrace(new PrintWriter(sw));
        String when = new SimpleDateFormat("d MMM yyyy HH:mm:ss", new Locale("id", "ID"))
                .format(new Date());
        String text = tag + " \u2022 " + when + "\nPadmaClean 2.0 \u2022 thread: "
                + thread.getName() + "\n" + sw;
        try (FileOutputStream out = new FileOutputStream(file())) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    private static File file() {
        return new File(appCtx.getFilesDir(), "last_error.txt");
    }

    static String read(Context ctx) {
        try {
            if (appCtx == null) appCtx = ctx.getApplicationContext();
            File f = file();
            if (!f.isFile() || f.length() == 0) return null;
            byte[] buf = new byte[(int) Math.min(f.length(), 32 * 1024)];
            try (FileInputStream in = new FileInputStream(f)) {
                int n = in.read(buf);
                if (n <= 0) return null;
                return new String(buf, 0, n, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    static void clear(Context ctx) {
        try {
            if (appCtx == null) appCtx = ctx.getApplicationContext();
            //noinspection ResultOfMethodCallIgnored
            file().delete();
        } catch (Throwable ignored) {
        }
    }
}
