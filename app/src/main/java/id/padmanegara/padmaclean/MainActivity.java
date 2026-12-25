package id.padmanegara.padmaclean;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.NotificationManager;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.Dialog;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Process;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PadmaClean 1.4 — ikon aplikasi asli + lingkaran satu-tap Beranda +
 * full UI iOS dark + animasi smooth + tab Boost + donasi QRIS
 * + profil sosmed pengembang + startup anti-mental.
 * v1.0 mental karena dependensi Shizuku aidl+shared hilang dari dex
 * (NoClassDefFoundError sebelum UI tampil). v1.1: UI tampil duluan,
 * subsistem diinisialisasi sesudahnya masing-masing dalam catch Throwable,
 * kegagalan tampil sebagai kartu error, bukan crash.
 */
public class MainActivity extends Activity {

    // Palet iOS terpusat (v1.5): di-resolve sekali dari preferensi tema
    // sebelum UI dibangun. Dark = nilai lama persis, Light = iOS light.
    private static int BG, CARD, CARD2, SEP, TXT, SUB, BLUE, GRN, ORANGE;
    private static int RED, INDIGO, GRAY, TEAL, PINK, ALERTMSG, BADGEBG, ONBTN;
    private static boolean DARK = true;
    private static boolean EN = false;
    // Preferensi: 0=Sistem/Otomatis, 1=Terang/Indonesia/Shizuku, 2=Gelap/English/Root
    private int themeMode = 0, langMode = 0, accessMode = 0;

    private void applyPaletteAndLanguage() {
        themeMode = prefs != null ? prefs.getInt("themeMode", 0) : 0;
        langMode = prefs != null ? prefs.getInt("langMode", 0) : 0;
        accessMode = prefs != null ? prefs.getInt("accessMode", 0) : 0;
        boolean sysDark = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        DARK = themeMode == 2 || (themeMode == 0 && sysDark);
        String sysLang = getResources().getConfiguration().getLocales().get(0).getLanguage();
        EN = langMode == 2 || (langMode == 0 && !"id".equals(sysLang) && !"in".equals(sysLang));
        if (DARK) {
            BG = 0xFF000000; CARD = 0xFF1C1C1E; CARD2 = 0xFF2C2C2E;
            SEP = 0xFF38383A; TXT = 0xFFFFFFFF; SUB = 0xFF8E8E93;
            BLUE = 0xFF0A84FF; GRN = 0xFF30D158; ORANGE = 0xFFFF9F0A;
            RED = 0xFFFF453A; INDIGO = 0xFF5E5CE6; GRAY = 0xFF636366;
            TEAL = 0xFF64D2FF; PINK = 0xFFFF375F;
            ALERTMSG = 0xFFD1D1D6; BADGEBG = 0xFF3A2A12; ONBTN = 0xFFFFFFFF;
        } else {
            BG = 0xFFF2F2F7; CARD = 0xFFFFFFFF; CARD2 = 0xFFE5E5EA;
            SEP = 0xFFC6C6C8; TXT = 0xFF000000; SUB = 0xFF6E6E73;
            BLUE = 0xFF007AFF; GRN = 0xFF34C759; ORANGE = 0xFFFF9500;
            RED = 0xFFFF3B30; INDIGO = 0xFF5856D6; GRAY = 0xFF8E8E93;
            TEAL = 0xFF32ADE6; PINK = 0xFFFF2D55;
            ALERTMSG = 0xFF3C3C43; BADGEBG = 0xFFFFE8CC; ONBTN = 0xFFFFFFFF;
        }
        ShizukuHelper.accessMode = accessMode;
    }

    private String L(String s) { return EN ? I18n.en(s) : s; }
    private Locale loc() { return EN ? Locale.US : new Locale("id", "ID"); }

    private FrameLayout content;
    private final LinearLayout[] navItems = new LinearLayout[5];
    private final IconView[] navIcons = new IconView[5];
    private final TextView[] navLbl = new TextView[5];
    private final String[] tabs = {"Beranda", "Sampah", "Performa", "Aplikasi", "Lainnya"};
    private final int[] tabIcons = {IconView.HOME, IconView.TRASH, IconView.GAUGE, IconView.GRID, IconView.ELLIPSIS};
    private int currentTab = 0;
    private boolean donationOpen = false;
    private boolean subsystemsReady = false;

    private ShizukuHelper shizuku;
    private RootShell rootShell;
    private Scanner scanner;
    private SharedPreferences prefs;

    private boolean scanning = false;
    private String scanStatus = "";
    private List<Scanner.JunkItem> junkItems = null;
    private TextView scanStatusView;
    private TextView summaryView;
    private TextView cleanBtn;

    private static final class AppEntry {
        String label, pkg;
        long size, cache;
        boolean system;
        Drawable icon;
    }

    /** Baris bingkai hasil v1.9: ikon + label 1 baris + nilai kanan. */
    private static final class ResultRow {
        final int icon, color, action; // action 0, 1=tab Sampah, 2=izin file
        final String label, value;
        ResultRow(int i, int c, String l, String v) { this(i, c, l, v, 0); }
        ResultRow(int i, int c, String l, String v, int a) {
            icon = i; color = c; label = l; value = v; action = a;
        }
    }

    private List<AppEntry> apps = null;
    private boolean appsLoading = false;
    private String expandedPkg = null;

    // Keadaan Boost (angka selalu dari sensor/sistem, bukan karangan)
    private List<ResultRow> boostRows = null;
    private String boostTitle = null;
    private boolean boostBusy = false;
    private List<String[]> cpuTop = null;      // {persen, paket}
    private boolean cpuLoading = false;
    private List<String> frozenApps = null;
    private Boolean lowPowerState = null;      // dari settings get global low_power
    private Boolean autoSyncState = null;      // dari settings get global auto_sync
    private boolean gameBoosterOn = false;
    private String freezeExpanded = null;

    // Ikon aplikasi asli: cache bitmap berbasis byte + muat background.
    private final android.util.LruCache<String, Bitmap> iconCache =
            new android.util.LruCache<String, Bitmap>(
                    (int) Math.min(16L * 1024 * 1024,
                            Runtime.getRuntime().maxMemory() / 10)) {
                @Override
                protected int sizeOf(String key, Bitmap bmp) {
                    return bmp.getAllocationByteCount();
                }
            };
    private final ExecutorService iconExec = Executors.newFixedThreadPool(3);
    private final Set<String> iconMissing =
            java.util.Collections.synchronizedSet(new HashSet<>());
    private Bitmap iconPlaceholder;
    private int iconPlaceholderPx = 0;

    // Keadaan lingkaran dua tahap Beranda (v1.7: Pindai -> Bersihkan).
    // Statis agar bertahan recreate tema/bahasa dalam proses yang sama;
    // hanya data netral (keadaan, item, byte, waktu), teks di-resolve
    // saat digambar sesuai bahasa/tema aktif.
    private final AtomicBoolean oneTapRunning = new AtomicBoolean(false);
    private volatile boolean oneTapCancelled = false;
    private static int oneTapState = CleanCircleView.IDLE;
    // Statis + kunci Indonesia netral: bertahan recreate ganti
    // bahasa/tema di tengah proses, diterjemahkan L() saat digambar.
    private static volatile float oneTapProgress = 0f;
    private static volatile String oneTapStage = "";
    private static List<ResultRow> oneTapRows = null;
    private static String oneTapTitle = null;
    private boolean oneTapNeedPerm = false;
    private static List<Scanner.JunkItem> circleScanItems = null;
    private static long circleScanTotal = 0;
    private static long circleScanTime = 0;
    private static int circleBgCount = 0;
    private static List<ResultRow> circleSummaryRows = null;
    private static int circleReviewCount = 0;
    private static long circleReviewBytes = 0;
    private static List<String> circleHeavyPkgs = null;
    private static long circleCacheEst = -1;
    private static double circleTemp = -999, circleBatt = -1;
    private static long circleOpId = 0;
    private long otFoundBytes = 0;
    private long otLastFoundUi = 0;
    private CleanCircleView circleView;
    private TextView oneTapStageView;
    private long otStorageBefore = -1, otRamBefore = -1;
    private long otDeletedBytes = 0;
    private int otDeletedCount = 0, otFailedCount = 0;
    private int otTrimState = 0; // 0 dilewati, 1 bersih, 2 gagal
    private int otHeavyStopped = 0, otRestrictOk = 0, otRestrictFail = 0;
    private boolean otRamOk = false;
    private int otRamCount = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        CrashLog.install(this);
        try {
            prefs = getSharedPreferences("padmaclean", MODE_PRIVATE);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("prefs", t);
        }
        try { applyPaletteAndLanguage(); } catch (Throwable t) {
            CrashLog.writeNonFatal("palette", t);
        }
        if (prefs != null) {
            currentTab = prefs.getInt("restoreTab", 0);
            donationOpen = prefs.getBoolean("restoreDonation", false);
        }
        // UI dulu, subsistem belakangan: layar harus tampil apa pun yang terjadi.
        try {
            getWindow().setBackgroundDrawable(new ColorDrawable(BG));
            getWindow().setStatusBarColor(BG);
            getWindow().setNavigationBarColor(BG);
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            if (!DARK) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(buildTabBar(), new LinearLayout.LayoutParams(-1, dp(62)));
        setContentView(root);
        switchTab(currentTab);
        root.post(this::initSubsystems);
    }

    private void initSubsystems() {
        try {
            scanner = new Scanner(this);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("Scanner.init", t);
        }
        try {
            shizuku = new ShizukuHelper(this);
            shizuku.setStatusListener(() -> runOnUiThread(() -> {
                if (currentTab == 0 || currentTab == 2 || currentTab == 4) switchTab(currentTab);
            }));
        } catch (Throwable t) {
            CrashLog.writeNonFatal("ShizukuHelper.init", t);
            // Router perintah mode kuat tetap butuh instance (jalur Root).
            try { shizuku = new ShizukuHelper(this); } catch (Throwable ignored) { shizuku = null; }
        }
        try {
            rootShell = new RootShell();
            rootShell.detect(); // deteksi saja, TIDAK memicu prompt root
            ShizukuHelper.rootShell = rootShell;
            ShizukuHelper.accessMode = accessMode;
        } catch (Throwable t) {
            CrashLog.writeNonFatal("RootShell.init", t);
            rootShell = null;
        }
        subsystemsReady = true;
        switchTab(currentTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (subsystemsReady && currentTab == 3 && apps != null && !appsLoading) {
                apps = null; // segar sesudah copot/info dari Pengaturan
                switchTab(3);
            } else if (subsystemsReady && (currentTab == 0 || currentTab == 2 || currentTab == 4)) switchTab(currentTab);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("onResume", t);
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Tema/bahasa Sistem berubah saat aplikasi jalan: bangun ulang rapi.
        if (themeMode == 0 || langMode == 0) recreatePreservingTab();
    }

    private void recreatePreservingTab() {
        try {
            if (prefs != null) prefs.edit()
                    .putInt("restoreTab", currentTab)
                    .putBoolean("restoreDonation", donationOpen).apply();
        } catch (Throwable ignored) { }
        recreate();
    }

    @Override
    public void onBackPressed() {
        if (donationOpen) {
            donationOpen = false;
            switchTab(4);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 77) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                saveQrToGallery();
            } else {
                toast("Izin penyimpanan ditolak. Pakai tombol Bagikan QR saja.");
            }
        }
    }

    @Override
    protected void onDestroy() {
        // Recreate tema/bahasa/rotasi bukan pembatalan: keadaan lingkaran
        // statis dilanjutkan instance baru, proses latar tetap jalan.
        if (!isChangingConfigurations()) oneTapCancelled = true;
        try { iconExec.shutdownNow(); } catch (Throwable ignored) { }
        try { if (scanner != null) scanner.shutdown(); } catch (Throwable ignored) { }
        try { if (shizuku != null) shizuku.destroy(); } catch (Throwable ignored) { }
        try { if (rootShell != null) rootShell.destroy(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    // ---------- Status Shizuku (tidak pernah melempar) ----------

    private boolean shizukuReady() {
        try { return shizuku != null && shizuku.isReady(); } catch (Throwable t) { return false; }
    }

    private boolean shizukuAlive() {
        try { return shizuku != null && shizuku.isBinderAlive(); } catch (Throwable t) { return false; }
    }

    private boolean shizukuInstalled() {
        try { return shizuku != null && shizuku.isShizukuAppInstalled(); }
        catch (Throwable t) { return false; }
    }

    private boolean rootGranted() {
        try { return rootShell != null && rootShell.isGranted(); }
        catch (Throwable t) { return false; }
    }

    /** Jalur kuat aktif sesuai pemilih mode: Otomatis/Shizuku/Root. */
    private boolean powerReady() {
        if (accessMode == 1) return shizukuReady();
        if (accessMode == 2) return rootGranted();
        return shizukuReady() || rootGranted();
    }

    private String powerLabel() {
        if (accessMode == 2 || (accessMode == 0 && !shizukuReady() && rootGranted()))
            return "Root";
        if (shizukuReady()) return "Shizuku";
        return L("Mode kuat");
    }

    private String rootStatusText() {
        if (rootShell == null) return "Root tidak terdeteksi";
        switch (rootShell.getState()) {
            case RootShell.STATE_GRANTED: return "Aktif";
            case RootShell.STATE_DETECTED: return "Root terdeteksi, belum diizinkan";
            case RootShell.STATE_DENIED: return "Root terdeteksi, belum diizinkan";
            case RootShell.STATE_NONE: return "Root tidak terdeteksi";
            default: return "Memuat...";
        }
    }

    /** Segmented control ala iOS untuk pemilih mode/tema/bahasa. */
    private LinearLayout segmented(String[] labels, int selected,
                                   java.util.function.IntConsumer onPick) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(round(CARD2, 10));
        bar.setPadding(dp(2), dp(2), dp(2), dp(2));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.setMargins(dp(16), dp(10), dp(16), dp(12));
        bar.setLayoutParams(blp);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView seg = txt(labels[i], 14, i == selected ? TXT : SUB, i == selected);
            seg.setGravity(Gravity.CENTER);
            seg.setSingleLine(true);
            seg.setEllipsize(android.text.TextUtils.TruncateAt.END);
            seg.setPadding(dp(4), dp(8), dp(4), dp(8));
            if (i == selected) seg.setBackground(round(CARD, 8));
            seg.setOnClickListener(v -> { if (idx != selected) onPick.accept(idx); });
            pressable(seg);
            bar.addView(seg, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return bar;
    }

    private void requestRoot() {
        if (rootShell == null) { toast("Akses root ditolak atau tidak tersedia di HP ini."); return; }
        toast("Meminta akses root… setujui dialog izin yang muncul.");
        rootShell.requestRoot((ok, exit, output) -> {
            toast(ok ? "Akses root diberikan."
                    : "Akses root ditolak atau tidak tersedia di HP ini.");
            switchTab(currentTab);
        });
    }

    private void requestShizuku() {
        boolean ok = false;
        try { ok = shizuku != null && shizuku.requestPermission(); } catch (Throwable ignored) { }
        if (!ok) toast("Shizuku belum aktif. Buka aplikasi Shizuku dan mulai layanannya dulu.");
    }

    // ---------- Kerangka tab ----------

    private LinearLayout buildTabBar() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(BG);
        View line = new View(this);
        line.setBackgroundColor(SEP);
        wrap.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(6), 0, dp(8));
            IconView iv = new IconView(this, tabIcons[i], SUB);
            item.addView(iv, new LinearLayout.LayoutParams(dp(26), dp(26)));
            TextView tv = txt(tabs[i], 10, SUB, false);
            tv.setGravity(Gravity.CENTER);
            item.addView(tv);
            item.setOnClickListener(v -> { if (idx == 4) donationOpen = false; switchTab(idx); });
            pressable(item);
            navItems[i] = item;
            navIcons[i] = iv;
            navLbl[i] = tv;
            bar.addView(item, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        wrap.addView(bar, new LinearLayout.LayoutParams(-1, 0, 1f));
        return wrap;
    }

    private void switchTab(int idx) {
        int prev = currentTab;
        boolean sameTab = idx == prev && content.getChildCount() > 0;
        currentTab = idx;
        for (int i = 0; i < 5; i++) {
            int c = i == idx ? BLUE : SUB;
            navIcons[i].setIconColor(c);
            navLbl[i].setTextColor(c);
            if (i == idx && !sameTab && animEnabled()) {
                navIcons[i].setScaleX(0.8f);
                navIcons[i].setScaleY(0.8f);
                navIcons[i].animate().scaleX(1f).scaleY(1f).setDuration(320)
                        .setInterpolator(new OvershootInterpolator(2.2f)).start();
            }
        }
        content.removeAllViews();
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(10), dp(16), dp(28));
        try {
            if (idx == 0) renderBeranda(page);
            else if (idx == 1) renderSampah(page);
            else if (idx == 2) renderBoost(page);
            else if (idx == 3) renderAplikasi(page);
            else if (donationOpen) renderDonasi(page);
            else renderLainnya(page);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("renderTab" + idx, t);
            page.removeAllViews();
            page.addView(largeTitle(tabs[idx]));
            page.addView(errorCard("Bagian ini gagal dimuat, tapi aplikasi tetap jalan. "
                    + "Detailnya tersimpan di Lainnya > Catatan kesalahan terakhir."));
        }
        sv.addView(page);
        content.addView(sv);
        // Transisi tab ala iOS: geser mengikuti arah + fade; refresh tab sama cukup fade.
        if (animEnabled()) {
            float fromX = sameTab ? 0 : (idx > prev ? dp(36) : -dp(36));
            sv.setAlpha(0f);
            sv.setTranslationX(fromX);
            sv.animate().alpha(1f).translationX(0).setDuration(sameTab ? 180 : 300)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
            staggerIn(page);
        }
    }

    // ---------- Animasi iOS ----------

    private boolean animEnabled() {
        try {
            float scale = android.provider.Settings.Global.getFloat(
                    getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale > 0f;
        } catch (Throwable t) {
            return true;
        }
    }

    /** Item halaman masuk berurutan: fade + naik ringan (hanya transform/alpha). */
    private void staggerIn(LinearLayout page) {
        int n = Math.min(page.getChildCount(), 14);
        for (int i = 0; i < n; i++) {
            View child = page.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(14));
            child.animate().alpha(1f).translationY(0)
                    .setStartDelay(i * 28L).setDuration(340)
                    .setInterpolator(new DecelerateInterpolator(1.8f)).start();
        }
    }

    /** Efek tekan membal ala iOS (scale 0,97 lalu kembali). */
    private void pressable(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (!animEnabled()) return false;
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.97f).scaleY(0.97f).alpha(0.85f)
                        .setDuration(110).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(260)
                        .setInterpolator(new OvershootInterpolator(1.6f)).start();
            }
            return false;
        });
    }

    /** Angka byte count-up halus ke nilai asli. */
    private void countUpBytes(TextView tv, long target) {
        if (!animEnabled() || target <= 0) { tv.setText(fmt(target)); return; }
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(750);
        va.setInterpolator(new DecelerateInterpolator(1.8f));
        va.addUpdateListener(a -> tv.setText(fmt((long) (target * (float) a.getAnimatedValue()))));
        va.start();
    }

    /** Angka persen/suhu count-up halus, format Indonesia satu desimal bila perlu. */
    private void countUpNumber(TextView tv, double target, String suffix, boolean decimal) {
        if (!animEnabled()) {
            tv.setText((decimal ? String.format(loc(), "%.1f", target)
                    : String.valueOf(Math.round(target))) + suffix);
            return;
        }
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(750);
        va.setInterpolator(new DecelerateInterpolator(1.8f));
        va.addUpdateListener(a -> {
            double v = target * (float) a.getAnimatedValue();
            tv.setText((decimal ? String.format(loc(), "%.1f", v)
                    : String.valueOf(Math.round(v))) + suffix);
        });
        va.start();
    }

    /** Bar progres yang lebarnya beranimasi ke persen asli. */
    private View animBar(int pct, int color) {
        FrameLayout track = new FrameLayout(this);
        track.setBackground(round(CARD2, 99));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(8));
        lp.setMargins(dp(16), dp(8), dp(16), dp(14));
        track.setLayoutParams(lp);
        View fill = new View(this);
        fill.setBackground(round(color, 99));
        track.addView(fill, new FrameLayout.LayoutParams(-1, -1));
        float frac = Math.max(0.02f, Math.min(1f, pct / 100f));
        fill.setPivotX(0f);
        if (!animEnabled()) {
            fill.setScaleX(frac);
        } else {
            fill.setScaleX(0.02f);
            fill.animate().scaleX(frac).setDuration(800)
                    .setInterpolator(new DecelerateInterpolator(1.8f)).start();
        }
        return track;
    }

    /** Switch ala iOS: track + knob geser beranimasi, keadaan dari sistem. */
    private View iosSwitch(boolean on, View.OnClickListener click) {
        FrameLayout track = new FrameLayout(this);
        track.setBackground(round(on ? GRN : CARD2, 99));
        View knob = new View(this);
        knob.setBackground(round(ONBTN, 99));
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(dp(27), dp(27));
        klp.gravity = Gravity.CENTER_VERTICAL;
        klp.leftMargin = dp(2);
        track.addView(knob, klp);
        track.setLayoutParams(new LinearLayout.LayoutParams(dp(51), dp(31)));
        track.post(() -> knob.setTranslationX(on ? dp(20) : 0));
        if (click != null) {
            track.setOnClickListener(v -> {
                if (animEnabled()) {
                    knob.animate().translationX(on ? 0 : dp(20)).setDuration(240)
                            .setInterpolator(new DecelerateInterpolator(1.8f)).start();
                }
                click.onClick(v);
            });
            pressable(track);
        }
        return track;
    }

    /** Baris dengan switch iOS di kanan. */
    private LinearLayout switchRow(int kind, int iconColor, String label, String sub,
                                   boolean on, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(9), dp(16), dp(9));
        r.setMinimumHeight(dp(56));
        if (kind > 0) r.addView(iconSquare(kind, iconColor));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView swLab = txt(label, 17, TXT, false);
        swLab.setSingleLine(true);
        swLab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(swLab);
        if (sub != null) {
            TextView swSub = txt(sub, 13, SUB, false);
            swSub.setSingleLine(true);
            swSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(swSub);
        }
        r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(iosSwitch(on, click));
        return r;
    }

    /** Badge kecil "Shizuku" untuk aksi versi kuat. */
    private TextView shizukuBadge() {
        TextView tv = txt(powerLabel(), 11, ORANGE, true);
        tv.setPadding(dp(8), dp(3), dp(8), dp(3));
        tv.setBackground(round(BADGEBG, 99));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    // ---------- Komponen iOS ----------

    private TextView largeTitle(String s) {
        TextView tv = txt(s, 34, TXT, true);
        tv.setPadding(dp(4), dp(8), 0, dp(14));
        return tv;
    }

    private TextView sectionHeader(String s) {
        TextView tv = txtRaw(L(s).toUpperCase(loc()), 13, SUB, false);
        tv.setPadding(dp(20), dp(18), 0, dp(7));
        tv.setLetterSpacing(0.04f);
        return tv;
    }

    /** Kartu grouped ala Pengaturan iOS: isi baris-baris + separator. */
    private LinearLayout group() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, 16));
        l.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(4);
        l.setLayoutParams(lp);
        return l;
    }

    private View separator(int insetDp) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(insetDp), 0, 0, 0);
        View line = new View(this);
        line.setBackgroundColor(SEP);
        wrap.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));
        return wrap;
    }

    private FrameLayout iconSquare(int kind, int color) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(round(color, 7));
        IconView iv = new IconView(this, kind, ONBTN);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(19), dp(19));
        lp.gravity = Gravity.CENTER;
        f.addView(iv, lp);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(29), dp(29));
        flp.rightMargin = dp(12);
        f.setLayoutParams(flp);
        return f;
    }

    /**
     * Sel statistik Boost (v1.6): ikon kotak membulat berwarna di atas,
     * angka besar tnum tengah, label pendek 1 baris ellipsis tengah.
     * Label pendek ("Suhu"/"Temp") tidak mungkin bertabrakan antar sel
     * seperti "Battery temperature" + "Battery" sebelumnya.
     */
    private LinearLayout statCell(int kind, int color, TextView value, String label) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(4), 0, dp(4), 0);
        FrameLayout chip = new FrameLayout(this);
        chip.setBackground(round(color, 9));
        IconView iv = new IconView(this, kind, ONBTN);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(20), dp(20));
        ilp.gravity = Gravity.CENTER;
        chip.addView(iv, ilp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(34), dp(34));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        chip.setLayoutParams(clp);
        cell.addView(chip);
        value.setGravity(Gravity.CENTER);
        value.setSingleLine(true);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        value.setFontFeatureSettings("tnum");
        value.setPadding(0, dp(7), 0, 0);
        cell.addView(value);
        TextView lab = txt(label, 12, SUB, false);
        lab.setGravity(Gravity.CENTER);
        lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lab.setPadding(0, dp(1), 0, 0);
        cell.addView(lab);
        return cell;
    }

    /** Pemisah vertikal hairline antar sel statistik. */
    private View vSeparator() {
        View line = new View(this);
        line.setBackgroundColor(SEP);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Math.max(1, dp(1) / 2), dp(64));
        lp.gravity = Gravity.CENTER_VERTICAL;
        line.setLayoutParams(lp);
        return line;
    }

    /** Baris Pengaturan iOS: kotak ikon, label, nilai abu, chevron. */
    private LinearLayout iosRow(int kind, int iconColor, String label,
                                String value, int valueColor, boolean chevron,
                                View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(9), dp(16), dp(9));
        r.setMinimumHeight(dp(50));
        if (kind > 0) r.addView(iconSquare(kind, iconColor));
        TextView lab = txt(label, 17, TXT, false);
        lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(lab, new LinearLayout.LayoutParams(0, -2, 1f));
        if (value != null) {
            TextView val = txt(value, 17, valueColor, false);
            val.setSingleLine(true);
            val.setEllipsize(android.text.TextUtils.TruncateAt.END);
            val.setFontFeatureSettings("tnum");
            val.setGravity(Gravity.END);
            val.setPadding(dp(8), 0, 0, 0);
            r.addView(val);
        }
        if (chevron) {
            TextView ch = txt("›", 22, GRAY, false);
            ch.setPadding(dp(6), 0, 0, 0);
            r.addView(ch);
        }
        if (click != null) { r.setOnClickListener(click); pressable(r); }
        return r;
    }

    private TextView footnote(String s) {
        TextView tv = txt(s, 13, SUB, false);
        tv.setPadding(dp(20), dp(7), dp(20), dp(4));
        tv.setLineSpacing(0, 1.3f);
        return tv;
    }

    private TextView primaryBtn(String s, int color, View.OnClickListener l) {
        TextView tv = txt(s, 17, color == CARD2 ? TXT : ONBTN, true);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dp(52));
        tv.setPadding(dp(20), dp(15), dp(20), dp(15));
        tv.setBackground(round(color, 14));
        tv.setOnClickListener(l);
        pressable(tv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        lp.bottomMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView miniPill(String s, int color, View.OnClickListener l) {
        TextView tv = txt(s, 14, color, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(14), dp(9), dp(14), dp(9));
        tv.setBackground(round(CARD2, 99));
        tv.setOnClickListener(l);
        pressable(tv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(8);
        lp.bottomMargin = dp(6);
        tv.setLayoutParams(lp);
        return tv;
    }

    /** Pill sama lebar sama tinggi untuk baris tombol sejajar. */
    private TextView equalPill(String s, int color, View.OnClickListener l, boolean first) {
        TextView tv = txt(s, 15, color, true);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tv.setMinHeight(dp(48));
        tv.setPadding(dp(12), dp(12), dp(12), dp(12));
        tv.setBackground(round(CARD2, 99));
        tv.setOnClickListener(l);
        pressable(tv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        if (first) lp.rightMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private LinearLayout errorCard(String msg) {
        LinearLayout g = group();
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        r.addView(iconSquare(IconView.WARN, ORANGE));
        r.addView(txt(msg, 15, TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        g.addView(r);
        return g;
    }

    private CheckBox iosCheck(boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setChecked(checked);
        cb.setButtonTintList(ColorStateList.valueOf(BLUE));
        cb.setMinimumWidth(dp(44));
        cb.setMinimumHeight(dp(44));
        return cb;
    }

    /** Alert ala iOS: kartu tengah, judul+pesan tengah, tombol sejajar. */
    private void iosAlert(String title, String msg, String positive, int positiveColor,
                          Runnable onPositive) {
        try {
            Dialog d = new Dialog(this);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(CARD, 14));
            card.setClipToOutline(true);
            TextView t = txt(title, 17, TXT, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(20), dp(20), dp(20), dp(6));
            card.addView(t);
            TextView m = txt(msg, 14, ALERTMSG, false);
            m.setGravity(Gravity.CENTER);
            m.setPadding(dp(20), 0, dp(20), dp(18));
            m.setLineSpacing(0, 1.3f);
            card.addView(m);
            card.addView(separator(0));
            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            TextView cancel = txt("Batal", 17, BLUE, false);
            cancel.setGravity(Gravity.CENTER);
            cancel.setPadding(0, dp(14), 0, dp(14));
            cancel.setOnClickListener(v -> d.dismiss());
            btns.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1f));
            View vline = new View(this);
            vline.setBackgroundColor(SEP);
            btns.addView(vline, new LinearLayout.LayoutParams(Math.max(1, dp(1) / 2), -1));
            TextView ok = txt(positive, 17, positiveColor, true);
            ok.setGravity(Gravity.CENTER);
            ok.setPadding(0, dp(14), 0, dp(14));
            ok.setOnClickListener(v -> {
                d.dismiss();
                if (onPositive != null) onPositive.run();
            });
            btns.addView(ok, new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(btns);
            d.setContentView(card);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT);
                w.setDimAmount(0.55f);
            }
            d.show();
            if (animEnabled()) {
                card.setAlpha(0f);
                card.setScaleX(0.92f);
                card.setScaleY(0.92f);
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new DecelerateInterpolator(1.8f)).start();
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("iosAlert", t);
            toast(title);
        }
    }

    private void iosInfo(String title, String msg) {
        iosAlert(title, msg, "OK", BLUE, null);
    }


    // ---------- Ikon aplikasi asli ----------

    /** Bitmap placeholder sesaat selagi ikon asli dimuat (bukan permanen). */
    private Bitmap placeholderBitmap(int px) {
        if (iconPlaceholder == null || iconPlaceholderPx != px) {
            iconPlaceholder = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(iconPlaceholder);
            PaintHolder.paint.setColor(CARD2);
            float r = px * 0.22f;
            c.drawRoundRect(new RectF(0, 0, px, px), r, r, PaintHolder.paint);
            iconPlaceholderPx = px;
        }
        return iconPlaceholder;
    }

    private static final class PaintHolder {
        static final android.graphics.Paint paint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    }

    /** Render ikon asli (termasuk adaptive icon) ke bitmap sudut membulat iOS. */
    private Bitmap renderRoundedIcon(Drawable d, int px) {
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Path clip = new Path();
        float r = px * 0.22f;
        clip.addRoundRect(new RectF(0, 0, px, px), r, r, Path.Direction.CW);
        c.clipPath(clip);
        d.setBounds(0, 0, px, px);
        d.draw(c);
        return out;
    }

    /**
     * ImageView ikon ASLI aplikasi: cache LRU bitmap, muat di background,
     * placeholder hanya sesaat, tag paket mencegah salah pasang, aplikasi
     * nonaktif/beku tampil redup, paket hilang tidak crash.
     */
    private ImageView appIconView(String pkg, int sizeDp) {
        return appIconView(pkg, sizeDp, 1f);
    }

    private ImageView appIconView(String pkg, int sizeDp, float alpha) {
        ImageView iv = new ImageView(this);
        int px = dp(sizeDp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px, px);
        lp.rightMargin = dp(12);
        iv.setLayoutParams(lp);
        iv.setAlpha(alpha);
        iv.setContentDescription(L("Ikon " + pkg));
        Bitmap cached = iconCache.get(pkg);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return iv;
        }
        iv.setImageBitmap(placeholderBitmap(px));
        iv.setTag(pkg);
        if (iconMissing.contains(pkg)) return iv;
        iconExec.execute(() -> {
            Bitmap bmp = null;
            boolean enabled = true;
            try {
                ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
                enabled = ai.enabled;
                Drawable d = getPackageManager().getApplicationIcon(ai);
                if (d != null) bmp = renderRoundedIcon(d, px);
            } catch (Throwable t) {
                iconMissing.add(pkg);
            }
            if (bmp != null) iconCache.put(pkg, bmp);
            final Bitmap fb = bmp;
            final boolean en = enabled;
            runOnUiThread(() -> {
                if (pkg.equals(iv.getTag())) {
                    if (fb != null) iv.setImageBitmap(fb);
                    iv.setAlpha(en ? alpha : 0.45f);
                }
            });
        });
        return iv;
    }

    /** Paket dari path Android/data/<pkg>/... atau Android/obb/<pkg>, bila ada. */
    private String pkgFromJunkPath(Scanner.JunkItem it) {
        try {
            String path = it.file.getAbsolutePath();
            for (String marker : new String[]{"/Android/data/", "/Android/obb/"}) {
                int i = path.indexOf(marker);
                if (i >= 0) {
                    String rest = path.substring(i + marker.length());
                    int slash = rest.indexOf('/');
                    String pkg = slash >= 0 ? rest.substring(0, slash) : rest;
                    if (pkg.contains(".")) return pkg;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    // ---------- Bingkai hasil (v1.9) ----------

    private ResultRow rr(int icon, int color, String label, String value) {
        return new ResultRow(icon, color, label, value);
    }

    private LinearLayout resultRowView(ResultRow row) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(9), dp(16), dp(9));
        r.setMinimumHeight(dp(50));
        r.addView(iconSquare(row.icon, row.color));
        TextView lab = txt(row.label, 15, TXT, false);
        lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(lab, new LinearLayout.LayoutParams(0, -2, 1f));
        if (row.value != null) {
            TextView val = txt(row.value, 15, SUB, false);
            val.setSingleLine(true);
            val.setEllipsize(android.text.TextUtils.TruncateAt.END);
            val.setFontFeatureSettings("tnum");
            val.setGravity(Gravity.END);
            val.setPadding(dp(8), 0, 0, 0);
            r.addView(val);
        }
        if (row.action != 0) {
            TextView ch = txt("›", 22, GRAY, false);
            ch.setPadding(dp(6), 0, 0, 0);
            r.addView(ch);
            r.setOnClickListener(v -> {
                if (row.action == 1) switchTab(1);
                else if (row.action == 2) openAllFilesPerm();
            });
            pressable(r);
        }
        return r;
    }

    /** Bingkai hasil presisi: header + baris-baris, tanpa paragraf. */
    private LinearLayout resultFrame(String title, List<ResultRow> rows,
                                     boolean warn, Runnable onClose) {
        LinearLayout g = group();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(12), dp(16), dp(12));
        head.setMinimumHeight(dp(54));
        head.addView(iconSquare(warn ? IconView.WARN : IconView.CHECK,
                warn ? ORANGE : GRN));
        TextView t = txt(title, 16, TXT, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (onClose != null) {
            TextView close = txt("Tutup", 15, BLUE, true);
            close.setPadding(dp(10), dp(8), 0, dp(8));
            close.setOnClickListener(v -> onClose.run());
            pressable(close);
            head.addView(close);
        }
        g.addView(head);
        if (rows != null) {
            for (ResultRow row : rows) {
                g.addView(separator(57));
                g.addView(resultRowView(row));
            }
        }
        return g;
    }

    /** Dialog hasil berbingkai (Sampah manual). */
    private void iosResultDialog(String title, List<ResultRow> rows) {
        try {
            Dialog d = new Dialog(this);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(CARD, 14));
            card.setClipToOutline(true);
            TextView t = txt(title, 17, TXT, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(20), dp(18), dp(20), dp(10));
            card.addView(t);
            for (ResultRow row : rows) {
                card.addView(separator(57));
                card.addView(resultRowView(row));
            }
            card.addView(separator(0));
            TextView ok = txt("OK", 17, BLUE, true);
            ok.setGravity(Gravity.CENTER);
            ok.setPadding(0, dp(14), 0, dp(14));
            ok.setOnClickListener(v -> d.dismiss());
            card.addView(ok);
            d.setContentView(card);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout(dp(320), ViewGroup.LayoutParams.WRAP_CONTENT);
                w.setDimAmount(0.55f);
            }
            d.show();
        } catch (Throwable t) {
            CrashLog.writeNonFatal("iosResultDialog", t);
            toast(title);
        }
    }

    // ---------- Lingkaran satu-tap Beranda ----------

    private LinearLayout buildOneTapCircle() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(0, dp(6), 0, dp(10));
        circleView = new CleanCircleView(this);
        circleView.setAnimEnabled(animEnabled());
        circleView.setTrackColor(CARD2);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int size = Math.min(dp(228), screenW - dp(72));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(size, size);
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        circleView.setLayoutParams(clp);
        boolean busy = oneTapState == CleanCircleView.SCANNING
                || oneTapState == CleanCircleView.CLEANING;
        if (busy) {
            String main = oneTapState == CleanCircleView.SCANNING
                    ? fmt(otFoundBytes)
                    : Math.round(oneTapProgress * 100) + "%";
            String sub = oneTapState == CleanCircleView.SCANNING
                    ? Math.round(oneTapProgress * 100) + "%" : L(oneTapStage);
            circleView.setState(oneTapState, main, sub);
            circleView.resetProgress();
            circleView.setProgress(oneTapProgress, null, null);
        } else if (oneTapState == CleanCircleView.RESULT) {
            circleView.setState(CleanCircleView.RESULT,
                    fmt(circleScanTotal), L("Bersihkan"));
        } else if (oneTapState == CleanCircleView.EMPTY) {
            circleView.setState(CleanCircleView.EMPTY, L("Sudah Bersih"), L("Pindai"));
            circleView.setProgress(1f, null, null);
        } else if (oneTapState == CleanCircleView.DONE) {
            circleView.setState(CleanCircleView.DONE, L("Selesai"), L(oneTapStage));
            circleView.setProgress(1f, null, null);
        } else {
            circleView.setState(CleanCircleView.IDLE, L("Pindai"), "");
        }
        circleView.setOnClickListener(v -> onCircleTap());
        pressable(circleView);
        wrap.addView(circleView);
        oneTapStageView = txt(busy ? oneTapStage : "", 14, SUB, false);
        oneTapStageView.setGravity(Gravity.CENTER);
        oneTapStageView.setPadding(dp(16), dp(10), dp(16), 0);
        if (busy) wrap.addView(oneTapStageView);
        if (busy) {
            TextView cancel = txt("Batal", 16, RED, true);
            cancel.setGravity(Gravity.CENTER);
            cancel.setPadding(dp(28), dp(12), dp(28), dp(12));
            cancel.setBackground(round(CARD2, 99));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            blp.topMargin = dp(10);
            blp.gravity = Gravity.CENTER_HORIZONTAL;
            cancel.setLayoutParams(blp);
            cancel.setOnClickListener(v -> cancelOneTap());
            pressable(cancel);
            wrap.addView(cancel);
        } else if (oneTapState == CleanCircleView.RESULT) {
            TextView fn = footnote("Belum ada yang dihapus. Ketuk Bersihkan untuk lanjut.");
            fn.setGravity(Gravity.CENTER);
            wrap.addView(fn);
            if (circleSummaryRows != null) wrap.addView(resultFrame(
                    "Hasil pindai", circleSummaryRows, false, null));
        } else {
            TextView fn = footnote("Pindai semua, bersihkan yang aman. Sisanya tinjau di Sampah.");
            fn.setGravity(Gravity.CENTER);
            wrap.addView(fn);
        }
        return wrap;
    }

    private void onCircleTap() {
        if (oneTapState == CleanCircleView.RESULT) startCircleClean();
        else if (oneTapState == CleanCircleView.IDLE
                || oneTapState == CleanCircleView.EMPTY
                || oneTapState == CleanCircleView.DONE) startCircleScan();
    }

    private LinearLayout oneTapResultCard() {
        return resultFrame(oneTapTitle == null ? "Selesai" : oneTapTitle,
                oneTapRows, oneTapNeedPerm,
                () -> { oneTapRows = null; oneTapTitle = null; switchTab(0); });
    }

    private long storageFree() {
        try {
            return new StatFs(Environment.getExternalStorageDirectory().getPath())
                    .getAvailableBytes();
        } catch (Throwable t) {
            return -1;
        }
    }

    private void setOneTapProgress(float p, String stage) {
        oneTapProgress = Math.max(oneTapProgress, Math.max(0f, Math.min(1f, p)));
        if (stage != null) oneTapStage = stage;
        runOnUiThread(() -> {
            if (currentTab != 0) return;
            if (circleView != null) {
                if (oneTapState == CleanCircleView.SCANNING) {
                    circleView.setProgress(oneTapProgress, fmt(otFoundBytes),
                            Math.round(oneTapProgress * 100) + "%");
                } else {
                    circleView.setProgress(oneTapProgress,
                            Math.round(oneTapProgress * 100) + "%", L(oneTapStage));
                }
            }
            if (oneTapStageView != null) oneTapStageView.setText(L(oneTapStage));
        });
    }

    private boolean circleGate() {
        if (oneTapRunning.get()) return false;
        if (scanning || boostBusy) {
            toast("Proses lain sedang berjalan, tunggu sampai selesai.");
            return false;
        }
        if (scanner == null || !subsystemsReady) {
            toast("Pemindai belum siap, coba lagi sebentar.");
            return false;
        }
        return oneTapRunning.compareAndSet(false, true);
    }

    private void bounceCircle() {
        if (circleView != null && animEnabled()) {
            circleView.animate().scaleX(0.96f).scaleY(0.96f).setDuration(110)
                    .withEndAction(() -> circleView.animate().scaleX(1f).scaleY(1f)
                            .setDuration(280)
                            .setInterpolator(new OvershootInterpolator(1.8f)).start())
                    .start();
        }
    }

    /** TAHAP 1: pindai saja, tidak menghapus apa pun. */
    private void startCircleScan() {
        if (!circleGate()) return;
        final long op = ++circleOpId;
        oneTapCancelled = false;
        oneTapRows = null;
        oneTapTitle = null;
        oneTapNeedPerm = false;
        circleScanItems = null;
        circleSummaryRows = null;
        circleReviewCount = 0;
        circleReviewBytes = 0;
        circleHeavyPkgs = null;
        circleCacheEst = -1;
        circleScanTotal = 0;
        otFoundBytes = 0;
        otLastFoundUi = 0;
        oneTapProgress = 0f;
        oneTapState = CleanCircleView.SCANNING;
        oneTapStage = "Memindai sampah…";
        boostBusy = true;
        scanning = true;
        bounceCircle();
        switchTab(0);
        setOneTapProgress(0.05f, "Memindai sampah…");
        try {
            scanner.startScan(new Scanner.Callback() {
                @Override
                public void onProgress(String status, int scannedFiles, long foundBytes) {
                    if (op != circleOpId || oneTapCancelled) return;
                    otFoundBytes = Math.max(otFoundBytes, foundBytes);
                    long now = System.currentTimeMillis();
                    if (now - otLastFoundUi < 100) return; // throttle count-up
                    otLastFoundUi = now;
                    // Persen ditahan selama pindai lokal (total file tidak
                    // diketahui): sweep berputar, angka ditemukan naik.
                    setOneTapProgress(0.05f, "Memindai sampah…");
                    runOnUiThread(() -> {
                        if (currentTab == 0 && oneTapStageView != null) {
                            oneTapStageView.setText(L(status + " • ditemukan "
                                    + fmt(otFoundBytes)));
                        }
                    });
                }

                @Override
                public void onComplete(List<Scanner.JunkItem> items) {
                    if (op != circleOpId) return;
                    scanning = false;
                    if (oneTapCancelled) { finishScanCancelled(op); return; }
                    setOneTapProgress(0.70f, "Memindai Android/data…");
                    if (powerReady()) {
                        shizuku.scanAndroidDirs((ok, exit, output) -> {
                            if (op != circleOpId) return;
                            if (oneTapCancelled) { finishScanCancelled(op); return; }
                            try {
                                if (ok) mergeShellScan(items, output);
                            } catch (Throwable t) {
                                CrashLog.writeNonFatal("circleMerge", t);
                            }
                            setOneTapProgress(0.90f, "Menghitung hasil pindai…");
                            finishCircleScan(op, items);
                        });
                    } else {
                        setOneTapProgress(0.90f, "Menghitung hasil pindai…");
                        finishCircleScan(op, items);
                    }
                }

                @Override
                public void onError(Exception e) {
                    if (op != circleOpId) return;
                    scanning = false;
                    if (oneTapCancelled) { finishScanCancelled(op); return; }
                    oneTapRunning.set(false);
                    boostBusy = false;
                    oneTapState = CleanCircleView.IDLE;
                    oneTapStage = "";
                    oneTapTitle = "Pindai gagal";
                    oneTapRows = java.util.Arrays.asList(
                            rr(IconView.WARN, RED, "Status", "Gagal"),
                            rr(IconView.TRASH, GRAY, "Dihapus", "Tidak ada"));
                    if (currentTab == 0) switchTab(0);
                }
            }, false); // pindai semuanya, tinjauan dihitung saja
        } catch (Throwable t) {
            CrashLog.writeNonFatal("circleScan", t);
            scanning = false;
            oneTapRunning.set(false);
            boostBusy = false;
            oneTapState = CleanCircleView.IDLE;
            oneTapTitle = "Pindai gagal";
            oneTapRows = java.util.Arrays.asList(
                    rr(IconView.WARN, RED, "Status", "Gagal"),
                    rr(IconView.TRASH, GRAY, "Dihapus", "Tidak ada"));
            if (currentTab == 0) switchTab(0);
        }
    }

    private void finishScanCancelled(long op) {
        if (op != circleOpId) return;
        scanning = false;
        oneTapRunning.set(false);
        boostBusy = false;
        oneTapState = CleanCircleView.IDLE;
        oneTapStage = "";
        circleScanItems = null;
        circleSummaryRows = null;
        oneTapTitle = "Pindai dibatalkan";
        oneTapRows = java.util.Arrays.asList(
                rr(IconView.WARN, ORANGE, "Status", "Dibatalkan"),
                rr(IconView.TRASH, GRAY, "Dihapus", "Tidak ada"));
        if (currentTab == 0) switchTab(0);
    }

    /** Baris ringkasan pindai lingkaran: semua fungsi, berbingkai. */
    private List<ResultRow> buildSummaryRows(List<Scanner.JunkItem> safe, long total,
                                             int bgCount, long when) {
        List<ResultRow> rows = new ArrayList<>();
        int safeCount = 0;
        for (Scanner.JunkCategory cat : Scanner.JunkCategory.values()) {
            if (!cat.defaultSelected) continue;
            long bytes = 0;
            int count = 0;
            for (Scanner.JunkItem it : safe) {
                if (it.category == cat) { bytes += it.sizeBytes; count++; }
            }
            if (count > 0) {
                safeCount += count;
                rows.add(rr(categoryIcon(cat), categoryColor(cat), cat.title,
                        count + " • " + fmt(bytes)));
            }
        }
        if (safeCount == 0) {
            rows.add(rr(IconView.TRASH, GRAY, "Sampah aman", "Tidak ada"));
        }
        if (circleReviewCount > 0) {
            rows.add(new ResultRow(IconView.WARN, ORANGE, "Perlu ditinjau",
                    circleReviewCount + " • " + fmt(circleReviewBytes), 1));
        }
        rows.add(rr(IconView.BOLT, ORANGE, "Cache aplikasi",
                circleCacheEst >= 0 ? fmt(circleCacheEst) : "Saat dibersihkan"));
        rows.add(rr(IconView.CHIP, INDIGO, "RAM latar", bgCount + " aplikasi"));
        int heavy = circleHeavyPkgs == null ? 0 : circleHeavyPkgs.size();
        rows.add(rr(IconView.GAUGE, RED, "Aplikasi berat", heavy + " aplikasi"));
        rows.add(rr(IconView.BATTERY, GRN, "Batasi latar",
                powerReady() ? heavy + " aplikasi" : "Butuh Shizuku/Root"));
        if (circleTemp > -100) {
            rows.add(rr(IconView.THERMO, RED, "Suhu",
                    String.format(loc(), "%.1f °C", circleTemp)));
        }
        if (circleBatt >= 0) {
            rows.add(rr(IconView.BATTERY, GRN, "Baterai",
                    Math.round(circleBatt) + "%"));
        }
        rows.add(rr(IconView.CLOCK, BLUE, "Waktu pindai",
                new java.text.SimpleDateFormat("HH:mm", loc())
                        .format(new java.util.Date(when))));
        if (Build.VERSION.SDK_INT >= 30 && !hasAllFilesAccess()) {
            rows.add(new ResultRow(IconView.FOLDER, ORANGE,
                    "Izin semua file", "Belum", 2));
        }
        return rows;
    }

    /** Estimasi cache semua aplikasi dari sistem; -1 bila tidak bisa diukur. */
    private long estimateAppCache() {
        if (!hasUsageAccess()) return -1;
        try {
            StorageStatsManager ssm = (StorageStatsManager)
                    getSystemService(STORAGE_STATS_SERVICE);
            if (ssm == null) return -1;
            long sum = 0;
            boolean any = false;
            for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
                try {
                    StorageStats st = ssm.queryStatsForPackage(
                            StorageManager.UUID_DEFAULT, ai.packageName,
                            Process.myUserHandle());
                    sum += Math.max(0, st.getCacheBytes());
                    any = true;
                } catch (Throwable ignored) {
                }
            }
            return any ? sum : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    private void finishCircleScan(long op, List<Scanner.JunkItem> items) {
        if (op != circleOpId) return;
        setOneTapProgress(0.85f, "Memindai aplikasi berat…");
        Runnable heavyDone = () -> new Thread(() -> {
            List<Scanner.JunkItem> safe = new ArrayList<>();
            List<Scanner.JunkItem> review = new ArrayList<>();
            long total = 0, reviewBytes = 0;
            for (Scanner.JunkItem it : items) {
                if (it.category.defaultSelected) {
                    it.selected = true;
                    safe.add(it);
                    total += it.sizeBytes;
                } else {
                    it.selected = false;
                    review.add(it);
                    reviewBytes += it.sizeBytes;
                }
            }
            int bg = 0;
            List<String[]> candidates = new ArrayList<>();
            try {
                candidates = backgroundCandidates();
                bg = candidates.size();
            } catch (Throwable ignored) { }
            List<String> heavy = heavyTargets(candidates);
            long cacheEst = estimateAppCache();
            double[] bat = readBattery();
            final long fTotal = total, fReviewBytes = reviewBytes;
            final int fBg = bg, fReview = review.size();
            runOnUiThread(() -> {
                if (op != circleOpId) return;
                if (oneTapCancelled) { finishScanCancelled(op); return; }
                oneTapRunning.set(false);
                boostBusy = false;
                scanning = false;
                circleScanItems = safe;
                circleScanTotal = fTotal;
                circleBgCount = fBg;
                circleReviewCount = fReview;
                circleReviewBytes = fReviewBytes;
                circleHeavyPkgs = heavy;
                circleCacheEst = cacheEst;
                circleTemp = bat[1];
                circleBatt = bat[0];
                circleScanTime = System.currentTimeMillis();
                circleSummaryRows = buildSummaryRows(safe, fTotal, fBg, circleScanTime);
                otFoundBytes = fTotal;
                oneTapProgress = 1f;
                oneTapStage = "";
                boolean actionable = !safe.isEmpty() || fBg > 0 || !heavy.isEmpty()
                        || cacheEst > 0 || powerReady();
                oneTapState = actionable
                        ? CleanCircleView.RESULT : CleanCircleView.EMPTY;
                junkItems = items; // tab Sampah: tinjauan siap dicentang
                if (currentTab == 0) switchTab(0);
                else toast("Pindai selesai: ditemukan " + fmt(fTotal) + ".");
            });
        }).start();
        if (powerReady() && cpuTop == null) {
            try {
                shizuku.dumpsysCpuinfo((ok, exit, output) -> {
                    if (op != circleOpId) return;
                    if (oneTapCancelled) { finishScanCancelled(op); return; }
                    if (ok) cpuTop = parseCpuTop(output);
                    heavyDone.run();
                });
            } catch (Throwable t) {
                heavyDone.run();
            }
        } else {
            heavyDone.run();
        }
    }

    /** TAHAP 2: bersihkan daftar hasil pindai yang sama. */
    private void startCircleClean() {
        if (circleScanItems == null) {
            oneTapState = CleanCircleView.IDLE;
            switchTab(0);
            return;
        }
        if (!circleGate()) return;
        final long op = ++circleOpId;
        oneTapCancelled = false;
        oneTapRows = null;
        oneTapTitle = null;
        oneTapNeedPerm = false;
        oneTapProgress = 0f;
        oneTapState = CleanCircleView.CLEANING;
        oneTapStage = "Membersihkan sampah…";
        otDeletedBytes = 0;
        otDeletedCount = 0;
        otFailedCount = 0;
        otTrimState = 0;
        otHeavyStopped = 0;
        otRestrictOk = 0;
        otRestrictFail = 0;
        otRamOk = false;
        otRamCount = 0;
        boostBusy = true;
        otStorageBefore = storageFree();
        otRamBefore = availRam();
        try { scanner.resetCancelled(); } catch (Throwable ignored) { }
        bounceCircle();
        switchTab(0);
        setOneTapProgress(0.05f, "Membersihkan sampah…");
        oneTapDeleteStage(new ArrayList<>(circleScanItems));
    }

    private void oneTapDeleteStage(List<Scanner.JunkItem> items) {
        if (oneTapCancelled) { finishOneTapCancelled(); return; }
        List<Scanner.JunkItem> safe = new ArrayList<>();
        for (Scanner.JunkItem it : items) {
            // Hanya kategori aman tercentang bawaan; APK lama/file besar/
            // duplikat tidak pernah masuk pindai aman, dan disaring lagi di sini.
            if (it.category.defaultSelected) {
                it.selected = true;
                safe.add(it);
            }
        }
        setOneTapProgress(0.05f, "Membersihkan sampah…");
        if (safe.isEmpty()) {
            oneTapTrimStage();
            return;
        }
        new Thread(() -> {
            List<Scanner.DeleteResult> results;
            try {
                results = scanner.deleteSelected(safe);
            } catch (Throwable t) {
                CrashLog.writeNonFatal("oneTapDelete", t);
                results = new ArrayList<>();
            }
            List<Scanner.JunkItem> failed = new ArrayList<>();
            for (Scanner.DeleteResult r : results) {
                if (r.success) {
                    otDeletedCount++;
                    otDeletedBytes += Math.max(r.freedBytes, 0);
                } else {
                    failed.add(r.item);
                }
            }
            // Item yang belum sempat diproses karena Batal ikut dihitung gagal.
            if (results.size() < safe.size()) {
                otFailedCount += safe.size() - results.size();
            }
            List<Scanner.JunkItem> shellQueue = new ArrayList<>();
            List<Scanner.JunkItem> remaining = new ArrayList<>();
            for (Scanner.JunkItem it : failed) {
                if (!oneTapCancelled && powerReady()
                        && (it.category == Scanner.JunkCategory.APP_CACHE
                        || it.category == Scanner.JunkCategory.CORPSE)) {
                    shellQueue.add(it);
                } else {
                    remaining.add(it);
                }
            }
            runOnUiThread(() -> oneTapShellDelete(shellQueue, 0, remaining, safe.size()));
        }).start();
    }

    private void oneTapShellDelete(List<Scanner.JunkItem> queue, int idx,
                                   List<Scanner.JunkItem> remaining, int totalSafe) {
        if (oneTapCancelled) {
            remaining.addAll(queue.subList(idx, queue.size()));
            junkItems = remaining;
            finishOneTapCancelled();
            return;
        }
        if (idx >= queue.size() || shizuku == null) {
            junkItems = remaining;
            otFailedCount += remaining.size();
            setOneTapProgress(0.35f, "Membersihkan cache aplikasi…");
            oneTapTrimStage();
            return;
        }
        Scanner.JunkItem it = queue.get(idx);
        setOneTapProgress(0.05f + 0.30f * (idx + 1) / Math.max(1, queue.size()),
                "Membersihkan sampah…");
        ShizukuHelper.ExecCallback cb = (ok, exit, output) -> {
            if (ok) {
                otDeletedCount++;
                otDeletedBytes += it.sizeBytes;
            } else {
                remaining.add(it);
            }
            oneTapShellDelete(queue, idx + 1, remaining, totalSafe);
        };
        try {
            if (it.category == Scanner.JunkCategory.APP_CACHE) {
                shizuku.deleteCacheContents(it.file.getAbsolutePath(), cb);
            } else {
                shizuku.deleteCorpse(it.file.getAbsolutePath(), cb);
            }
        } catch (Throwable t) {
            remaining.add(it);
            oneTapShellDelete(queue, idx + 1, remaining, totalSafe);
        }
    }

    private void oneTapTrimStage() {
        if (oneTapCancelled) { finishOneTapCancelled(); return; }
        setOneTapProgress(0.35f, "Membersihkan cache aplikasi…");
        if (!powerReady()) {
            otTrimState = 0;
            oneTapRestrictStage();
            return;
        }
        try {
            long total;
            try {
                total = new StatFs(Environment.getExternalStorageDirectory().getPath())
                        .getTotalBytes();
            } catch (Throwable t) {
                total = 0;
            }
            // Persen ditahan di 45% selama perintah blocking ini: tidak ada
            // persen tebakan dari timer.
            shizuku.trimCaches(total, (ok, exit, output) -> {
                otTrimState = ok ? 1 : 2;
                setOneTapProgress(0.50f, "Membatasi latar…");
                oneTapRestrictStage();
            });
        } catch (Throwable t) {
            CrashLog.writeNonFatal("oneTapTrim", t);
            otTrimState = 2;
            oneTapRestrictStage();
        }
    }

    /** Batasi latar aplikasi berat SEBELUM dihentikan (anti respawn). */
    private void oneTapRestrictStage() {
        if (oneTapCancelled) { finishOneTapCancelled(); return; }
        setOneTapProgress(0.50f, "Membatasi latar…");
        List<String> heavy = circleHeavyPkgs == null
                ? new ArrayList<>() : new ArrayList<>(circleHeavyPkgs);
        if (!powerReady() || heavy.isEmpty()) {
            oneTapHeavyStage();
            return;
        }
        restrictSeq(heavy, 0, true, new int[]{0, 0}, () -> {
            otRestrictOk = restrictOkFail[0];
            otRestrictFail = restrictOkFail[1];
            if (oneTapCancelled) { finishOneTapCancelled(); return; }
            setOneTapProgress(0.65f, "Menghentikan aplikasi berat…");
            oneTapHeavyStage();
        });
    }

    /** Hentikan aplikasi berat (CPU Cooler) di dalam lingkaran. */
    private void oneTapHeavyStage() {
        if (oneTapCancelled) { finishOneTapCancelled(); return; }
        setOneTapProgress(0.65f, "Menghentikan aplikasi berat…");
        List<String> heavy = circleHeavyPkgs == null
                ? new ArrayList<>() : new ArrayList<>(circleHeavyPkgs);
        if (heavy.isEmpty()) {
            oneTapRamStage();
            return;
        }
        if (powerReady()) {
            int[] okCount = {0};
            forceStopSeq(heavy, 0, okCount, () -> {
                otHeavyStopped = okCount[0];
                if (oneTapCancelled) { finishOneTapCancelled(); return; }
                setOneTapProgress(0.80f, "Mengosongkan RAM…");
                oneTapRamStage();
            });
        } else {
            new Thread(() -> {
                int n = 0;
                try {
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    if (am != null) {
                        for (String pkg : heavy) {
                            if (oneTapCancelled) break;
                            am.killBackgroundProcesses(pkg);
                            n++;
                        }
                    }
                } catch (Throwable t) {
                    CrashLog.writeNonFatal("oneTapHeavy", t);
                }
                otHeavyStopped = n;
                runOnUiThread(() -> {
                    if (oneTapCancelled) { finishOneTapCancelled(); return; }
                    setOneTapProgress(0.80f, "Mengosongkan RAM…");
                    oneTapRamStage();
                });
            }).start();
        }
    }

    private void oneTapRamStage() {
        if (oneTapCancelled) { finishOneTapCancelled(); return; }
        setOneTapProgress(0.80f, "Mengosongkan RAM…");
        Runnable after = () -> {
            setOneTapProgress(0.95f, "Mengukur hasil…");
            new Handler(Looper.getMainLooper()).postDelayed(this::finishOneTap, 900);
        };
        try {
            if (powerReady()) {
                shizuku.killAllBackground((ok, exit, output) -> {
                    otRamOk = ok;
                    otRamCount = circleBgCount;
                    after.run();
                });
            } else {
                new Thread(() -> {
                    int n = 0;
                    try {
                        List<String[]> candidates = backgroundCandidates();
                        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                        if (am != null) {
                            for (String[] c : candidates) {
                                if (oneTapCancelled) break;
                                am.killBackgroundProcesses(c[0]);
                                n++;
                            }
                        }
                    } catch (Throwable t) {
                        CrashLog.writeNonFatal("oneTapRam", t);
                    }
                    final int count = n;
                    runOnUiThread(() -> {
                        otRamOk = true;
                        otRamCount = count;
                        after.run();
                    });
                }).start();
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("oneTapRamStage", t);
            otRamOk = false;
            after.run();
        }
    }

    /** Nilai delta ringkas: +86,8 MB / Tidak berubah / -12 MB. */
    private String deltaValue(long before, long after) {
        if (before < 0 || after < 0) return fmt(Math.max(after, 0));
        long d = after - before;
        if (d > 0) return "+" + fmt(d);
        if (d == 0) return "Tidak berubah";
        return "-" + fmt(-d);
    }

    private List<ResultRow> oneTapResultRows(long storageAfter, long ramAfter) {
        List<ResultRow> rows = new ArrayList<>();
        rows.add(rr(IconView.STORAGE, BLUE, "Ruang bebas",
                deltaValue(otStorageBefore, storageAfter)));
        rows.add(rr(IconView.TRASH, TEAL, "Sampah aman",
                otDeletedCount + " • " + fmt(otDeletedBytes)));
        if (otFailedCount > 0) {
            rows.add(rr(IconView.WARN, ORANGE, "Gagal", otFailedCount + " item"));
        }
        rows.add(rr(IconView.BOLT, ORANGE, "Cache aplikasi",
                otTrimState == 1 ? "Bersih" : otTrimState == 2 ? "Gagal" : "Dilewati"));
        int heavy = circleHeavyPkgs == null ? 0 : circleHeavyPkgs.size();
        rows.add(rr(IconView.BATTERY, GRN, "Batasi latar",
                !powerReady() ? "Butuh Shizuku/Root"
                        : otRestrictFail > 0 ? otRestrictOk + " perintah"
                        : heavy + " aplikasi"));
        rows.add(rr(IconView.GAUGE, RED, "Aplikasi berat",
                otHeavyStopped + " dihentikan"));
        rows.add(rr(IconView.CHIP, INDIGO, "RAM",
                otRamOk ? deltaValue(otRamBefore, ramAfter) : "Gagal"));
        double tempAfter = readBattery()[1];
        if (tempAfter > -100) {
            rows.add(rr(IconView.THERMO, RED, "Suhu",
                    String.format(loc(), "%.1f °C", tempAfter)));
        }
        if (circleReviewCount > 0) {
            rows.add(new ResultRow(IconView.WARN, ORANGE, "Perlu ditinjau",
                    circleReviewCount + " • " + fmt(circleReviewBytes), 1));
        }
        if (oneTapNeedPerm) {
            rows.add(new ResultRow(IconView.FOLDER, ORANGE,
                    "Izin semua file", "Belum", 2));
        }
        return rows;
    }

    private void finishOneTap() {
        if (!oneTapRunning.compareAndSet(true, false)) return;
        boostBusy = false;
        scanning = false;
        if (oneTapCancelled) {
            oneTapStage = "";
            oneTapNeedPerm = Build.VERSION.SDK_INT >= 30 && !hasAllFilesAccess();
            oneTapTitle = "Dibatalkan";
            oneTapRows = oneTapResultRows(storageFree(), availRam());
            // Sisa item yang belum terhapus kembali ke keadaan Hasil agar
            // bisa dibersihkan lagi tanpa pindai ulang.
            if (junkItems != null && !junkItems.isEmpty()) {
                circleScanItems = new ArrayList<>(junkItems);
                long rem = 0;
                for (Scanner.JunkItem it : circleScanItems) rem += it.sizeBytes;
                circleScanTotal = rem;
                circleSummaryRows = buildSummaryRows(circleScanItems, rem,
                        circleBgCount, circleScanTime);
                oneTapState = CleanCircleView.RESULT;
            } else {
                circleScanItems = null;
                circleSummaryRows = null;
                oneTapState = CleanCircleView.IDLE;
            }
            if (currentTab == 0) switchTab(0);
            return;
        }
        long storageAfter = storageFree();
        long ramAfter = availRam();
        long storageDelta = (otStorageBefore >= 0 && storageAfter >= 0)
                ? storageAfter - otStorageBefore : 0;
        oneTapNeedPerm = Build.VERSION.SDK_INT >= 30 && !hasAllFilesAccess();
        oneTapTitle = "Selesai";
        oneTapRows = oneTapResultRows(storageAfter, ramAfter);
        circleScanItems = null;
        circleSummaryRows = null;
        oneTapState = CleanCircleView.DONE;
        oneTapProgress = 1f;
        oneTapStage = fmt(Math.max(0, storageDelta)) + " ruang bebas bertambah";
        try {
            if (prefs != null && storageDelta > 0) {
                long total = prefs.getLong("totalCleaned", 0) + storageDelta;
                prefs.edit().putLong("totalCleaned", total).apply();
            }
        } catch (Throwable ignored) {
        }
        apps = null; // ukuran/cache aplikasi berubah sesudah trim-caches
        if (currentTab == 0) switchTab(0);
        else toast("Pembersihan menyeluruh selesai.");
        // Lingkaran hijau sebentar, lalu kembali siap diketuk lagi.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (oneTapState == CleanCircleView.DONE && !oneTapRunning.get()) {
                oneTapState = CleanCircleView.IDLE;
                oneTapStage = "";
                if (currentTab == 0 && circleView != null) {
                    circleView.setState(CleanCircleView.IDLE, L("Pindai"), "");
                }
            }
        }, 5000);
    }

    private void finishOneTapCancelled() {
        oneTapCancelled = true;
        finishOneTap();
    }

    private void cancelOneTap() {
        boolean busyState = oneTapState == CleanCircleView.SCANNING
                || oneTapState == CleanCircleView.CLEANING;
        if (!oneTapRunning.get() && !busyState) return;
        oneTapCancelled = true;
        circleOpId++; // callback operasi yang dibatalkan jadi basi
        try { if (scanner != null) scanner.cancel(); } catch (Throwable ignored) { }
        oneTapStage = "Membatalkan…";
        if (circleView != null && currentTab == 0) {
            circleView.setProgress(oneTapProgress,
                    Math.round(oneTapProgress * 100) + "%", L(oneTapStage));
        }
        if (oneTapStageView != null) {
            oneTapStageView.setText(L("Membatalkan… tahap berikutnya dihentikan."));
        }
        if (oneTapState == CleanCircleView.SCANNING) {
            // Pindai dibatalkan: hasil parsial dibuang, tidak ada yang
            // terhapus, kembali ke Pindai. Callback pindai yang datang
            // belakangan diabaikan lewat opId.
            final long cancelOp = circleOpId;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (cancelOp != circleOpId) return;
                scanning = false;
                oneTapRunning.set(false);
                boostBusy = false;
                oneTapState = CleanCircleView.IDLE;
                oneTapStage = "";
                circleScanItems = null;
                circleSummaryRows = null;
                oneTapTitle = "Pindai dibatalkan";
                oneTapRows = java.util.Arrays.asList(
                        rr(IconView.WARN, ORANGE, "Status", "Dibatalkan"),
                        rr(IconView.TRASH, GRAY, "Dihapus", "Tidak ada"));
                if (currentTab == 0) switchTab(0);
            }, 350);
        } else {
            new Handler(Looper.getMainLooper()).postDelayed(this::finishOneTap, 350);
        }
    }

    // ---------- Beranda ----------

    private void renderBeranda(LinearLayout p) {
        p.addView(largeTitle("PadmaClean"));
        try {
            p.addView(buildOneTapCircle());
            if (oneTapRows != null) p.addView(oneTapResultCard());
        } catch (Throwable t) {
            CrashLog.writeNonFatal("oneTapCircle", t);
        }

        // Penyimpanan + RAM (subsistem sendiri, gagal = kartu error)
        try {
            File ext = Environment.getExternalStorageDirectory();
            StatFs sf = new StatFs(ext.getPath());
            long total = sf.getTotalBytes();
            long free = sf.getAvailableBytes();
            long used = total - free;
            int pct = total > 0 ? (int) (used * 100 / total) : 0;

            LinearLayout g = group();
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.VERTICAL);
            head.setPadding(dp(16), dp(16), dp(16), dp(6));
            TextView freeTv = txt(fmt(free), 34, TXT, true);
            head.addView(freeTv);
            countUpBytes(freeTv, free);
            head.addView(txt("bebas dari " + fmt(total) + " • terpakai " + pct + "%", 15, SUB, false));
            g.addView(head);
            g.addView(storageBar(pct));
            g.addView(separator(57));
            g.addView(iosRow(IconView.STORAGE, BLUE, "Penyimpanan terpakai",
                    fmt(used), SUB, false, null));
            try {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                if (am != null) {
                    am.getMemoryInfo(mi);
                    g.addView(separator(57));
                    g.addView(iosRow(IconView.CHIP, INDIGO, "RAM tersedia",
                            fmt(mi.availMem) + " / " + fmt(mi.totalMem), SUB, false, null));
                }
            } catch (Throwable t) {
                CrashLog.writeNonFatal("RAM", t);
            }
            p.addView(g);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("storage", t);
            p.addView(errorCard("Info penyimpanan tidak bisa dibaca di HP ini."));
        }

        // Ringkasan Boost (angka asli, ketuk ke tab Boost)
        try {
            p.addView(sectionHeader("Performa"));
            LinearLayout bg2 = group();
            ActivityManager.MemoryInfo mi2 = new ActivityManager.MemoryInfo();
            ActivityManager am2 = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            String ramVal = "-";
            if (am2 != null) {
                am2.getMemoryInfo(mi2);
                ramVal = fmt(mi2.availMem) + " bebas";
            }
            bg2.addView(iosRow(IconView.CHIP, INDIGO, "RAM", ramVal, SUB, true,
                    v -> switchTab(2)));
            bg2.addView(separator(57));
            double[] bat = readBattery();
            bg2.addView(iosRow(IconView.THERMO, RED, "Suhu baterai",
                    bat[1] > -100 ? String.format(loc(), "%.1f °C", bat[1]) : "-",
                    SUB, true, v -> switchTab(2)));
            bg2.addView(separator(57));
            bg2.addView(iosRow(IconView.BATTERY, GRN, "Baterai",
                    bat[0] >= 0 ? Math.round(bat[0]) + "%" : "-", SUB, true,
                    v -> switchTab(2)));
            p.addView(bg2);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("boostSummary", t);
        }

        // Shizuku
        p.addView(sectionHeader("Akses istimewa"));
        LinearLayout sg = group();
        String status;
        int statusColor;
        if (!subsystemsReady) {
            status = "Memuat...";
            statusColor = SUB;
        } else if (shizukuReady()) {
            status = "Aktif";
            statusColor = GRN;
        } else if (shizukuAlive()) {
            status = "Izin belum diberikan";
            statusColor = ORANGE;
        } else if (shizukuInstalled()) {
            status = "Belum aktif";
            statusColor = ORANGE;
        } else {
            status = "Belum terpasang";
            statusColor = RED;
        }
        sg.addView(iosRow(IconView.SHIELD, shizukuReady() ? GRN : GRAY, "Shizuku",
                status, statusColor, false, null));
        if (subsystemsReady && !shizukuReady()) {
            sg.addView(separator(57));
            sg.addView(iosRow(IconView.KEY, BLUE, "Minta Izin Shizuku", null, SUB, true,
                    v -> requestShizuku()));
        }
        sg.addView(separator(57));
        sg.addView(iosRow(IconView.BOLT, ORANGE, "Buka Aplikasi Shizuku", null, SUB, true,
                v -> openShizukuApp()));
        sg.addView(separator(57));
        sg.addView(iosRow(IconView.KEY, rootGranted() ? GRN : GRAY, "Root",
                rootStatusText(), rootGranted() ? GRN : ORANGE, false, null));
        if (!rootGranted()) {
            sg.addView(separator(57));
            sg.addView(iosRow(IconView.KEY, BLUE, "Minta Akses Root", null, SUB, true,
                    v -> requestRoot()));
        }
        p.addView(sg);
        // Riwayat
        p.addView(sectionHeader("Riwayat"));
        LinearLayout rg = group();
        long lastBytes = prefs != null ? prefs.getLong("lastScanBytes", -1) : -1;
        if (lastBytes >= 0) {
            long lastTime = prefs.getLong("lastScanTime", 0);
            int lastCount = prefs.getInt("lastScanCount", 0);
            String when = new SimpleDateFormat("d MMM yyyy HH:mm", loc())
                    .format(new Date(lastTime));
            rg.addView(iosRow(IconView.CLOCK, GRAY, "Pindai terakhir",
                    fmt(lastBytes) + " • " + lastCount + " item", SUB, false, null));
            rg.addView(separator(57));
            rg.addView(iosRow(IconView.CLOCK, GRAY, "Waktu pindai", when, SUB, false, null));
        } else {
            rg.addView(iosRow(IconView.CLOCK, GRAY, "Pindai terakhir", "Belum pernah", SUB, false, null));
        }
        rg.addView(separator(57));
        long cleaned = prefs != null ? prefs.getLong("totalCleaned", 0) : 0;
        rg.addView(iosRow(IconView.SPARKLE, GRN, "Total sudah dibersihkan",
                fmt(cleaned), GRN, false, null));
        p.addView(rg);
    }

    private View storageBar(int pct) {
        return animBar(pct, pct >= 90 ? RED : pct >= 75 ? ORANGE : BLUE);
    }

    private void openShizukuApp() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i != null) startActivity(i);
            else toast("Aplikasi Shizuku belum terpasang di HP ini.");
        } catch (Throwable t) {
            toast("Aplikasi Shizuku belum terpasang di HP ini.");
        }
    }

    // ---------- Sampah ----------

    private int categoryIcon(Scanner.JunkCategory cat) {
        switch (cat) {
            case APP_CACHE: return IconView.BOLT;
            case CORPSE: return IconView.BOX;
            case EMPTY_FOLDER: return IconView.FOLDER;
            case TEMP_CACHE: return IconView.CLOCK;
            case OLD_APK: return IconView.DOC;
            case LARGE_FILE: return IconView.FILE;
            case DUPLICATE: return IconView.COPY;
            default: return IconView.TRASH;
        }
    }

    private int categoryColor(Scanner.JunkCategory cat) {
        switch (cat) {
            case APP_CACHE: return ORANGE;
            case CORPSE: return PINK;
            case EMPTY_FOLDER: return BLUE;
            case TEMP_CACHE: return TEAL;
            case OLD_APK: return INDIGO;
            case LARGE_FILE: return RED;
            case DUPLICATE: return GRN;
            default: return GRAY;
        }
    }

    private void renderSampah(LinearLayout p) {
        p.addView(largeTitle("Sampah"));
        if (scanning) {
            LinearLayout g = group();
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setGravity(Gravity.CENTER_HORIZONTAL);
            body.setPadding(dp(20), dp(28), dp(20), dp(20));
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(ColorStateList.valueOf(BLUE));
            body.addView(pb);
            scanStatusView = txt(scanStatus, 15, SUB, false);
            scanStatusView.setGravity(Gravity.CENTER);
            scanStatusView.setPadding(0, dp(16), 0, dp(6));
            body.addView(scanStatusView);
            g.addView(body);
            p.addView(g);
            p.addView(primaryBtn("Batalkan Pindai", CARD2, v -> {
                if (oneTapRunning.get()) {
                    cancelOneTap();
                    switchTab(0);
                    return;
                }
                try { if (scanner != null) scanner.cancel(); } catch (Throwable ignored) { }
                scanning = false;
                switchTab(1);
            }));
            return;
        }
        if (junkItems == null) {
            LinearLayout g = group();
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setGravity(Gravity.CENTER_HORIZONTAL);
            body.setPadding(dp(24), dp(30), dp(24), dp(24));
            IconView iv = new IconView(this, IconView.SPARKLE, BLUE);
            body.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));
            TextView t = txt("Belum ada hasil pindai", 20, TXT, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(14), 0, dp(6));
            body.addView(t);
            TextView d = txt("Foto, video, dan dokumen aman.", 15, SUB, false);
            d.setGravity(Gravity.CENTER);
            d.setLineSpacing(0, 1.3f);
            body.addView(d);
            g.addView(body);
            p.addView(g);
            if (!hasAllFilesAccess() && Build.VERSION.SDK_INT >= 30) {
                p.addView(footnote("Tanpa izin semua file, hasil bisa tidak lengkap."));
                p.addView(primaryBtn("Beri Izin Akses Semua File", CARD2, v -> openAllFilesPerm()));
            }
            p.addView(primaryBtn("Pindai Sekarang", BLUE, v -> startScan()));
            return;
        }

        long totalFound = 0;
        for (Scanner.JunkItem it : junkItems) totalFound += it.sizeBytes;
        LinearLayout head = group();
        LinearLayout hb = new LinearLayout(this);
        hb.setOrientation(LinearLayout.VERTICAL);
        hb.setPadding(dp(16), dp(16), dp(16), dp(14));
        hb.addView(txt(fmt(totalFound), 34, TXT, true));
        summaryView = txt("", 15, SUB, false);
        hb.addView(summaryView);
        head.addView(hb);
        head.addView(separator(16));
        head.addView(iosRow(IconView.SPARKLE, BLUE, "Pindai Ulang", null, SUB, true,
                v -> startScan()));
        p.addView(head);

        if (junkItems.isEmpty()) {
            LinearLayout g = group();
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setGravity(Gravity.CENTER_HORIZONTAL);
            body.setPadding(dp(24), dp(28), dp(24), dp(28));
            body.addView(new IconView(this, IconView.CHECK, GRN),
                    new LinearLayout.LayoutParams(dp(48), dp(48)));
            TextView t = txt("Bersih", 20, TXT, true);
            t.setPadding(0, dp(12), 0, dp(4));
            body.addView(t);
            body.addView(txt("Tidak ada sampah yang ditemukan.", 15, SUB, false));
            g.addView(body);
            p.addView(g);
            return;
        }

        for (Scanner.JunkCategory cat : Scanner.JunkCategory.values()) {
            List<Scanner.JunkItem> inCat = new ArrayList<>();
            long catSize = 0;
            for (Scanner.JunkItem it : junkItems) {
                if (it.category == cat) { inCat.add(it); catSize += it.sizeBytes; }
            }
            if (inCat.isEmpty()) continue;
            inCat.sort((a, b2) -> Long.compare(b2.sizeBytes, a.sizeBytes));

            p.addView(sectionHeader(cat.title));
            LinearLayout g = group();
            boolean allSel = true;
            for (Scanner.JunkItem it : inCat) if (!it.selected) { allSel = false; break; }
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(8), dp(4), dp(16), dp(4));
            header.setMinimumHeight(dp(52));
            CheckBox hcb = iosCheck(allSel);
            hcb.setOnCheckedChangeListener((btn, checked) -> {
                for (Scanner.JunkItem it : inCat) it.selected = checked;
                switchTab(1);
            });
            header.addView(hcb);
            header.addView(iconSquare(categoryIcon(cat), categoryColor(cat)));
            TextView ht = txt(inCat.size() + " item", 17, TXT, false);
            header.addView(ht, new LinearLayout.LayoutParams(0, -2, 1f));
            header.addView(txt(fmt(catSize), 17, SUB, false));
            g.addView(header);

            int shown = 0;
            for (Scanner.JunkItem it : inCat) {
                if (shown >= 300) break;
                shown++;
                g.addView(separator(112));
                LinearLayout r = new LinearLayout(this);
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(8), dp(4), dp(16), dp(4));
                r.setMinimumHeight(dp(52));
                CheckBox cb = iosCheck(it.selected);
                cb.setOnCheckedChangeListener((btn, checked) -> {
                    it.selected = checked;
                    updateSummary();
                });
                r.addView(cb);
                String junkPkg = pkgFromJunkPath(it);
                if (junkPkg != null && scanner != null && scanner.isInstalled(junkPkg)) {
                    r.addView(appIconView(junkPkg, 36));
                } else {
                    // Slot ikon selalu ada agar teks semua baris sejajar.
                    FrameLayout slot = new FrameLayout(this);
                    slot.setBackground(round(categoryColor(cat), 9));
                    IconView civ = new IconView(this, categoryIcon(cat), ONBTN);
                    FrameLayout.LayoutParams clp2 = new FrameLayout.LayoutParams(dp(20), dp(20));
                    clp2.gravity = Gravity.CENTER;
                    slot.addView(civ, clp2);
                    LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(dp(36), dp(36));
                    slp2.rightMargin = dp(12);
                    slot.setLayoutParams(slp2);
                    r.addView(slot);
                }
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView name = txtRaw(it.file.getName(), 16, TXT, false);
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                texts.addView(name);
                TextView path = txtRaw(shortPath(it.file.getAbsolutePath()), 13, SUB, false);
                path.setSingleLine(true);
                path.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                texts.addView(path);
                r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView sz = txt(fmt(it.sizeBytes), 15, SUB, false);
                sz.setPadding(dp(8), 0, 0, 0);
                r.addView(sz);
                g.addView(r);
            }
            if (inCat.size() > shown) {
                g.addView(separator(112));
                g.addView(iosRow(0, GRAY, "+" + (inCat.size() - shown)
                        + " item lain (mengikuti centang kategori)", null, SUB, false, null));
            }
            p.addView(g);
        }

        cleanBtn = primaryBtn("", RED, v -> confirmClean());
        p.addView(cleanBtn);
        updateSummary();
    }

    private void updateSummary() {
        if (junkItems == null) return;
        int n = 0;
        long bytes = 0;
        for (Scanner.JunkItem it : junkItems) {
            if (it.selected) { n++; bytes += it.sizeBytes; }
        }
        if (summaryView != null) {
            summaryView.setText(L(junkItems.size() + " item ditemukan • terpilih "
                    + n + " item • " + fmt(bytes)));
        }
        if (cleanBtn != null) {
            cleanBtn.setText(L("Bersihkan Terpilih (" + n + " item • " + fmt(bytes) + ")"));
            cleanBtn.setAlpha(n == 0 ? 0.4f : 1f);
        }
    }

    private void startScan() {
        if (oneTapRunning.get()) {
            toast("Pembersihan lingkaran sedang berjalan.");
            return;
        }
        if (scanner == null) {
            toast("Pemindai belum siap, coba lagi sebentar.");
            initSubsystems();
            return;
        }
        try {
            if (Build.VERSION.SDK_INT <= 32
                    && checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 7);
            }
        } catch (Throwable ignored) {
        }
        scanning = true;
        scanStatus = "Memulai pindai...";
        if (currentTab == 1) switchTab(1);
        try {
            scanner.startScan(new Scanner.Callback() {
                @Override
                public void onProgress(String status, int scannedFiles, long foundBytes) {
                    scanStatus = status + "\n" + scannedFiles + " file diperiksa • ditemukan " + fmt(foundBytes);
                    runOnUiThread(() -> {
                        if (scanStatusView != null && currentTab == 1) scanStatusView.setText(L(scanStatus));
                    });
                }

                @Override
                public void onComplete(List<Scanner.JunkItem> items) {
                    if (powerReady()) {
                        scanStatus = "Memindai Android/data lewat mode kuat...";
                        runOnUiThread(() -> {
                            if (scanStatusView != null && currentTab == 1) scanStatusView.setText(L(scanStatus));
                        });
                        shizuku.scanAndroidDirs((ok, exit, output) -> {
                            if (ok) mergeShellScan(items, output);
                            finishScan(items);
                        });
                    } else {
                        finishScan(items);
                    }
                }

                @Override
                public void onError(Exception e) {
                    scanning = false;
                    runOnUiThread(() -> {
                        toast("Pindai gagal: " + e.getMessage());
                        if (currentTab == 1) switchTab(1);
                    });
                }
            });
        } catch (Throwable t) {
            CrashLog.writeNonFatal("startScan", t);
            scanning = false;
            toast("Pindai gagal dimulai.");
            if (currentTab == 1) switchTab(1);
        }
    }

    private void mergeShellScan(List<Scanner.JunkItem> items, String output) {
        Set<String> existing = new HashSet<>();
        for (Scanner.JunkItem it : items) existing.add(it.file.getAbsolutePath());
        File root = Environment.getExternalStorageDirectory();
        for (String line : output.split("\n")) {
            String[] f = line.trim().split("\\|");
            try {
                if (f.length == 5 && f[0].equals("data")) {
                    String pkg = f[1];
                    if (pkg.equals(getPackageName()) || !pkg.contains(".")) continue;
                    long cacheKb = Long.parseLong(f[2]);
                    long codeKb = Long.parseLong(f[3]);
                    long totalKb = Long.parseLong(f[4]);
                    File dir = new File(root, "Android/data/" + pkg);
                    if (!scanner.isInstalled(pkg)) {
                        if (!existing.contains(dir.getAbsolutePath())) {
                            items.add(new Scanner.JunkItem(dir, Scanner.JunkCategory.CORPSE,
                                    totalKb * 1024, true, "Android/data/" + pkg + " (Shizuku)"));
                            existing.add(dir.getAbsolutePath());
                        }
                    } else {
                        addCacheItem(items, existing, new File(dir, "cache"), cacheKb, pkg + "/cache");
                        addCacheItem(items, existing, new File(dir, "code_cache"), codeKb, pkg + "/code_cache");
                    }
                } else if (f.length == 3 && f[0].equals("obb")) {
                    String pkg = f[1];
                    if (pkg.equals(getPackageName()) || !pkg.contains(".")) continue;
                    long totalKb = Long.parseLong(f[2]);
                    File dir = new File(root, "Android/obb/" + pkg);
                    if (!scanner.isInstalled(pkg) && !existing.contains(dir.getAbsolutePath())) {
                        items.add(new Scanner.JunkItem(dir, Scanner.JunkCategory.CORPSE,
                                totalKb * 1024, true, "Android/obb/" + pkg + " (Shizuku)"));
                        existing.add(dir.getAbsolutePath());
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private void addCacheItem(List<Scanner.JunkItem> items, Set<String> existing,
                              File dir, long kb, String note) {
        if (kb <= 0 || existing.contains(dir.getAbsolutePath())) return;
        items.add(new Scanner.JunkItem(dir, Scanner.JunkCategory.APP_CACHE,
                kb * 1024, true, note + " (Shizuku)"));
        existing.add(dir.getAbsolutePath());
    }

    private void finishScan(List<Scanner.JunkItem> items) {
        scanning = false;
        junkItems = items;
        long total = 0;
        for (Scanner.JunkItem it : items) total += it.sizeBytes;
        try {
            if (prefs != null) prefs.edit()
                    .putLong("lastScanBytes", total)
                    .putInt("lastScanCount", items.size())
                    .putLong("lastScanTime", System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {
        }
        final long totalFound = total;
        runOnUiThread(() -> {
            if (currentTab == 1) switchTab(1);
            else toast("Pindai selesai: " + fmt(totalFound) + " ditemukan.");
        });
    }

    private void confirmClean() {
        if (junkItems == null) return;
        int n = 0;
        long bytes = 0;
        for (Scanner.JunkItem it : junkItems) {
            if (it.selected) { n++; bytes += it.sizeBytes; }
        }
        if (n == 0) {
            toast("Tidak ada item terpilih.");
            return;
        }
        iosAlert("Bersihkan " + n + " item?",
                "Total " + fmt(bytes) + " akan dihapus permanen. Item yang gagal dihapus lokal "
                        + "akan dicoba lewat mode kuat bila tersedia.",
                "Bersihkan", RED, this::doClean);
    }

    private void doClean() {
        try { if (scanner != null) scanner.resetCancelled(); } catch (Throwable ignored) { }
        List<Scanner.JunkItem> selected = new ArrayList<>();
        for (Scanner.JunkItem it : junkItems) if (it.selected) selected.add(it);
        toast("Membersihkan...");
        new Thread(() -> {
            List<Scanner.DeleteResult> results;
            try {
                results = scanner.deleteSelected(selected);
            } catch (Throwable t) {
                CrashLog.writeNonFatal("deleteSelected", t);
                results = new ArrayList<>();
            }
            List<Scanner.JunkItem> failed = new ArrayList<>();
            long[] freed = {0};
            int[] okCount = {0};
            for (Scanner.DeleteResult r : results) {
                if (r.success) {
                    okCount[0]++;
                    freed[0] += Math.max(r.freedBytes, 0);
                    runOnUiThread(() -> junkItems.remove(r.item));
                } else {
                    failed.add(r.item);
                }
            }
            List<Scanner.JunkItem> shellQueue = new ArrayList<>();
            for (Scanner.JunkItem it : failed) {
                if (powerReady() && (it.category == Scanner.JunkCategory.APP_CACHE
                        || it.category == Scanner.JunkCategory.CORPSE)) {
                    shellQueue.add(it);
                }
            }
            runOnUiThread(() -> cleanViaShell(shellQueue, 0, okCount, freed, selected.size()));
        }).start();
    }

    private void cleanViaShell(List<Scanner.JunkItem> queue, int idx,
                               int[] okCount, long[] freed, int totalSelected) {
        if (idx >= queue.size() || shizuku == null) {
            finishClean(okCount[0], freed[0], totalSelected);
            return;
        }
        Scanner.JunkItem it = queue.get(idx);
        ShizukuHelper.ExecCallback cb = (ok, exit, output) -> {
            if (ok) {
                okCount[0]++;
                freed[0] += it.sizeBytes;
                junkItems.remove(it);
            }
            cleanViaShell(queue, idx + 1, okCount, freed, totalSelected);
        };
        if (it.category == Scanner.JunkCategory.APP_CACHE) {
            shizuku.deleteCacheContents(it.file.getAbsolutePath(), cb);
        } else {
            shizuku.deleteCorpse(it.file.getAbsolutePath(), cb);
        }
    }

    private void finishClean(int okCount, long freed, int totalSelected) {
        try {
            if (prefs != null) {
                long total = prefs.getLong("totalCleaned", 0) + freed;
                prefs.edit().putLong("totalCleaned", total).apply();
            }
        } catch (Throwable ignored) {
        }
        int failed = totalSelected - okCount;
        List<ResultRow> rows = rowsOf(
                rr(IconView.TRASH, TEAL, "Berhasil", okCount + " item"),
                rr(IconView.STORAGE, BLUE, "Ruang bebas", "+" + fmt(freed)));
        if (failed > 0) {
            rows.add(rr(IconView.WARN, ORANGE, "Gagal", failed + " item"));
        }
        iosResultDialog("Pembersihan selesai", rows);
        if (currentTab == 1) switchTab(1);
    }

    // ---------- Boost (RAM / CPU Cooler / Battery Saver / lainnya) ----------
    // Semua angka dari sensor/sistem asli. Tidak ada suhu/persen palsu:
    // hasil aksi diukur ulang sesudahnya dan ditampilkan apa adanya.

    /** {level%, suhu°C, health, status, plugged, sisaChargeMs} dari sistem. */
    private double[] readBattery() {
        double[] out = {-1, -999, 0, 0, 0, -1};
        try {
            Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) {
                int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) out[0] = level * 100.0 / scale;
                int temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -9990);
                if (temp > -9990) out[1] = temp / 10.0;
                out[2] = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0);
                out[3] = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
                out[4] = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            }
            if (Build.VERSION.SDK_INT >= 28) {
                BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
                if (bm != null) out[5] = bm.computeChargeTimeRemaining();
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("readBattery", t);
        }
        return out;
    }

    private String batteryHealthLabel(int h) {
        switch (h) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Baik";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Terlalu panas";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Rusak";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Tegangan berlebih";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Terlalu dingin";
            default: return "Tidak diketahui";
        }
    }

    private String batteryStatusLabel(double[] b) {
        int st = (int) b[3];
        if (st == BatteryManager.BATTERY_STATUS_CHARGING) {
            String s = "Mengisi daya";
            if (b[5] > 0) {
                long min = (long) (b[5] / 60000);
                s += " • penuh ±" + (min >= 60 ? (min / 60) + " jam " + (min % 60) + " mnt"
                        : min + " menit") + " lagi";
            }
            return s;
        }
        if (st == BatteryManager.BATTERY_STATUS_FULL) return "Penuh";
        if (st == BatteryManager.BATTERY_STATUS_DISCHARGING) return "Memakai baterai";
        if (st == BatteryManager.BATTERY_STATUS_NOT_CHARGING) return "Tidak mengisi";
        return "Tidak diketahui";
    }

    private String thermalLabel() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) {
                    switch (pm.getCurrentThermalStatus()) {
                        case PowerManager.THERMAL_STATUS_NONE: return "Normal";
                        case PowerManager.THERMAL_STATUS_LIGHT: return "Ringan";
                        case PowerManager.THERMAL_STATUS_MODERATE: return "Sedang";
                        case PowerManager.THERMAL_STATUS_SEVERE: return "Berat";
                        case PowerManager.THERMAL_STATUS_CRITICAL: return "Kritis";
                        case PowerManager.THERMAL_STATUS_EMERGENCY: return "Darurat";
                        case PowerManager.THERMAL_STATUS_SHUTDOWN: return "Mati darurat";
                        default: return "Tidak diketahui";
                    }
                }
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("thermal", t);
        }
        return "Tidak tersedia";
    }

    private long availRam() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am == null) return -1;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.availMem;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Paket yang tidak pernah disentuh aksi Boost. */
    private Set<String> whitelistPkgs() {
        Set<String> w = new HashSet<>();
        w.add(getPackageName());
        w.add("moe.shizuku.privileged.api");
        w.add("android");
        w.add("com.android.systemui");
        w.add("com.android.settings");
        w.add("com.android.phone");
        w.add("com.google.android.gms");
        w.add("com.google.android.gsf");
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = getPackageManager()
                    .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) w.add(ri.activityInfo.packageName);
        } catch (Throwable ignored) {
        }
        try {
            String ime = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime != null && ime.contains("/")) w.add(ime.split("/")[0]);
        } catch (Throwable ignored) {
        }
        return w;
    }

    private boolean isSystemPkg(String pkg) {
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (Throwable t) {
            return true;
        }
    }

    private String appLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Throwable t) {
            return pkg;
        }
    }

    /**
     * Kandidat aplikasi latar yang boleh dihentikan: proses berjalan yang
     * terlihat sistem + aplikasi yang baru dipakai (izin akses penggunaan).
     * Android modern menyembunyikan sebagian besar proses aplikasi lain
     * tanpa Shizuku, jadi daftar ini jujur diberi label sumbernya.
     * Hasil per item: {paket, label, sumber}.
     */
    private List<String[]> backgroundCandidates() {
        List<String[]> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Set<String> white = whitelistPkgs();
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am != null) {
                List<ActivityManager.RunningAppProcessInfo> procs = am.getRunningAppProcesses();
                if (procs != null) {
                    for (ActivityManager.RunningAppProcessInfo pi : procs) {
                        if (pi.pkgList == null) continue;
                        if (pi.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) continue;
                        for (String pkg : pi.pkgList) {
                            if (white.contains(pkg) || seen.contains(pkg) || isSystemPkg(pkg)) continue;
                            seen.add(pkg);
                            out.add(new String[]{pkg, appLabel(pkg), "berjalan di latar"});
                        }
                    }
                }
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("runningProcs", t);
        }
        try {
            if (hasUsageAccess()) {
                android.app.usage.UsageStatsManager usm =
                        (android.app.usage.UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
                if (usm != null) {
                    long now = System.currentTimeMillis();
                    List<android.app.usage.UsageStats> stats = usm.queryUsageStats(
                            android.app.usage.UsageStatsManager.INTERVAL_DAILY,
                            now - 24L * 3600 * 1000, now);
                    if (stats != null) {
                        stats.sort((a, b) -> Long.compare(b.getLastTimeUsed(), a.getLastTimeUsed()));
                        for (android.app.usage.UsageStats us : stats) {
                            String pkg = us.getPackageName();
                            if (white.contains(pkg) || seen.contains(pkg) || isSystemPkg(pkg)) continue;
                            if (us.getTotalTimeInForeground() <= 0) continue;
                            seen.add(pkg);
                            out.add(new String[]{pkg, appLabel(pkg), "baru dipakai"});
                            if (out.size() >= 20) break;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("usageStats", t);
        }
        return out;
    }

    private boolean statesLoading = false;

    /** Ambil keadaan asli dari sistem lewat Shizuku (switch, beku, CPU). */
    private void refreshBoostStates() {
        if (!powerReady() || statesLoading) return;
        statesLoading = true;
        shizuku.settingsGet("low_power", (ok, exit, output) -> {
            if (ok) lowPowerState = "1".equals(output.trim());
            shizuku.settingsGet("auto_sync", (ok2, exit2, output2) -> {
                if (ok2) autoSyncState = "1".equals(output2.trim());
                shizuku.listDisabled((ok3, exit3, output3) -> {
                    if (ok3) {
                        List<String> frozen = new ArrayList<>();
                        for (String line : output3.split("\n")) {
                            String t = line.trim();
                            if (t.startsWith("package:")) frozen.add(t.substring(8).trim());
                        }
                        frozenApps = frozen;
                    }
                    statesLoading = false;
                    if (currentTab == 2) switchTab(2);
                });
            });
        });
        if (cpuTop == null && !cpuLoading) loadCpuTop();
    }

    /** Parse dumpsys cpuinfo: hanya paket terpasang, gabung duplikat. */
    private List<String[]> parseCpuTop(String output) {
        List<String[]> top = new ArrayList<>();
        if (output == null) return top;
        Map<String, Double> byPkg = new HashMap<>();
        Pattern pat = Pattern.compile(
                "^\\s*([0-9]+(?:\\.[0-9]+)?)%\\s+\\d+/([A-Za-z0-9_.]+)(?::[^\\s:]*)?:");
        for (String line : output.split("\n")) {
            Matcher m = pat.matcher(line);
            if (!m.find()) continue;
            String pkg = m.group(2);
            if (!pkg.contains(".") || pkg.endsWith(".")) continue;
            try {
                getPackageManager().getApplicationInfo(pkg, 0);
            } catch (Throwable t) {
                continue;
            }
            double pct;
            try { pct = Double.parseDouble(m.group(1)); }
            catch (Exception e) { continue; }
            byPkg.merge(pkg, pct, Double::sum);
        }
        List<Map.Entry<String, Double>> entries = new ArrayList<>(byPkg.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Double> e : entries) {
            top.add(new String[]{String.format(Locale.US, "%.1f", e.getValue()),
                    e.getKey()});
            if (top.size() >= 10) break;
        }
        return top;
    }

    private void loadCpuTop() {
        if (!powerReady() || cpuLoading) return;
        cpuLoading = true;
        shizuku.dumpsysCpuinfo((ok, exit, output) -> {
            cpuLoading = false;
            cpuTop = ok ? parseCpuTop(output) : new ArrayList<>();
            if (currentTab == 2) switchTab(2);
        });
    }

    private void renderBoost(LinearLayout p) {
        p.addView(largeTitle("Performa"));
        if (subsystemsReady && powerReady()
                && (lowPowerState == null || frozenApps == null)) {
            refreshBoostStates();
        }

        if (boostRows != null) {
            p.addView(resultFrame(boostTitle == null ? "Selesai" : boostTitle,
                    boostRows, false,
                    () -> { boostRows = null; boostTitle = null; switchTab(2); }));
        }

        // Ringkasan asli: RAM, suhu, baterai, Shizuku
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) am.getMemoryInfo(mi);
            double[] bat = readBattery();
            LinearLayout g = group();
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setPadding(dp(8), dp(16), dp(8), dp(10));
            TextView ramTv = txt("-", 22, TXT, true);
            countUpBytes(ramTv, mi.availMem);
            head.addView(statCell(IconView.CHIP, INDIGO, ramTv, "RAM bebas"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(vSeparator());
            TextView tempTv = txt("-", 22, TXT, true);
            if (bat[1] > -100) countUpNumber(tempTv, bat[1], " °C", true);
            head.addView(statCell(IconView.THERMO, RED, tempTv, "Suhu"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(vSeparator());
            TextView batTv = txt("-", 22, TXT, true);
            if (bat[0] >= 0) countUpNumber(batTv, bat[0], "%", false);
            head.addView(statCell(IconView.BATTERY, GRN, batTv, "Baterai"),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            g.addView(head);
            int ramPct = mi.totalMem > 0
                    ? (int) ((mi.totalMem - mi.availMem) * 100 / mi.totalMem) : 0;
            g.addView(animBar(ramPct, INDIGO));
            g.addView(separator(16));
            g.addView(iosRow(IconView.CHIP, INDIGO, "RAM terpakai",
                    fmt(mi.totalMem - mi.availMem) + " / " + fmt(mi.totalMem), SUB, false, null));
            g.addView(separator(57));
            g.addView(iosRow(IconView.THERMO, RED, "Status termal", thermalLabel(),
                    "Normal".equals(thermalLabel()) ? GRN : ORANGE, false, null));
            g.addView(separator(57));
            LinearLayout shRow = iosRow(IconView.SHIELD, powerReady() ? GRN : GRAY,
                    "Mode kuat", powerReady() ? "Aktif" : "Tidak aktif",
                    powerReady() ? GRN : ORANGE, false, null);
            g.addView(shRow);
            p.addView(g);

        } catch (Throwable t) {
            CrashLog.writeNonFatal("boostSummaryTab", t);
            p.addView(errorCard("Info RAM/suhu/baterai tidak bisa dibaca di HP ini."));
        }

        // ---- Clear RAM ----
        p.addView(sectionHeader("Bersihkan RAM"));
        List<String[]> candidates = backgroundCandidates();
        LinearLayout ramG = group();
        if (candidates.isEmpty()) {
            ramG.addView(iosRow(IconView.CHIP, GRAY, "Aplikasi latar terlihat",
                    "Tidak ada", SUB, false, null));
        } else {
            int shown = 0;
            for (String[] c : candidates) {
                if (shown >= 12) break;
                if (shown > 0) ramG.addView(separator(68));
                shown++;
                final String pkg = c[0], label = c[1];
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(16), dp(9), dp(16), dp(9));
                row.setMinimumHeight(dp(56));
                row.addView(appIconView(pkg, 40));
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView nm = txtRaw(label, 17, TXT, false);
                nm.setSingleLine(true);
                nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
                texts.addView(nm);
                TextView sub1 = txt(pkg + " • " + c[2], 13, SUB, false); sub1.setSingleLine(true); sub1.setEllipsize(android.text.TextUtils.TruncateAt.END); texts.addView(sub1);
                row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView stop = txt("Hentikan", 15, RED, false);
                stop.setMinWidth(dp(76));
                stop.setGravity(Gravity.END);
                stop.setPadding(dp(8), dp(8), 0, dp(8));
                row.addView(stop);
                row.setOnClickListener(v -> confirmStopOne(pkg, label));
                pressable(row);
                ramG.addView(row);
            }
        }
        p.addView(ramG);
        p.addView(footnote(hasUsageAccess()
                ? "Layar utama dan keyboard tidak disentuh."
                : "Beri Akses Penggunaan agar daftar lebih lengkap."));
        p.addView(primaryBtn(boostBusy ? "Bekerja..." : powerReady()
                ? "Bersihkan RAM (" + powerLabel() + ")" : "Bersihkan RAM", INDIGO,
                v -> { if (!boostBusy) confirmClearRam(candidates); }));

        // ---- CPU Cooler ----
        p.addView(sectionHeader("Pendingin CPU"));
        LinearLayout coolG = group();
        double[] bat2 = readBattery();
        coolG.addView(iosRow(IconView.THERMO, RED, "Suhu baterai",
                bat2[1] > -100 ? String.format(loc(), "%.1f °C", bat2[1]) : "-",
                SUB, false, null));
        coolG.addView(separator(57));
        coolG.addView(iosRow(IconView.GAUGE, ORANGE, "Status termal sistem", thermalLabel(),
                SUB, false, null));
        if (powerReady()) {
            coolG.addView(separator(57));
            if (cpuTop == null) {
                coolG.addView(iosRow(IconView.LIST, GRAY, "Aplikasi terberat (CPU)",
                        cpuLoading ? "Memuat..." : "Ketuk untuk muat", SUB, true,
                        v -> { loadCpuTop(); switchTab(2); }));
            } else if (cpuTop.isEmpty()) {
                coolG.addView(iosRow(IconView.LIST, GRAY, "Aplikasi terberat (CPU)",
                        "Tidak ada", SUB, true,
                        v -> { cpuTop = null; loadCpuTop(); switchTab(2); }));
            } else {
                boolean first = true;
                for (String[] t : cpuTop) {
                    if (!first) coolG.addView(separator(68));
                    first = false;
                    LinearLayout cpuRow = new LinearLayout(this);
                    cpuRow.setOrientation(LinearLayout.HORIZONTAL);
                    cpuRow.setGravity(Gravity.CENTER_VERTICAL);
                    cpuRow.setPadding(dp(16), dp(8), dp(16), dp(8));
                    cpuRow.setMinimumHeight(dp(56));
                    cpuRow.addView(appIconView(t[1], 40));
                    LinearLayout cpuTexts = new LinearLayout(this);
                    cpuTexts.setOrientation(LinearLayout.VERTICAL);
                    TextView cpuName = txtRaw(appLabel(t[1]), 17, TXT, false);
                    cpuName.setSingleLine(true);
                    cpuName.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    cpuTexts.addView(cpuName);
                    TextView cpuSub = txtRaw(t[1], 13, SUB, false); cpuSub.setSingleLine(true); cpuSub.setEllipsize(android.text.TextUtils.TruncateAt.END); cpuTexts.addView(cpuSub);
                    cpuRow.addView(cpuTexts, new LinearLayout.LayoutParams(0, -2, 1f));
                    TextView cpuPct = txt(t[0] + "% CPU", 15, ORANGE, false); cpuPct.setMinWidth(dp(76)); cpuPct.setGravity(Gravity.END); cpuPct.setFontFeatureSettings("tnum"); cpuRow.addView(cpuPct);
                    coolG.addView(cpuRow);
                }
            }
        }
        p.addView(coolG);
        if (!powerReady()) {
            LinearLayout badgeRow = new LinearLayout(this);
            badgeRow.setOrientation(LinearLayout.HORIZONTAL);
            badgeRow.setGravity(Gravity.CENTER_VERTICAL);
            badgeRow.setPadding(dp(20), dp(2), dp(20), 0);
            badgeRow.addView(txt("Daftar aplikasi terberat butuh", 13, SUB, false));
            badgeRow.addView(shizukuBadge());
            p.addView(badgeRow);
        }
        p.addView(footnote("Menghentikan aplikasi berat. Suhu diukur ulang apa adanya."));
        p.addView(primaryBtn(boostBusy ? "Bekerja..." : "Dinginkan: Hentikan Aplikasi Berat",
                BLUE, v -> { if (!boostBusy) confirmCoolDown(candidates); }));

        // ---- Battery Saver ----
        p.addView(sectionHeader("Hemat Baterai"));
        LinearLayout batG = group();
        batG.addView(iosRow(IconView.BATTERY, GRN, "Daya baterai",
                bat2[0] >= 0 ? Math.round(bat2[0]) + "%" : "-", SUB, false, null));
        batG.addView(separator(57));
        batG.addView(iosRow(IconView.INFO, TEAL, "Kesehatan", batteryHealthLabel((int) bat2[2]),
                SUB, false, null));
        batG.addView(separator(57));
        batG.addView(iosRow(IconView.BOLT, ORANGE, "Status", batteryStatusLabel(bat2),
                SUB, false, null));
        boolean lowPower = lowPowerState != null ? lowPowerState : isPowerSaveMode();
        batG.addView(separator(57));
        batG.addView(switchRow(IconView.BATTERY, GRN, "Mode Hemat Sistem",
                powerReady() ? "Keadaan asli dari sistem" : "Tanpa mode kuat: buka pengaturan sistem",
                lowPower, v -> toggleLowPower(!lowPower)));
        batG.addView(separator(57));
        boolean autoSync = autoSyncState == null || autoSyncState;
        batG.addView(switchRow(IconView.CLOCK, BLUE, "Sinkron Otomatis",
                powerReady() ? (autoSyncState == null ? "Keadaan belum terbaca"
                        : "Keadaan asli dari sistem")
                        : "Butuh mode kuat untuk mengubah",
                autoSync, v -> toggleAutoSync(!autoSync)));
        batG.addView(separator(57));
        batG.addView(iosRow(IconView.BATTERY, GRAY, "Pengaturan Hemat Baterai Sistem",
                null, SUB, true, v -> openBatterySaverSettings()));
        p.addView(batG);
        LinearLayout restrictRow = new LinearLayout(this);
        restrictRow.setOrientation(LinearLayout.HORIZONTAL);
        restrictRow.setPadding(0, dp(12), 0, dp(2));
        restrictRow.addView(equalPill("Batasi", ORANGE,
                v -> { if (!boostBusy) confirmRestrictBackground(true, candidates); }, true));
        restrictRow.addView(equalPill("Pulihkan", BLUE,
                v -> { if (!boostBusy) confirmRestrictBackground(false, candidates); }, false));
        p.addView(restrictRow);
        p.addView(footnote("Notifikasi aplikasi yang dibatasi bisa tertunda."));

        // ---- Bekukan aplikasi ----
        p.addView(sectionHeader("Bekukan Aplikasi"));
        LinearLayout frzG = group();
        if (!powerReady()) {
            frzG.addView(iosRow(IconView.SNOW, TEAL, "Bekukan aplikasi", "Butuh mode kuat",
                    ORANGE, false, null));
            p.addView(frzG);
            p.addView(footnote("Butuh Shizuku/Root. Data aplikasi tetap aman."));
        } else {
            if (frozenApps == null || frozenApps.isEmpty()) {
                frzG.addView(iosRow(IconView.SNOW, TEAL, "Aplikasi beku",
                        frozenApps == null ? "Memuat..." : "Tidak ada", SUB, false, null));
            } else {
                boolean first = true;
                for (String pkg : frozenApps) {
                    if (!first) frzG.addView(separator(68));
                    first = false;
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(16), dp(9), dp(16), dp(9));
                    row.setMinimumHeight(dp(56));
                    row.addView(appIconView(pkg, 40, 0.45f));
                    LinearLayout texts = new LinearLayout(this);
                    texts.setOrientation(LinearLayout.VERTICAL);
                    TextView frzName = txtRaw(appLabel(pkg), 17, TXT, false);
                    frzName.setSingleLine(true);
                    frzName.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    texts.addView(frzName);
                    TextView sub2 = txtRaw(pkg, 13, SUB, false); sub2.setSingleLine(true); sub2.setEllipsize(android.text.TextUtils.TruncateAt.END); texts.addView(sub2);
                    row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
                    TextView thaw = txt("Cairkan", 15, BLUE, true);
                thaw.setMinWidth(dp(76));
                thaw.setGravity(Gravity.END);
                    thaw.setPadding(dp(8), dp(8), 0, dp(8));
                    row.addView(thaw);
                    final String fp = pkg;
                    row.setOnClickListener(v -> unfreezeApp(fp));
                    pressable(row);
                    frzG.addView(row);
                }
            }
            frzG.addView(separator(57));
            frzG.addView(iosRow(IconView.LIST, BLUE, "Pilih Aplikasi untuk Dibekukan",
                    freezeExpanded != null ? "Tutup" : null, SUB, true, v -> {
                        freezeExpanded = freezeExpanded == null ? "open" : null;
                        if (freezeExpanded != null && apps == null && !appsLoading) loadApps();
                        switchTab(2);
                    }));
            p.addView(frzG);
            if (freezeExpanded != null) {
                if (apps == null) {
                    p.addView(footnote("Memuat…"));
                } else {
                    LinearLayout pickG = group();
                    Set<String> white = whitelistPkgs();
                    int shown = 0;
                    for (AppEntry a : apps) {
                        if (a.system || white.contains(a.pkg)) continue;
                        if (frozenApps != null && frozenApps.contains(a.pkg)) continue;
                        if (shown >= 30) break;
                        if (shown > 0) pickG.addView(separator(68));
                        shown++;
                        final AppEntry entry = a;
                        LinearLayout pickRow = new LinearLayout(this);
                        pickRow.setOrientation(LinearLayout.HORIZONTAL);
                        pickRow.setGravity(Gravity.CENTER_VERTICAL);
                        pickRow.setPadding(dp(16), dp(8), dp(16), dp(8));
                        pickRow.setMinimumHeight(dp(56));
                        pickRow.addView(appIconView(a.pkg, 40));
                        LinearLayout pickTexts = new LinearLayout(this);
                        pickTexts.setOrientation(LinearLayout.VERTICAL);
                        TextView pickName = txtRaw(a.label, 17, TXT, false);
                        pickName.setSingleLine(true);
                        pickName.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        pickTexts.addView(pickName);
                        TextView pickSub = txtRaw(a.pkg, 13, SUB, false); pickSub.setSingleLine(true); pickSub.setEllipsize(android.text.TextUtils.TruncateAt.END); pickTexts.addView(pickSub);
                        pickRow.addView(pickTexts, new LinearLayout.LayoutParams(0, -2, 1f));
                        TextView pickSize = txt(fmt(a.size), 15, SUB, false); pickSize.setMinWidth(dp(72)); pickSize.setGravity(Gravity.END); pickSize.setFontFeatureSettings("tnum"); pickRow.addView(pickSize);
                        TextView pickChev = txt("›", 22, GRAY, false);
                        pickChev.setPadding(dp(6), 0, 0, 0);
                        pickRow.addView(pickChev);
                        pickRow.setOnClickListener(v -> confirmFreeze(entry));
                        pressable(pickRow);
                        pickG.addView(pickRow);
                    }
                    if (shown == 0) {
                        pickG.addView(iosRow(IconView.INFO, GRAY, "Tidak ada aplikasi pengguna",
                                null, SUB, false, null));
                    }
                    p.addView(pickG);
                    p.addView(footnote("30 aplikasi pengguna terbesar."));
                }
            }
        }

        // ---- Doze + Game Booster ----
        p.addView(sectionHeader("Tidur Dalam & Mode Game"));
        LinearLayout dg = group();
        dg.addView(iosRow(IconView.MOON, INDIGO, "Tidur Dalam Sekarang",
                powerReady() ? null : "Butuh mode kuat", ORANGE, true,
                v -> { if (!boostBusy) confirmDoze(true); }));
        dg.addView(separator(57));
        dg.addView(iosRow(IconView.MOON, GRAY, "Keluar Tidur Paksa",
                powerReady() ? null : "Butuh mode kuat", ORANGE, true,
                v -> { if (!boostBusy) confirmDoze(false); }));
        dg.addView(separator(57));
        boolean dndOn = isDndOn();
        dg.addView(switchRow(IconView.GAME, PINK, "Mode Game",
                "Hentikan latar + Jangan Ganggu" + (powerReady() ? " (" + powerLabel() + ")" : ""),
                gameBoosterOn || dndOn, v -> toggleGameBooster(!(gameBoosterOn || dndOn), candidates)));
        p.addView(dg);
        p.addView(footnote("Tidur dalam menahan notifikasi. Matikan tombol gesernya untuk kembali normal."));
    }

    private boolean isPowerSaveMode() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isPowerSaveMode();
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean isDndOn() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            return nm != null && nm.getCurrentInterruptionFilter()
                    != NotificationManager.INTERRUPTION_FILTER_ALL;
        } catch (Throwable t) {
            return false;
        }
    }

    private void openBatterySaverSettings() {
        try {
            startActivity(new Intent("android.settings.BATTERY_SAVER_SETTINGS"));
        } catch (Throwable t) {
            startActivitySafe(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void boostDone(String title, List<ResultRow> rows) {
        boostBusy = false;
        boostTitle = title;
        boostRows = rows;
        runOnUiThread(() -> { if (currentTab == 2) switchTab(2); });
    }

    private List<ResultRow> rowsOf(ResultRow... rows) {
        return new ArrayList<>(java.util.Arrays.asList(rows));
    }

    private void measureRamAfter(long before, String title,
                                 List<ResultRow> rows, long delayMs) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            rows.add(rr(IconView.CHIP, INDIGO, "RAM",
                    deltaValue(before, availRam())));
            boostDone(title, rows);
        }, delayMs);
    }

    private void confirmStopOne(String pkg, String label) {
        iosAlert("Hentikan " + label + "?",
                powerReady()
                        ? "Aplikasi dihentikan total sampai dibuka lagi. "
                        + "Notifikasinya ikut berhenti."
                        : "Tanpa mode kuat hanya proses latarnya yang dimatikan; "
                        + "aplikasi bisa hidup lagi sendiri.",
                "Hentikan", RED, () -> {
                    boostBusy = true;
                    switchTab(2);
                    long before = availRam();
                    if (powerReady()) {
                        shizuku.forceStop(pkg, (ok, exit, output) ->
                                measureRamAfter(before,
                                        ok ? "Aplikasi dihentikan" : "Gagal",
                                        rowsOf(rr(IconView.GAUGE, RED, "Aplikasi", label)), 900));
                    } else {
                        try {
                            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                            if (am != null) am.killBackgroundProcesses(pkg);
                        } catch (Throwable t) {
                            CrashLog.writeNonFatal("killBg", t);
                        }
                        measureRamAfter(before, "Aplikasi dihentikan",
                                rowsOf(rr(IconView.GAUGE, RED, "Aplikasi", label)), 900);
                    }
                });
    }

    private void confirmClearRam(List<String[]> candidates) {
        String msg = powerReady()
                ? "Semua proses latar dibersihkan. Aplikasi yang sedang kamu pakai, "
                + "layar utama, dan keyboard aman."
                : "Aplikasi latar yang terlihat akan dimatikan: " + candidates.size() + " aplikasi. "
                + "Tanpa mode kuat Android membatasi ini; versi kuatnya lewat Shizuku atau Root.";
        iosAlert("Bersihkan RAM?", msg, "Bersihkan", INDIGO, () -> {
            boostBusy = true;
            switchTab(2);
            long before = availRam();
            if (powerReady()) {
                shizuku.killAllBackground((ok, exit, output) ->
                        measureRamAfter(before, ok ? "RAM dibersihkan" : "Gagal",
                                rowsOf(rr(IconView.CHIP, INDIGO, "Proses latar",
                                        ok ? "Bersih" : "Gagal")), 1200));
            } else {
                try {
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    if (am != null) {
                        for (String[] c : candidates) am.killBackgroundProcesses(c[0]);
                    }
                } catch (Throwable t) {
                    CrashLog.writeNonFatal("killBgAll", t);
                }
                measureRamAfter(before, "RAM dibersihkan",
                        rowsOf(rr(IconView.CHIP, INDIGO, "Aplikasi latar",
                                candidates.size() + " aplikasi")), 1200);
            }
        });
    }

    private List<String> heavyTargets(List<String[]> candidates) {
        List<String> out = new ArrayList<>();
        Set<String> white = whitelistPkgs();
        if (cpuTop != null) {
            for (String[] t : cpuTop) {
                if (white.contains(t[1]) || isSystemPkg(t[1])) continue;
                out.add(t[1]);
                if (out.size() >= 5) return out;
            }
        }
        for (String[] c : candidates) {
            if (!out.contains(c[0])) out.add(c[0]);
            if (out.size() >= 5) break;
        }
        return out;
    }

    private void confirmCoolDown(List<String[]> candidates) {
        List<String> targets = heavyTargets(candidates);
        if (targets.isEmpty()) {
            iosInfo("Tidak ada aplikasi berat terlihat",
                    "Belum ada aplikasi latar yang bisa dihentikan. "
                            + (powerReady() ? "Muat daftar aplikasi terberat dulu."
                            : "Aktifkan mode kuat untuk melihat aplikasi terberat, atau beri "
                            + "Akses Penggunaan di tab Lainnya."));
            return;
        }
        StringBuilder names = new StringBuilder();
        for (String pkg : targets) {
            if (names.length() > 0) names.append(", ");
            names.append(appLabel(pkg));
        }
        double tempBefore = readBattery()[1];
        iosAlert("Dinginkan HP?",
                "Aplikasi ini dihentikan agar CPU berhenti bekerja: " + names + ".\n\n"
                        + "Suhu baterai sekarang "
                        + (tempBefore > -100 ? String.format(loc(), "%.1f °C", tempBefore) : "-")
                        + ". Suhu diukur ulang sesudahnya apa adanya — tidak dijanjikan turun "
                        + "sekian derajat.",
                "Dinginkan", BLUE, () -> {
                    boostBusy = true;
                    switchTab(2);
                    if (powerReady()) {
                        forceStopSeq(targets, 0, new int[]{0}, () ->
                                measureTempAfter(tempBefore, targets.size()));
                    } else {
                        try {
                            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                            if (am != null) for (String pkg : targets) am.killBackgroundProcesses(pkg);
                        } catch (Throwable t) {
                            CrashLog.writeNonFatal("coolKill", t);
                        }
                        measureTempAfter(tempBefore, targets.size());
                    }
                });
    }

    private void forceStopSeq(List<String> pkgs, int idx, int[] okCount, Runnable done) {
        if (idx >= pkgs.size()) { done.run(); return; }
        shizuku.forceStop(pkgs.get(idx), (ok, exit, output) -> {
            if (ok) okCount[0]++;
            forceStopSeq(pkgs, idx + 1, okCount, done);
        });
    }

    private void measureTempAfter(double tempBefore, int count) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            double tempAfter = readBattery()[1];
            List<ResultRow> rows = rowsOf(
                    rr(IconView.GAUGE, RED, "Aplikasi berat", count + " dihentikan"));
            if (tempAfter > -100) {
                rows.add(rr(IconView.THERMO, RED, "Suhu",
                        String.format(loc(), "%.1f °C", tempAfter)));
            }
            rows.add(rr(IconView.GAUGE, ORANGE, "Status termal", thermalLabel()));
            boostDone("Dinginkan selesai", rows);
        }, 2500);
    }

    private void toggleLowPower(boolean on) {
        if (!powerReady()) {
            iosAlert("Mode Hemat Sistem",
                    "Tanpa mode kuat, mode hemat hanya bisa diubah dari pengaturan sistem. "
                            + "Buka pengaturannya sekarang?",
                    "Buka Pengaturan", BLUE, this::openBatterySaverSettings);
            if (currentTab == 2) switchTab(2);
            return;
        }
        boostBusy = true;
        shizuku.settingsPut("low_power", on, (ok, exit, output) ->
                shizuku.settingsGet("low_power", (ok2, exit2, output2) -> {
                    boolean now = ok2 && "1".equals(output2.trim());
                    lowPowerState = now;
                    boostDone(ok && now == on ? "Selesai" : "Tidak berubah",
                            rowsOf(rr(IconView.BATTERY, GRN, "Mode Hemat",
                                    now ? "Aktif" : "Nonaktif")));
                }));
    }

    private void toggleAutoSync(boolean on) {
        if (!powerReady()) {
            iosInfo("Butuh mode kuat",
                    "Sinkron otomatis hanya bisa diubah lewat mode kuat, "
                            + "atau manual di Pengaturan > Akun.");
            if (currentTab == 2) switchTab(2);
            return;
        }
        boostBusy = true;
        shizuku.settingsPut("auto_sync", on, (ok, exit, output) ->
                shizuku.settingsGet("auto_sync", (ok2, exit2, output2) -> {
                    boolean now = ok2 && "1".equals(output2.trim());
                    autoSyncState = now;
                    boostDone(ok && now == on ? "Selesai" : "Tidak berubah",
                            rowsOf(rr(IconView.CLOCK, BLUE, "Sinkron Otomatis",
                                    now ? "Aktif" : "Nonaktif")));
                }));
    }

    private void confirmRestrictBackground(boolean restrict, List<String[]> candidates) {
        if (!powerReady()) {
            iosInfo("Butuh mode kuat",
                    "Membatasi latar aplikasi lain hanya bisa lewat mode kuat.");
            return;
        }
        List<String> targets = heavyTargets(candidates);
        if (targets.isEmpty()) {
            iosInfo("Tidak ada aplikasi",
                    "Belum ada aplikasi berat/latar yang terlihat untuk dibatasi.");
            return;
        }
        iosAlert(restrict ? "Batasi latar " + targets.size() + " aplikasi?"
                        : "Pulihkan batasan latar " + targets.size() + " aplikasi?",
                restrict
                        ? "Aplikasi berat dibatasi di latar belakang. "
                        + "Notifikasinya bisa tertunda sampai aplikasi dibuka."
                        : "Batasan latar dikembalikan ke normal.",
                restrict ? "Batasi" : "Pulihkan", ORANGE, () -> {
                    boostBusy = true;
                    switchTab(2);
                    restrictSeq(targets, 0, restrict, new int[]{0, 0}, () -> {
                        List<ResultRow> rows = rowsOf(rr(IconView.BATTERY, GRN,
                                "Aplikasi", targets.size() + " aplikasi"));
                        if (restrictOkFail[1] > 0) {
                            rows.add(rr(IconView.WARN, ORANGE, "Gagal",
                                    restrictOkFail[1] + " perintah"));
                        }
                        boostDone(restrict ? "Latar dibatasi" : "Latar dipulihkan", rows);
                    });
                });
    }

    private final int[] restrictOkFail = {0, 0};

    private void restrictSeq(List<String> pkgs, int idx, boolean restrict,
                             int[] okFail, Runnable done) {
        if (idx == 0) { restrictOkFail[0] = 0; restrictOkFail[1] = 0; }
        if (idx >= pkgs.size()) { done.run(); return; }
        String pkg = pkgs.get(idx);
        shizuku.appOpsRunInBackground(pkg, restrict, (ok, exit, output) -> {
            if (ok) restrictOkFail[0]++; else restrictOkFail[1]++;
            shizuku.standbyBucket(pkg, restrict, (ok2, exit2, output2) -> {
                if (ok2) restrictOkFail[0]++; else restrictOkFail[1]++;
                restrictSeq(pkgs, idx + 1, restrict, okFail, done);
            });
        });
    }

    private void confirmFreeze(AppEntry a) {
        iosAlert("Bekukan " + a.label + "?",
                "Aplikasi hilang dari layar, berhenti total, dan tidak menerima notifikasi "
                        + "sampai dicairkan dari tab ini. Datanya tidak dihapus.",
                "Bekukan", TEAL, () -> {
                    boostBusy = true;
                    switchTab(2);
                    shizuku.disableUser(a.pkg, (ok, exit, output) -> {
                        frozenApps = null;
                        apps = null;
                        refreshBoostStates();
                        boostDone(ok ? "Aplikasi dibekukan" : "Gagal",
                                rowsOf(rr(IconView.SNOW, TEAL, "Aplikasi", a.label),
                                        rr(IconView.SNOW, TEAL, "Status",
                                                ok ? "Beku" : "Gagal")));
                    });
                });
    }

    private void unfreezeApp(String pkg) {
        boostBusy = true;
        switchTab(2);
        shizuku.enablePkg(pkg, (ok, exit, output) -> {
            frozenApps = null;
            apps = null;
            refreshBoostStates();
            boostDone(ok ? "Aplikasi dicairkan" : "Gagal",
                    rowsOf(rr(IconView.SNOW, TEAL, "Aplikasi", appLabel(pkg)),
                            rr(IconView.SNOW, TEAL, "Status", ok ? "Aktif" : "Gagal")));
        });
    }

    private void confirmDoze(boolean force) {
        if (!powerReady()) {
            iosInfo("Butuh mode kuat", "Tidur paksa hanya bisa lewat mode kuat.");
            return;
        }
        iosAlert(force ? "Paksa tidur dalam sekarang?" : "Keluar dari tidur paksa?",
                force
                        ? "HP masuk mode tidur dalam: notifikasi dan pekerjaan latar ditahan "
                        + "sampai kamu mematikan ini atau menyalakan layar. Hemat baterai, "
                        + "tapi pesan bisa telat masuk."
                        : "HP keluar dari tidur paksa, notifikasi dan pekerjaan latar normal lagi.",
                force ? "Paksa Tidur" : "Keluar Tidur", INDIGO, () -> {
                    boostBusy = true;
                    switchTab(2);
                    ShizukuHelper.ExecCallback cb = (ok, exit, output) ->
                            boostDone(ok ? "Selesai" : "Gagal",
                                    rowsOf(rr(IconView.MOON, INDIGO, "Tidur Dalam",
                                            ok ? (force ? "Aktif" : "Nonaktif") : "Gagal")));
                    if (force) shizuku.forceIdle(cb); else shizuku.unforceIdle(cb);
                });
    }

    private void toggleGameBooster(boolean on, List<String[]> candidates) {
        if (!on) {
            gameBoosterOn = false;
            if (powerReady()) {
                boostBusy = true;
                shizuku.setDnd(false, (ok, exit, output) ->
                        boostDone("Mode Game mati",
                                rowsOf(rr(IconView.GAME, PINK, "Jangan Ganggu",
                                        isDndOn() ? "Masih aktif" : "Nonaktif"))));
            } else {
                boostDone("Mode Game mati",
                        rowsOf(rr(IconView.GAME, PINK, "Jangan Ganggu",
                                isDndOn() ? "Masih aktif" : "Nonaktif")));
            }
            return;
        }
        iosAlert("Nyalakan Mode Game?",
                "Aplikasi latar dihentikan dan Jangan Ganggu dinyalakan"
                        + (powerReady() ? " lewat mode kuat." : ". Tanpa mode kuat, Jangan Ganggu "
                        + "dibuka lewat pengaturan sistem.")
                        + " Matikan tombol gesernya untuk mengembalikan seperti semula.",
                "Nyalakan", PINK, () -> {
                    boostBusy = true;
                    switchTab(2);
                    long before = availRam();
                    if (powerReady()) {
                        shizuku.killAllBackground((ok, exit, output) ->
                                shizuku.setDnd(true, (ok2, exit2, output2) -> {
                                    gameBoosterOn = true;
                                    new Handler(Looper.getMainLooper()).postDelayed(() ->
                                            boostDone("Mode Game aktif", rowsOf(
                                                    rr(IconView.CHIP, INDIGO, "RAM",
                                                            deltaValue(before, availRam())),
                                                    rr(IconView.GAME, PINK, "Jangan Ganggu",
                                                            isDndOn() ? "Aktif" : "Tidak aktif"))), 700);
                                }));
                    } else {
                        try {
                            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                            if (am != null) {
                                for (String[] c : candidates) am.killBackgroundProcesses(c[0]);
                            }
                        } catch (Throwable t) {
                            CrashLog.writeNonFatal("gameKill", t);
                        }
                        gameBoosterOn = true;
                        boostDone("Mode Game aktif", rowsOf(
                                rr(IconView.CHIP, INDIGO, "Aplikasi latar",
                                        candidates.size() + " aplikasi"),
                                rr(IconView.CHIP, INDIGO, "RAM",
                                        deltaValue(before, availRam())),
                                rr(IconView.GAME, PINK, "Jangan Ganggu",
                                        "Panel cepat HP")));
                    }
                });
        if (currentTab == 2) switchTab(2);
    }

    // ---------- Aplikasi ----------

    private void renderAplikasi(LinearLayout p) {
        p.addView(largeTitle("Aplikasi"));
        LinearLayout head = group();
        head.addView(iosRow(IconView.SPARKLE, BLUE, "Bersihkan Cache Semua Aplikasi",
                powerReady() ? null : "Butuh mode kuat", ORANGE, true,
                v -> confirmTrimCaches()));
        if (!hasUsageAccess()) {
            head.addView(separator(57));
            head.addView(iosRow(IconView.INFO, ORANGE, "Izin Akses Penggunaan",
                    "Belum", ORANGE, true,
                    v -> startActivitySafe(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        }
        p.addView(head);
        if (!powerReady() || !hasUsageAccess()) {
            p.addView(footnote(!powerReady()
                    ? "Cache semua aplikasi butuh Shizuku/Root."
                    : "Ukuran tampil = ukuran APK. Beri Akses Penggunaan untuk ukuran penuh."));
        }

        if (apps == null) {
            LinearLayout g = group();
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setGravity(Gravity.CENTER_HORIZONTAL);
            body.setPadding(dp(20), dp(28), dp(20), dp(28));
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(ColorStateList.valueOf(BLUE));
            body.addView(pb);
            TextView t = txt("Memuat daftar aplikasi...", 15, SUB, false);
            t.setPadding(0, dp(14), 0, 0);
            body.addView(t);
            g.addView(body);
            p.addView(g);
            if (!appsLoading) loadApps();
            return;
        }

        p.addView(sectionHeader("Terbesar"));
        LinearLayout g = group();
        int shown = 0;
        for (AppEntry a : apps) {
            if (shown >= 100) break;
            if (shown > 0) g.addView(separator(68));
            shown++;
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(8), dp(16), dp(8));
            r.setMinimumHeight(dp(56));
            r.addView(appIconView(a.pkg, 40));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView name = txtRaw(a.label, 17, TXT, false);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(name);
            TextView sub = txt(a.pkg + (a.system ? " • sistem" : "")
                    + (a.cache >= 0 ? " • cache " + fmt(a.cache) : ""), 13, SUB, false);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(sub);
            r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView sz = txt(fmt(a.size), 15, SUB, false);
            sz.setMinWidth(dp(72));
            sz.setGravity(Gravity.END);
            sz.setFontFeatureSettings("tnum");
            sz.setPadding(dp(8), 0, dp(4), 0);
            r.addView(sz);
            r.addView(txt(expandedPkg != null && expandedPkg.equals(a.pkg) ? "⌄" : "›", 22, GRAY, false));
            r.setOnClickListener(v -> {
                expandedPkg = a.pkg.equals(expandedPkg) ? null : a.pkg;
                switchTab(3);
            });
            g.addView(r);
            if (a.pkg.equals(expandedPkg)) {
                LinearLayout act = new LinearLayout(this);
                act.setOrientation(LinearLayout.HORIZONTAL);
                act.setPadding(dp(68), dp(2), dp(16), dp(8));
                act.addView(equalPill("Hapus Cache", BLUE, v -> clearCache(a), true));
                act.addView(equalPill("Paksa Berhenti", ORANGE, v -> confirmForceStop(a), true));
                act.addView(equalPill("Info", SUB, v -> openAppInfo(a.pkg), false));
                g.addView(act);
                if (!a.system) {
                    LinearLayout act2 = new LinearLayout(this);
                    act2.setOrientation(LinearLayout.HORIZONTAL);
                    act2.setPadding(dp(68), 0, dp(16), dp(10));
                    act2.addView(equalPill("Copot Pemasangan", RED, v -> uninstallApp(a.pkg), false));
                    g.addView(act2);
                }
            }
        }
        p.addView(g);
        if (apps.size() > shown) {
            p.addView(footnote("100 terbesar dari " + apps.size() + " aplikasi."));
        }
        p.addView(primaryBtn("Muat Ulang Daftar", CARD2, v -> {
            apps = null;
            expandedPkg = null;
            switchTab(3);
        }));
    }

    private void loadApps() {
        appsLoading = true;
        new Thread(() -> {
            List<AppEntry> out = new ArrayList<>();
            try {
                PackageManager pm = getPackageManager();
                StorageStatsManager ssm = (StorageStatsManager) getSystemService(STORAGE_STATS_SERVICE);
                boolean usage = hasUsageAccess();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    try {
                        AppEntry a = new AppEntry();
                        a.label = pm.getApplicationLabel(ai).toString();
                        a.pkg = ai.packageName;
                        a.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                        a.cache = -1;
                        a.size = 0;
                        if (usage && ssm != null) {
                            try {
                                StorageStats st = ssm.queryStatsForPackage(
                                        StorageManager.UUID_DEFAULT, a.pkg, Process.myUserHandle());
                                a.cache = st.getCacheBytes();
                                a.size = st.getAppBytes() + st.getDataBytes() + st.getCacheBytes();
                            } catch (Throwable ignored) {
                            }
                        }
                        if (a.size == 0 && ai.sourceDir != null) {
                            a.size = new File(ai.sourceDir).length();
                        }
                        out.add(a);
                    } catch (Throwable ignored) {
                    }
                }
                out.sort((x, y) -> Long.compare(y.size, x.size));
            } catch (Throwable t) {
                CrashLog.writeNonFatal("loadApps", t);
            }
            runOnUiThread(() -> {
                apps = out;
                appsLoading = false;
                if (currentTab == 3) switchTab(3);
            });
        }).start();
    }

    private void confirmTrimCaches() {
        if (!powerReady()) {
            iosAlert("Butuh mode kuat",
                    "Fitur ini butuh mode kuat. Aktifkan Shizuku atau Root "
                            + "(panduan di tab Lainnya), beri izin ke PadmaClean, lalu coba lagi.",
                    "Buka Panduan", BLUE, () -> switchTab(4));
            return;
        }
        iosAlert("Bersihkan cache semua aplikasi?",
                "Cache semua aplikasi akan dikosongkan. Data masuk dan "
                        + "dokumen tidak dihapus, aplikasi mungkin terasa lebih lambat saat pertama dibuka lagi.",
                "Bersihkan", BLUE, () -> {
                    toast("Membersihkan cache semua aplikasi...");
                    long total;
                    try {
                        total = new StatFs(Environment.getExternalStorageDirectory().getPath()).getTotalBytes();
                    } catch (Throwable t) {
                        total = 0;
                    }
                    shizuku.trimCaches(total, (ok, exit, output) -> {
                        toast(ok ? "Cache semua aplikasi dibersihkan." : "Gagal. Coba lagi.");
                        apps = null;
                        if (currentTab == 3) switchTab(3);
                    });
                });
    }

    private void clearCache(AppEntry a) {
        if (powerReady()) {
            toast("Menghapus cache " + a.label + "...");
            shizuku.clearAppCache(a.pkg, (ok, exit, output) -> {
                if (ok) {
                    toast("Cache " + a.label + " dihapus.");
                    apps = null;
                    if (currentTab == 3) switchTab(3);
                } else {
                    toast("Gagal. Membuka Pengaturan.");
                    openAppInfo(a.pkg);
                }
            });
        } else {
            toast("Mode kuat tidak aktif. Membuka Pengaturan.");
            openAppInfo(a.pkg);
        }
    }

    private void confirmForceStop(AppEntry a) {
        if (!powerReady()) {
            toast("Paksa berhenti butuh mode kuat aktif.");
            return;
        }
        iosAlert("Paksa berhenti " + a.label + "?",
                "Aplikasi akan dihentikan total sampai dibuka lagi. Notifikasinya juga berhenti.",
                "Paksa Berhenti", RED, () ->
                        shizuku.forceStop(a.pkg, (ok, exit, output) ->
                                toast(ok ? a.label + " dihentikan." : "Gagal. Coba lagi.")));
    }

    private void openAppInfo(String pkg) {
        startActivitySafe(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + pkg)));
    }

    private void uninstallApp(String pkg) {
        startActivitySafe(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
    }

    private void startActivitySafe(Intent i) {
        try {
            startActivity(i);
        } catch (Throwable t) {
            toast("Tidak bisa membuka layar itu di HP ini.");
        }
    }

    // ---------- Lainnya ----------

    private void renderLainnya(LinearLayout p) {
        p.addView(largeTitle("Lainnya"));

        p.addView(sectionHeader("Donasi"));
        LinearLayout dg0 = group();
        dg0.addView(iosRow(IconView.HEART, PINK, "Donasi Pengembang",
                "QRIS", SUB, true, v -> openDonation()));
        p.addView(dg0);
        p.addView(footnote("Gratis tanpa iklan. Donasi seikhlasnya."));

        p.addView(sectionHeader("Akses"));
        LinearLayout g = group();
        g.addView(iosRow(IconView.FOLDER, BLUE, "Akses Semua File",
                hasAllFilesAccess() ? "Diberikan" : "Belum",
                hasAllFilesAccess() ? GRN : ORANGE, true, v -> openAllFilesPerm()));
        g.addView(separator(57));
        g.addView(iosRow(IconView.CHIP, INDIGO, "Akses Penggunaan",
                hasUsageAccess() ? "Diberikan" : "Belum",
                hasUsageAccess() ? GRN : ORANGE, true,
                v -> startActivitySafe(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        g.addView(separator(57));
        String shz = shizukuReady() ? "Aktif"
                : shizukuAlive() ? "Izin belum diberikan" : "Tidak aktif";
        g.addView(iosRow(IconView.SHIELD, shizukuReady() ? GRN : GRAY, "Shizuku",
                shz, shizukuReady() ? GRN : ORANGE, false, null));
        if (!shizukuReady()) {
            g.addView(separator(57));
            g.addView(iosRow(IconView.KEY, BLUE, "Minta Izin Shizuku", null, SUB, true,
                    v -> requestShizuku()));
        }
        g.addView(separator(57));
        g.addView(iosRow(IconView.BOLT, ORANGE, "Buka Aplikasi Shizuku", null, SUB, true,
                v -> openShizukuApp()));
        g.addView(separator(57));
        g.addView(iosRow(IconView.KEY, rootGranted() ? GRN : GRAY, "Root",
                rootStatusText(), rootGranted() ? GRN : ORANGE, false, null));
        if (!rootGranted()) {
            g.addView(separator(57));
            g.addView(iosRow(IconView.KEY, BLUE, "Minta Akses Root", null, SUB, true,
                    v -> requestRoot()));
        }
        g.addView(separator(57));
        LinearLayout modeTexts = new LinearLayout(this);
        modeTexts.setOrientation(LinearLayout.VERTICAL);
        modeTexts.setPadding(dp(16), dp(12), dp(16), 0);
        TextView modeLab = txt("Mode Akses Kuat", 17, TXT, false);
        modeTexts.addView(modeLab);
        TextView modeSub = txt("Jalur aktif: " + (powerReady() ? powerLabel()
                : "Tidak ada jalur kuat aktif"), 13, SUB, false);
        modeTexts.addView(modeSub);
        g.addView(modeTexts);
        g.addView(segmented(new String[]{"Otomatis", "Shizuku", "Root"}, accessMode, idx -> {
            accessMode = idx;
            ShizukuHelper.accessMode = idx;
            if (prefs != null) prefs.edit().putInt("accessMode", idx).apply();
            if (idx == 2 && !rootGranted()) requestRoot();
            switchTab(4);
        }));
        p.addView(g);
        p.addView(footnote("Otomatis: Shizuku dulu, lalu Root."));

        p.addView(sectionHeader("Panduan"));
        LinearLayout guide = group();
        guide.addView(iosRow(IconView.BOOK, TEAL, "Cara Mengaktifkan Shizuku", null, SUB, false, null));
        guide.addView(separator(57));
        TextView steps = txt("1. Pasang Shizuku dari Play Store.\n"
                + "2. Aktifkan Debugging nirkabel di Opsi Pengembang.\n"
                + "3. Di Shizuku: \"Mulai lewat debugging nirkabel\", pasangkan kodenya.\n"
                + "4. Di PadmaClean: Minta Izin Shizuku, lalu izinkan.\n\n"
                + "Sesudah HP mulai ulang, ulangi langkah 3. Baterai Shizuku + PadmaClean: tidak dibatasi.", 15, SUB, false);
        steps.setPadding(dp(16), dp(12), dp(16), dp(16));
        steps.setLineSpacing(0, 1.35f);
        guide.addView(steps);
        p.addView(guide);

        p.addView(sectionHeader("Ikuti Pengembang"));
        LinearLayout sg = group();
        sg.addView(socialRowIcon(IconView.CAMERA, 0xFFC13584, "Instagram",
                "@padmanegara.go.id", "https://www.instagram.com/padmanegara.go.id/"));
        sg.addView(separator(57));
        sg.addView(socialRow("f", 0xFF1877F2, ONBTN, "Facebook",
                "Vini Vidi Vici", "https://www.facebook.com/padmanegara.id"));
        sg.addView(separator(57));
        sg.addView(socialRowIcon(IconView.NOTE, 0xFF161823, "TikTok",
                "@padmanegara666", "https://www.tiktok.com/@padmanegara666"));
        sg.addView(separator(57));
        sg.addView(socialRow("@", 0xFF000000, TXT, "Threads",
                "@vinividivici1_", "https://www.threads.net/@vinividivici1_"));
        sg.addView(separator(57));
        sg.addView(socialRow("</>", 0xFF24292F, ONBTN, "GitHub",
                "@padmanegara86", "https://github.com/padmanegara86"));
        sg.addView(separator(57));
        sg.addView(iosRow(IconView.GLOBE, BLUE, "Situs",
                "padmanegara.my.id", SUB, true,
                v -> openUrl("https://padmanegara.my.id")));
        p.addView(sg);
        p.addView(sectionHeader("Tampilan"));
        LinearLayout tg = group();
        LinearLayout themeTexts = new LinearLayout(this);
        themeTexts.setOrientation(LinearLayout.VERTICAL);
        themeTexts.setPadding(dp(16), dp(12), dp(16), 0);
        themeTexts.addView(txt("Tema", 17, TXT, false));
        tg.addView(themeTexts);
        tg.addView(segmented(new String[]{"Sistem", "Terang", "Gelap"}, themeMode, idx -> {
            if (prefs != null) prefs.edit().putInt("themeMode", idx).apply();
            recreatePreservingTab();
        }));
        tg.addView(separator(16));
        LinearLayout langTexts = new LinearLayout(this);
        langTexts.setOrientation(LinearLayout.VERTICAL);
        langTexts.setPadding(dp(16), dp(12), dp(16), 0);
        langTexts.addView(txt("Bahasa", 17, TXT, false));
        tg.addView(langTexts);
        tg.addView(segmented(new String[]{"Sistem", "Indonesia", "English"}, langMode, idx -> {
            if (prefs != null) prefs.edit().putInt("langMode", idx).apply();
            recreatePreservingTab();
        }));
        p.addView(tg);


        p.addView(sectionHeader("Diagnostik"));
        LinearLayout dg = group();
        String log = CrashLog.read(this);
        if (log == null) {
            dg.addView(iosRow(IconView.LIST, GRAY, "Catatan Kesalahan Terakhir", "Tidak ada", SUB, false, null));
            p.addView(dg);
            p.addView(footnote("Error akan muncul di sini."));
        } else {
            dg.addView(iosRow(IconView.WARN, RED, "Catatan Kesalahan Terakhir", "Ada", RED, false, null));
            dg.addView(separator(57));
            TextView lv = txtRaw(log, 11, SUB, false);
            lv.setTypeface(Typeface.MONOSPACE);
            lv.setTextIsSelectable(true);
            lv.setPadding(dp(16), dp(12), dp(16), dp(12));
            dg.addView(lv);
            p.addView(dg);
            LinearLayout act = new LinearLayout(this);
            act.setOrientation(LinearLayout.HORIZONTAL);
            act.setPadding(dp(4), dp(10), 0, 0);
            act.addView(equalPill("Salin Log", BLUE, v -> {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("PadmaClean log", log));
                        toast("Log disalin.");
                    }
                } catch (Throwable t) {
                    toast("Tidak bisa menyalin log.");
                }
            }, true));
            act.addView(equalPill("Hapus Log", RED, v -> {
                CrashLog.clear(this);
                switchTab(4);
            }, false));
            p.addView(act);
            p.addView(footnote("Tangkapan layar ini bila masih bermasalah."));
        }

        p.addView(sectionHeader("Tentang"));
        LinearLayout ag = group();
        ag.addView(iosRow(IconView.SPARKLE, INDIGO, "PadmaClean", "Versi 2.0", SUB, false, null));
        p.addView(ag);
        p.addView(footnote("PADMANEGARA STUDIO. Tanpa iklan, tanpa jaringan."));
    }


    // ---------- Donasi QRIS + sosmed pengembang ----------

    private void openDonation() {
        donationOpen = true;
        switchTab(4);
    }

    private void renderDonasi(LinearLayout p) {
        // Panah kembali: chevron terpisah ukuran optis setara font
        // label 17sp, centerY sama persis, area sentuh >=44dp.
        LinearLayout back = new LinearLayout(this);
        back.setOrientation(LinearLayout.HORIZONTAL);
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setMinimumHeight(dp(44));
        back.setPadding(dp(4), dp(2), dp(16), dp(2));
        TextView chev = txtRaw("‹", 30, BLUE, false);
        chev.setIncludeFontPadding(false);
        chev.setGravity(Gravity.CENTER);
        back.addView(chev, new LinearLayout.LayoutParams(dp(18), dp(44)));
        TextView backLab = txt("Lainnya", 17, BLUE, false);
        backLab.setIncludeFontPadding(false);
        backLab.setGravity(Gravity.CENTER_VERTICAL);
        back.addView(backLab, new LinearLayout.LayoutParams(-2, dp(44)));
        back.setOnClickListener(v -> {
            donationOpen = false;
            switchTab(4);
        });
        pressable(back);
        p.addView(back);
        p.addView(largeTitle("Donasi Pengembang"));

        LinearLayout intro = group();
        LinearLayout introRow = new LinearLayout(this);
        introRow.setOrientation(LinearLayout.HORIZONTAL);
        introRow.setGravity(Gravity.CENTER_VERTICAL);
        introRow.setPadding(dp(16), dp(14), dp(16), dp(14));
        introRow.addView(iconSquare(IconView.HEART, PINK));
        TextView introTxt = txt("Terima kasih! Donasi seikhlasnya lewat QRIS.", 15, TXT, false);
        introTxt.setLineSpacing(0, 1.3f);
        introRow.addView(introTxt, new LinearLayout.LayoutParams(0, -2, 1f));
        intro.addView(introRow);
        p.addView(intro);

        p.addView(sectionHeader("QRIS · PADMANEGARA STUDIO"));
        LinearLayout qrCard = new LinearLayout(this);
        qrCard.setOrientation(LinearLayout.VERTICAL);
        qrCard.setBackground(round(0xFFFFFFFF, 16));
        qrCard.setClipToOutline(true);
        qrCard.setPadding(dp(10), dp(10), dp(10), dp(10));
        ImageView qr = new ImageView(this);
        qr.setImageResource(R.drawable.qris_donasi);
        qr.setAdjustViewBounds(true);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qr.setContentDescription(L("Kode QRIS donasi PADMANEGARA STUDIO"));
        qr.setOnClickListener(v -> showQrFullscreen());
        pressable(qr);
        qrCard.addView(qr, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(-1, -2);
        qlp.bottomMargin = dp(4);
        qrCard.setLayoutParams(qlp);
        p.addView(qrCard);
        p.addView(footnote("Ketuk QR untuk layar penuh. Simpan ke galeri untuk memindai dari HP ini."));

        LinearLayout ng = group();
        ng.addView(iosRow(IconView.COPY, BLUE, "NMID",
                "ID1026654851520", SUB, false, null));
        p.addView(ng);
        LinearLayout act = new LinearLayout(this);
        act.setOrientation(LinearLayout.HORIZONTAL);
        act.setPadding(dp(4), dp(10), 0, 0);
        act.addView(miniPill("Salin NMID", BLUE, v -> copyText("NMID", "ID1026654851520")));
        p.addView(act);

        p.addView(primaryBtn("Simpan QR ke Galeri", BLUE, v -> saveQrToGallery()));
        p.addView(primaryBtn("Bagikan QR", CARD2, v -> shareQr()));
        p.addView(footnote("Semua aplikasi QRIS bisa memindai. Nominal bebas."));
    }

    private void showQrFullscreen() {
        try {
            Dialog d = new Dialog(this);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            FrameLayout root = new FrameLayout(this);
            root.setBackgroundColor(0xFF000000);
            ImageView qr = new ImageView(this);
            qr.setImageResource(R.drawable.qris_donasi);
            qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
            qr.setContentDescription(L("Kode QRIS donasi PADMANEGARA STUDIO layar penuh"));
            FrameLayout.LayoutParams qlp = new FrameLayout.LayoutParams(-1, -1);
            qlp.setMargins(dp(12), dp(12), dp(12), dp(12));
            root.addView(qr, qlp);
            TextView hint = txt("Ketuk untuk menutup", 13, SUB, false);
            hint.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(-1, -2);
            hlp.gravity = Gravity.BOTTOM;
            hlp.bottomMargin = dp(24);
            root.addView(hint, hlp);
            root.setOnClickListener(v -> d.dismiss());
            d.setContentView(root);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);
                // Kecerahan maksimal sementara agar QR mudah dipindai;
                // atribut jendela dialog hilang sendiri saat dialog ditutup.
                android.view.WindowManager.LayoutParams attrs = w.getAttributes();
                attrs.screenBrightness = 1f;
                w.setAttributes(attrs);
            }
            d.show();
            if (animEnabled()) {
                root.setAlpha(0f);
                root.animate().alpha(1f).setDuration(240).start();
            }
        } catch (Throwable t) {
            CrashLog.writeNonFatal("showQrFullscreen", t);
            toast("Tidak bisa membuka QR layar penuh.");
        }
    }

    /** Salin byte gambar QRIS asli dari resource, tanpa kompres ulang. */
    private void writeQrRaw(OutputStream out) throws Exception {
        try (InputStream in = getResources().openRawResource(R.drawable.qris_donasi)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        out.flush();
    }

    private void saveQrToGallery() {
        try {
            if (Build.VERSION.SDK_INT < 29
                    && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 77);
                return;
            }
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "QRIS-PADMANEGARA-STUDIO.jpg");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= 29) {
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PadmaClean");
                cv.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            Uri uri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("MediaStore insert null");
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("openOutputStream null");
                writeQrRaw(out);
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
            }
            toast("QR tersimpan di Galeri (Pictures/PadmaClean). "
                    + "Buka aplikasi pembayaran dan pindai dari galeri.");
        } catch (Throwable t) {
            CrashLog.writeNonFatal("saveQrToGallery", t);
            toast("Tidak bisa menyimpan QR ke galeri. Pakai tombol Bagikan QR.");
        }
    }

    private void shareQr() {
        try {
            File f = new File(getCacheDir(), QrProvider.FILE_NAME);
            try (OutputStream out = new FileOutputStream(f)) {
                writeQrRaw(out);
            }
            Uri uri = Uri.parse("content://" + QrProvider.AUTHORITY
                    + "/" + QrProvider.FILE_NAME);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/jpeg");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.setClipData(ClipData.newRawUri("QRIS PADMANEGARA STUDIO", uri));
            i.putExtra(Intent.EXTRA_TEXT,
                    "QRIS donasi PADMANEGARA STUDIO (NMID ID1026654851520)");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Bagikan QRIS"));
        } catch (Throwable t) {
            CrashLog.writeNonFatal("shareQr", t);
            toast("Tidak bisa membagikan QR di HP ini.");
        }
    }

    private void copyText(String label, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, text));
                toast(label + " disalin: " + text);
            }
        } catch (Throwable t) {
            toast("Tidak bisa menyalin " + label + ".");
        }
    }

    /** Buka tautan resmi keluar aplikasi; gagal = pesan, bukan crash. */
    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(i);
        } catch (Throwable t) {
            CrashLog.writeNonFatal("openUrl", t);
            toast("Tidak ada aplikasi untuk membuka tautan itu. Tautannya disalin.");
            copyText("Tautan", url);
        }
    }

    /** Baris sosmed dengan ikon simbol Canvas (kamera/nada), bukan glyph font. */
    private LinearLayout socialRowIcon(int kind, int iconColor, String label,
                                       String value, String url) {
        LinearLayout r = socialRow("", iconColor, ONBTN, label, value, url);
        FrameLayout sq = (FrameLayout) r.getChildAt(0);
        sq.removeAllViews();
        IconView iv = new IconView(this, kind, ONBTN);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(19), dp(19));
        lp.gravity = Gravity.CENTER;
        sq.addView(iv, lp);
        return r;
    }

    /** Baris sosmed ala iOS: kotak ikon berwarna berisi huruf/simbol bersih. */
    private LinearLayout socialRow(String glyph, int iconColor, int glyphColor,
                                   String label, String value, String url) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(9), dp(16), dp(9));
        r.setMinimumHeight(dp(50));
        FrameLayout sq = new FrameLayout(this);
        sq.setBackground(round(iconColor, 7));
        TextView g = txt(glyph, glyph.length() > 1 ? 11 : 16, glyphColor, true);
        g.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(-1, -1);
        glp.gravity = Gravity.CENTER;
        sq.addView(g, glp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(29), dp(29));
        slp.rightMargin = dp(12);
        sq.setLayoutParams(slp);
        r.addView(sq);
        TextView lab = txt(label, 17, TXT, false);
        lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(lab, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView val = txtRaw(value, 15, SUB, false);
        val.setSingleLine(true);
        val.setEllipsize(android.text.TextUtils.TruncateAt.END);
        val.setGravity(Gravity.END);
        val.setPadding(dp(8), 0, 0, 0);
        r.addView(val);
        TextView ch = txt("›", 22, GRAY, false);
        ch.setPadding(dp(6), 0, 0, 0);
        r.addView(ch);
        r.setOnClickListener(v -> openUrl(url));
        pressable(r);
        return r;
    }

    // ---------- Izin ----------

    private boolean hasAllFilesAccess() {
        try {
            if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
            return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    private void openAllFilesPerm() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(new Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            } catch (Throwable ignored) {
            }
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                return;
            } catch (Throwable ignored) {
            }
        }
        toast("Buka Pengaturan > Aplikasi > PadmaClean > Izin untuk memberi akses file.");
    }

    // ---------- Helper dasar ----------

    private TextView txt(String s, int sp, int c, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(L(s));
        tv.setTextSize(sp);
        tv.setTextColor(c);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private String shortPath(String path) {
        try {
            String prefix = Environment.getExternalStorageDirectory().getAbsolutePath();
            if (path.startsWith(prefix)) return path.substring(prefix.length());
        } catch (Throwable ignored) {
        }
        return path;
    }

    static String fmt(long bytes) {
        Locale locale = EN ? Locale.US : new Locale("id", "ID");
        if (bytes < 1024) return bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double v = bytes;
        int i = -1;
        while (v >= 1024 && i < units.length - 1) {
            v /= 1024;
            i++;
        }
        return String.format(locale, "%.1f %s", v, units[i]);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /** Teks apa adanya (nama aplikasi/file/path/log tidak diterjemahkan). */
    private TextView txtRaw(String s, int sp, int c, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(c);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private void toast(String s) {
        try {
            Toast.makeText(this, L(s), Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }
}
