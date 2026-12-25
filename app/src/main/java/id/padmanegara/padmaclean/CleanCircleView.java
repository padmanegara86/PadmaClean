package id.padmanegara.padmaclean;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/**
 * Lingkaran besar Beranda (v1.5 desain ulang, v1.6 teks diperkecil
 * atas screenshot Gian): cincin berlapis + kilau kaca + lotus/petir
 * selaras ikon + bayangan lembut. Teks di-fit measureText maks 58%
 * diameter (margin tepi >=21% diameter per sisi) — jauh dari tepi,
 * tidak kepotong di lebar HP / font scale mana pun.
 * State v1.7 dua tahap: IDLE "Pindai" bernapas, SCANNING radar sweep
 * + cincin persen + count-up ditemukan, RESULT total + "Bersihkan"
 * menunggu ketukan, CLEANING cincin persen + sweep, DONE hijau
 * centang, EMPTY hijau "Sudah Bersih".
 */
public class CleanCircleView extends View {

    public static final int IDLE = 0, SCANNING = 1, DONE = 2, RESULT = 3,
            CLEANING = 4, EMPTY = 5;
    public static final int RUNNING = SCANNING;

    private int state = IDLE;
    private float progress = 0f;
    private String mainText = "Pindai";
    private String subText = "";
    private boolean anim = true;
    private int trackColor = 0xFF2C2C2E;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint petalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();
    private final RectF glassRect = new RectF();
    private final Path boltPath = new Path();
    private final Path petalCenter = new Path();
    private final Path petalLeft = new Path();
    private final Path petalRight = new Path();
    private final Path checkPath = new Path();
    private final Path checkPartial = new Path();
    private final Path clipPath = new Path();
    private PathMeasure checkMeasure;
    private float checkFraction = 0f;
    private ValueAnimator breatheAnim;
    private ValueAnimator checkAnim;
    private ValueAnimator sweepAnim;
    private float sweepAngle = 0f;
    private ValueAnimator iconAnim;
    private float iconPhase = 0f;
    private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF sweepRect = new RectF();
    private float density = 1f;

    public CleanCircleView(Context ctx) {
        super(ctx);
        density = ctx.getResources().getDisplayMetrics().density;
        shadowPaint.setColor(0x33006EE6);
        innerRingPaint.setStyle(Paint.Style.STROKE);
        innerRingPaint.setColor(0x59FFFFFF);
        glassPaint.setColor(0x2EFFFFFF);
        ringTrackPaint.setStyle(Paint.Style.STROKE);
        ringTrackPaint.setStrokeCap(Paint.Cap.ROUND);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeCap(Paint.Cap.ROUND);
        petalPaint.setStyle(Paint.Style.FILL);
        boltPaint.setStyle(Paint.Style.FILL);
        checkPaint.setColor(Color.WHITE);
        checkPaint.setStyle(Paint.Style.STROKE);
        checkPaint.setStrokeCap(Paint.Cap.ROUND);
        checkPaint.setStrokeJoin(Paint.Join.ROUND);
        sweepPaint.setStyle(Paint.Style.STROKE);
        sweepPaint.setStrokeCap(Paint.Cap.ROUND);
        sweepPaint.setColor(0x59FFFFFF);
        sweepDotPaint.setColor(0xCCFFFFFF);
        mainPaint.setColor(Color.WHITE);
        mainPaint.setTextAlign(Paint.Align.CENTER);
        mainPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        subPaint.setColor(0xFFD6E9FF);
        subPaint.setTextAlign(Paint.Align.CENTER);
        setContentDescription(mainText);
    }

    public void setAnimEnabled(boolean enabled) { this.anim = enabled; }
    public void setTrackColor(int color) { trackColor = color; invalidate(); }

    public void setState(int newState, String main, String sub) {
        state = newState;
        if (main != null) mainText = main;
        if (sub != null) subText = sub;
        setContentDescription(mainText);
        if (state == DONE || state == EMPTY) { stopBreathe(); stopSweep(); animateCheck(); }
        else if (state == SCANNING || state == CLEANING) {
            stopBreathe(); checkFraction = 0f; startSweep();
        } else { stopSweep(); checkFraction = 0f; progress = state == RESULT ? 1f : 0f; startBreathe(); }
        invalidate();
    }

    public void setProgress(float p, String main, String sub) {
        progress = Math.max(progress, Math.max(0f, Math.min(1f, p)));
        if (main != null) mainText = main;
        if (sub != null) subText = sub;
        invalidate();
    }

    public int getState() { return state; }

    public void resetProgress() { progress = 0f; invalidate(); }

    private void startSweep() {
        startIconAnim();
        if (!anim || sweepAnim != null || !isAttachedToWindow()) return;
        sweepAnim = ValueAnimator.ofFloat(0f, 360f);
        sweepAnim.setDuration(1400);
        sweepAnim.setRepeatCount(ValueAnimator.INFINITE);
        sweepAnim.setInterpolator(new android.view.animation.LinearInterpolator());
        sweepAnim.addUpdateListener(a -> {
            sweepAngle = (float) a.getAnimatedValue();
            invalidate();
        });
        sweepAnim.start();
    }

    private void stopSweep() {
        if (sweepAnim != null) { sweepAnim.cancel(); sweepAnim = null; }
        stopIconAnim();
    }

    /** Ikon tengah beranimasi halus hanya saat memindai/membersihkan. */
    private void startIconAnim() {
        if (!anim || iconAnim != null || !isAttachedToWindow()) return;
        iconAnim = ValueAnimator.ofFloat(0f, 1f);
        iconAnim.setDuration(2600);
        iconAnim.setRepeatMode(ValueAnimator.REVERSE);
        iconAnim.setRepeatCount(ValueAnimator.INFINITE);
        iconAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        iconAnim.addUpdateListener(a -> {
            iconPhase = (float) a.getAnimatedValue();
            invalidate();
        });
        iconAnim.start();
    }

    private void stopIconAnim() {
        if (iconAnim != null) { iconAnim.cancel(); iconAnim = null; }
        iconPhase = 0f;
    }

    private void startBreathe() {
        if (!anim || breatheAnim != null || !isAttachedToWindow()) return;
        breatheAnim = ValueAnimator.ofFloat(0.988f, 1.012f);
        breatheAnim.setDuration(2600);
        breatheAnim.setRepeatMode(ValueAnimator.REVERSE);
        breatheAnim.setRepeatCount(ValueAnimator.INFINITE);
        breatheAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        breatheAnim.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            setScaleX(s); setScaleY(s);
        });
        breatheAnim.start();
    }

    private void stopBreathe() {
        if (breatheAnim != null) { breatheAnim.cancel(); breatheAnim = null; }
        setScaleX(1f); setScaleY(1f);
    }

    private void animateCheck() {
        if (!anim) { checkFraction = 1f; invalidate(); return; }
        if (checkAnim != null) checkAnim.cancel();
        checkAnim = ValueAnimator.ofFloat(0f, 1f);
        checkAnim.setDuration(450);
        checkAnim.setInterpolator(new DecelerateInterpolator(1.8f));
        checkAnim.addUpdateListener(a -> {
            checkFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        checkAnim.start();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (state == IDLE || state == RESULT) startBreathe();
        if (state == SCANNING || state == CLEANING) startSweep();
    }

    @Override protected void onDetachedFromWindow() {
        stopBreathe();
        stopSweep();
        if (checkAnim != null) { checkAnim.cancel(); checkAnim = null; }
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) / 2f;
        float ringInset = 4f * density;
        ringRect.set(cx - r + ringInset, cy - r + ringInset,
                cx + r - ringInset, cy + r - ringInset);
        ringTrackPaint.setStrokeWidth(5f * density);
        ringPaint.setStrokeWidth(5f * density);
        innerRingPaint.setStrokeWidth(1.5f * density);
        checkPaint.setStrokeWidth(9f * density);
    }

    /** Bangun path lotus+petir dengan alas simbol di baseY (pusat cx). */
    private void buildSymbolPaths(float cx, float baseY, float r) {
        float petalH = r * 0.54f, petalW = r * 0.30f;
        petalCenter.reset();
        petalCenter.moveTo(cx, baseY - petalH);
        petalCenter.cubicTo(cx + petalW, baseY - petalH * 0.55f,
                cx + petalW * 0.72f, baseY - petalH * 0.12f, cx, baseY);
        petalCenter.cubicTo(cx - petalW * 0.72f, baseY - petalH * 0.12f,
                cx - petalW, baseY - petalH * 0.55f, cx, baseY - petalH);
        petalLeft.reset();
        petalLeft.moveTo(cx - petalW * 1.55f, baseY - petalH * 0.42f);
        petalLeft.cubicTo(cx - petalW * 0.55f, baseY - petalH * 0.34f,
                cx - petalW * 0.42f, baseY - petalH * 0.10f, cx - petalW * 0.18f, baseY);
        petalLeft.cubicTo(cx - petalW * 0.95f, baseY - petalH * 0.04f,
                cx - petalW * 1.45f, baseY - petalH * 0.16f,
                cx - petalW * 1.55f, baseY - petalH * 0.42f);
        petalRight.reset();
        petalRight.moveTo(cx + petalW * 1.55f, baseY - petalH * 0.42f);
        petalRight.cubicTo(cx + petalW * 0.55f, baseY - petalH * 0.34f,
                cx + petalW * 0.42f, baseY - petalH * 0.10f, cx + petalW * 0.18f, baseY);
        petalRight.cubicTo(cx + petalW * 0.95f, baseY - petalH * 0.04f,
                cx + petalW * 1.45f, baseY - petalH * 0.16f,
                cx + petalW * 1.55f, baseY - petalH * 0.42f);
        float bw = r * 0.18f, bh = r * 0.30f;
        float bx = cx, by = baseY - petalH * 0.82f;
        boltPath.reset();
        boltPath.moveTo(bx + bw * 0.30f, by);
        boltPath.lineTo(bx - bw * 0.62f, by + bh * 0.58f);
        boltPath.lineTo(bx - bw * 0.04f, by + bh * 0.58f);
        boltPath.lineTo(bx - bw * 0.32f, by + bh);
        boltPath.lineTo(bx + bw * 0.62f, by + bh * 0.40f);
        boltPath.lineTo(bx + bw * 0.04f, by + bh * 0.40f);
        boltPath.close();
    }

    /** Bangun path centang terpusat di slot simbol (cx, slotTop..slotTop+slotH). */
    private void buildCheckPath(float cx, float slotTop, float slotH, float r) {
        float cs = r * 0.40f;
        float midY = slotTop + slotH / 2f;
        checkPath.reset();
        checkPath.moveTo(cx - cs * 0.75f, midY + cs * 0.05f);
        checkPath.lineTo(cx - cs * 0.22f, midY + cs * 0.55f);
        checkPath.lineTo(cx + cs * 0.80f, midY - cs * 0.45f);
        checkMeasure = new PathMeasure(checkPath, false);
    }

    private void drawSparkle(Canvas canvas, float x, float y, float rad) {
        Path p = new Path();
        p.moveTo(x, y - rad);
        p.quadTo(x, y, x + rad, y);
        p.quadTo(x, y, x, y + rad);
        p.quadTo(x, y, x - rad, y);
        p.quadTo(x, y, x, y - rad);
        p.close();
        canvas.drawPath(p, sweepDotPaint);
    }

    private float fitSize(Paint paint, String text, float maxWidth, float startSize) {
        float size = startSize;
        paint.setTextSize(size);
        while (size > 10f * density && paint.measureText(text) > maxWidth) {
            size -= 1f * density;
            paint.setTextSize(size);
        }
        return size;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f;
        boolean done = state == DONE || state == EMPTY;

        canvas.drawCircle(cx, cy + 6f * density, r - 16f * density, shadowPaint);
        ringTrackPaint.setColor(trackColor);
        canvas.drawArc(ringRect, -90f, 360f, false, ringTrackPaint);
        if (state == SCANNING || state == CLEANING || state == RESULT || done) {
            ringPaint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                    done ? 0xFF30D158 : 0xFF64D2FF,
                    done ? 0xFF248A3D : 0xFF0A84FF, Shader.TileMode.CLAMP));
            canvas.drawArc(ringRect, -90f, 360f * Math.max(progress, 0.02f), false, ringPaint);
            ringPaint.setShader(null);
        }

        float bodyR = r - 18f * density;
        circlePaint.setShader(new RadialGradient(cx - bodyR * 0.35f, cy - bodyR * 0.40f,
                bodyR * 1.55f,
                done ? 0xFF3ED97A : 0xFF2E9BFF,
                done ? 0xFF1E7A34 : 0xFF0037BE, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, bodyR, circlePaint);
        circlePaint.setShader(null);
        canvas.drawCircle(cx, cy, bodyR - 3f * density, innerRingPaint);

        glassRect.set(cx - bodyR * 0.72f, cy - bodyR * 0.92f,
                cx + bodyR * 0.72f, cy - bodyR * 0.05f);
        canvas.save();
        clipPath.reset();
        clipPath.addCircle(cx, cy, bodyR, Path.Direction.CW);
        canvas.clipPath(clipPath);
        canvas.drawOval(glassRect, glassPaint);
        if (state == SCANNING || state == CLEANING) {
            // v2.0 sweep tipis di cincin saja: radius 92dp stroke 3dp
            // (diameter 228dp), tepi dalam 90,5dp dari pusat; grup
            // tengah sudut maks ~82dp, jarak aman >=8,5dp. Tidak ada
            // blob terang menimpa ikon/angka/persen.
            float sweepR = bodyR - 4f * density;
            sweepPaint.setStrokeWidth(3f * density);
            sweepRect.set(cx - sweepR, cy - sweepR, cx + sweepR, cy + sweepR);
            canvas.drawArc(sweepRect, sweepAngle - 90f, 55f, false, sweepPaint);
            float headRad = (float) Math.toRadians(sweepAngle - 35f);
            canvas.drawCircle(cx + (float) Math.cos(headRad) * sweepR,
                    cy + (float) Math.sin(headRad) * sweepR,
                    1.5f * density, sweepDotPaint);
        }
        canvas.restore();

        // v1.8 PRESISI TENGAH: grup simbol+teks dihitung sebagai satu
        // kesatuan dari pusat lingkaran (cx,cy) yang sama di semua
        // keadaan. groupTop = cy - groupH/2 persis, teks rata tengah
        // di cx, jadi offset pusat grup vs pusat lingkaran = 0 secara
        // konstruksi (horizontal dan vertikal).
        float maxW = r * 2f * 0.58f;
        String main = mainText == null ? "" : mainText;
        float startSize = state == RESULT ? r * 0.24f : r * 0.185f;
        boolean twoLines = main.contains(" & ");
        String l1 = main, l2 = null;
        if (twoLines) {
            int split = main.indexOf(" & ") + 2;
            l1 = main.substring(0, split).trim();
            l2 = main.substring(split).trim();
        }
        float mainSize = fitSize(mainPaint, l1, maxW, startSize);
        if (l2 != null) mainSize = Math.min(mainSize, fitSize(mainPaint, l2, maxW, startSize));
        mainPaint.setTextSize(mainSize);
        Paint.FontMetrics mfm = mainPaint.getFontMetrics();
        float mainLineH = (mfm.descent - mfm.ascent);
        float mainH = twoLines ? mainLineH * 2f : mainLineH;
        boolean hasSub = subText != null && !subText.isEmpty();
        float subSize = 0f, subH = 0f;
        Paint.FontMetrics sfm = null;
        if (hasSub) {
            subSize = fitSize(subPaint, subText, maxW, r * 0.115f);
            subPaint.setTextSize(subSize);
            sfm = subPaint.getFontMetrics();
            subH = sfm.descent - sfm.ascent;
        }
        float symbolH = r * 0.54f;
        float gapSymbol = r * 0.08f;
        float gapSub = hasSub ? r * 0.04f : 0f;
        float groupH = symbolH + gapSymbol + mainH + gapSub + subH;
        float groupTop = cy - groupH / 2f;
        float symbolBaseY = groupTop + symbolH;

        if (done) {
            buildCheckPath(cx, groupTop, symbolH, r);
            if (checkMeasure != null && checkFraction > 0f) {
                checkPartial.reset();
                checkMeasure.getSegment(0,
                        checkMeasure.getLength() * checkFraction, checkPartial, true);
                canvas.drawPath(checkPartial, checkPaint);
            }
        } else {
            buildSymbolPaths(cx, symbolBaseY, r);
            boolean working = state == SCANNING || state == CLEANING;
            float pivotY = groupTop + symbolH / 2f;
            canvas.save();
            if (working && anim) {
                double wave = Math.sin(iconPhase * Math.PI * 2.0);
                double wave2 = Math.sin(iconPhase * Math.PI * 2.0 + 1.1);
                float scale = 1f + 0.02f * (float) wave;
                canvas.translate(cx, pivotY);
                canvas.rotate(2f * (float) wave2);
                canvas.scale(scale, scale);
                canvas.translate(-cx, -pivotY);
                boltPaint.setAlpha(178 + (int) (77 * (0.5 + 0.5 * wave)));
            } else {
                boltPaint.setAlpha(255);
            }
            petalPaint.setColor(0xB3FFFFFF);
            canvas.drawPath(petalLeft, petalPaint);
            canvas.drawPath(petalRight, petalPaint);
            petalPaint.setColor(Color.WHITE);
            canvas.drawPath(petalCenter, petalPaint);
            boltPaint.setColor(0xFF0066EE);
            if (working && anim) {
                double wave = Math.sin(iconPhase * Math.PI * 2.0);
                boltPaint.setAlpha(178 + (int) (77 * (0.5 + 0.5 * wave)));
            }
            canvas.drawPath(boltPath, boltPaint);
            boltPaint.setAlpha(255);
            if (working && anim) {
                // Sparkle kecil opacity rendah di sisi ikon.
                double tw = 0.5 + 0.5 * Math.sin(iconPhase * Math.PI * 4.0);
                sweepDotPaint.setAlpha(60 + (int) (90 * tw));
                drawSparkle(canvas, cx - r * 0.48f, groupTop + symbolH * 0.30f,
                        4f * density);
                sweepDotPaint.setAlpha(150 - (int) (90 * tw));
                drawSparkle(canvas, cx + r * 0.48f, groupTop + symbolH * 0.22f,
                        3f * density);
                sweepDotPaint.setAlpha(204);
            }
            canvas.restore();
        }

        float mainTop = symbolBaseY + gapSymbol;
        float baseline = mainTop - mfm.ascent;
        canvas.drawText(l1, cx, baseline, mainPaint);
        if (l2 != null) canvas.drawText(l2, cx, baseline + mainLineH, mainPaint);
        if (hasSub) {
            float subBaseline = mainTop + mainH + gapSub - sfm.ascent;
            canvas.drawText(subText, cx, subBaseline, subPaint);
        }
    }
}
