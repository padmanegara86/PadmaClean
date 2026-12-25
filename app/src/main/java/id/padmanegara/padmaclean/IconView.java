package id.padmanegara.padmaclean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Ikon simbol ala SF Symbols, digambar Canvas (bukan emoji/glyph font,
 * jadi tidak ada tofu di sebagian ROM). Koordinat desain 24x24.
 */
final class IconView extends View {

    static final int HOME = 1, TRASH = 2, GRID = 3, ELLIPSIS = 4, SHIELD = 5,
            STORAGE = 6, CHIP = 7, BOLT = 8, FOLDER = 9, FILE = 10, COPY = 11,
            BOX = 12, CLOCK = 13, INFO = 14, CHECK = 15, WARN = 16, KEY = 17,
            BOOK = 18, LIST = 19, SPARKLE = 20, APPS = 21, DOC = 22,
            GAUGE = 23, THERMO = 24, BATTERY = 25, SNOW = 26, MOON = 27, GAME = 28,
            HEART = 29, GLOBE = 30, SHARE = 31, DOWNLOAD = 32,
            CAMERA = 33, NOTE = 34;

    private final int kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    IconView(Context ctx, int kind, int color) {
        super(ctx);
        this.kind = kind;
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    void setIconColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        c.save();
        c.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        c.scale(s, s);
        paint.setStrokeWidth(1.9f);
        switch (kind) {
            case HOME: {
                stroke();
                Path p = new Path();
                p.moveTo(4, 11); p.lineTo(12, 4); p.lineTo(20, 11);
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(6.5f, 9.5f); p.lineTo(6.5f, 20); p.lineTo(17.5f, 20); p.lineTo(17.5f, 9.5f);
                c.drawPath(p, paint);
                break;
            }
            case TRASH: {
                stroke();
                c.drawLine(4.5f, 6.5f, 19.5f, 6.5f, paint);
                Path p = new Path();
                p.moveTo(6.5f, 6.5f); p.lineTo(7.5f, 20); p.lineTo(16.5f, 20); p.lineTo(17.5f, 6.5f);
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(9.5f, 6.5f); p.lineTo(9.5f, 4); p.lineTo(14.5f, 4); p.lineTo(14.5f, 6.5f);
                c.drawPath(p, paint);
                c.drawLine(10, 10, 10, 16.5f, paint);
                c.drawLine(14, 10, 14, 16.5f, paint);
                break;
            }
            case GRID: case APPS: {
                fill();
                float[][] cells = {{4, 4}, {13.5f, 4}, {4, 13.5f}, {13.5f, 13.5f}};
                for (float[] cell : cells) {
                    c.drawRoundRect(new RectF(cell[0], cell[1], cell[0] + 6.5f, cell[1] + 6.5f),
                            1.8f, 1.8f, paint);
                }
                break;
            }
            case ELLIPSIS: {
                fill();
                c.drawCircle(5, 12, 1.9f, paint);
                c.drawCircle(12, 12, 1.9f, paint);
                c.drawCircle(19, 12, 1.9f, paint);
                break;
            }
            case SHIELD: {
                stroke();
                Path p = new Path();
                p.moveTo(12, 3.5f); p.lineTo(19, 6); p.lineTo(19, 11.5f);
                p.cubicTo(19, 16.5f, 16, 19.5f, 12, 21);
                p.cubicTo(8, 19.5f, 5, 16.5f, 5, 11.5f);
                p.lineTo(5, 6); p.close();
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(8.8f, 11.8f); p.lineTo(11.2f, 14.2f); p.lineTo(15.4f, 9.6f);
                c.drawPath(p, paint);
                break;
            }
            case STORAGE: {
                stroke();
                c.drawRoundRect(new RectF(3.5f, 7, 20.5f, 17), 2.5f, 2.5f, paint);
                c.drawLine(3.5f, 12, 20.5f, 12, paint);
                fill();
                c.drawCircle(17, 14.8f, 1.1f, paint);
                break;
            }
            case CHIP: {
                stroke();
                c.drawRoundRect(new RectF(7, 7, 17, 17), 2, 2, paint);
                for (float v : new float[]{9.5f, 12, 14.5f}) {
                    c.drawLine(v, 3.5f, v, 7, paint);
                    c.drawLine(v, 17, v, 20.5f, paint);
                    c.drawLine(3.5f, v, 7, v, paint);
                    c.drawLine(17, v, 20.5f, v, paint);
                }
                break;
            }
            case BOLT: {
                fill();
                Path p = new Path();
                p.moveTo(13.5f, 3); p.lineTo(6, 13.5f); p.lineTo(11, 13.5f);
                p.lineTo(10, 21); p.lineTo(18, 10); p.lineTo(12.8f, 10); p.close();
                c.drawPath(p, paint);
                break;
            }
            case FOLDER: {
                stroke();
                Path p = new Path();
                p.moveTo(3.5f, 6.5f); p.lineTo(9.5f, 6.5f); p.lineTo(11.5f, 9);
                p.lineTo(20.5f, 9); p.lineTo(20.5f, 18.5f); p.lineTo(3.5f, 18.5f); p.close();
                c.drawPath(p, paint);
                break;
            }
            case FILE: case DOC: {
                stroke();
                Path p = new Path();
                p.moveTo(7, 3.5f); p.lineTo(14, 3.5f); p.lineTo(17.5f, 7);
                p.lineTo(17.5f, 20.5f); p.lineTo(7, 20.5f); p.close();
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(14, 3.5f); p.lineTo(14, 7); p.lineTo(17.5f, 7);
                c.drawPath(p, paint);
                break;
            }
            case COPY: {
                stroke();
                c.drawRoundRect(new RectF(8.5f, 8.5f, 20, 20), 2, 2, paint);
                Path p = new Path();
                p.moveTo(15.5f, 8.5f); p.lineTo(15.5f, 6);
                p.cubicTo(15.5f, 4.6f, 14.4f, 4, 13, 4);
                p.lineTo(6.5f, 4);
                p.cubicTo(5.1f, 4, 4.5f, 4.6f, 4.5f, 6);
                p.lineTo(4.5f, 13);
                p.cubicTo(4.5f, 14.4f, 5.1f, 15.5f, 6.5f, 15.5f);
                p.lineTo(8.5f, 15.5f);
                c.drawPath(p, paint);
                break;
            }
            case BOX: {
                stroke();
                Path p = new Path();
                p.moveTo(12, 3.5f); p.lineTo(20, 7.5f); p.lineTo(20, 16.5f);
                p.lineTo(12, 20.5f); p.lineTo(4, 16.5f); p.lineTo(4, 7.5f); p.close();
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(4, 7.5f); p.lineTo(12, 11.5f); p.lineTo(20, 7.5f);
                p.moveTo(12, 11.5f); p.lineTo(12, 20.5f);
                c.drawPath(p, paint);
                break;
            }
            case CLOCK: {
                stroke();
                c.drawCircle(12, 12, 8.5f, paint);
                Path p = new Path();
                p.moveTo(12, 7.5f); p.lineTo(12, 12); p.lineTo(15.5f, 14);
                c.drawPath(p, paint);
                break;
            }
            case INFO: {
                stroke();
                c.drawCircle(12, 12, 8.5f, paint);
                fill();
                c.drawCircle(12, 8, 1.3f, paint);
                stroke();
                c.drawLine(12, 11.5f, 12, 16.5f, paint);
                break;
            }
            case CHECK: {
                stroke();
                Path p = new Path();
                p.moveTo(5, 12.5f); p.lineTo(10, 17.5f); p.lineTo(19, 6.5f);
                c.drawPath(p, paint);
                break;
            }
            case WARN: {
                stroke();
                Path p = new Path();
                p.moveTo(12, 4.5f); p.lineTo(21, 19.5f); p.lineTo(3, 19.5f); p.close();
                c.drawPath(p, paint);
                c.drawLine(12, 10, 12, 14.5f, paint);
                fill();
                c.drawCircle(12, 17.2f, 1.1f, paint);
                break;
            }
            case KEY: {
                stroke();
                c.drawCircle(8, 15.5f, 4.5f, paint);
                c.drawLine(11.3f, 12.2f, 20, 3.5f, paint);
                c.drawLine(16.5f, 7, 19.5f, 10, paint);
                break;
            }
            case BOOK: {
                stroke();
                Path p = new Path();
                p.moveTo(6, 4); p.lineTo(18.5f, 4); p.lineTo(18.5f, 20);
                p.lineTo(6, 20);
                p.cubicTo(4.8f, 20, 4, 19.2f, 4, 18);
                p.lineTo(4, 6);
                p.cubicTo(4, 4.8f, 4.8f, 4, 6, 4);
                c.drawPath(p, paint);
                c.drawLine(4, 18, 18.5f, 18, paint);
                break;
            }
            case LIST: {
                stroke();
                for (float y : new float[]{6.5f, 12, 17.5f}) {
                    c.drawLine(9.5f, y, 20, y, paint);
                    fill();
                    c.drawCircle(5.5f, y, 1.3f, paint);
                    stroke();
                }
                break;
            }
            case SPARKLE: {
                fill();
                sparkle(c, 11, 13, 8);
                sparkle(c, 18.5f, 6.5f, 3.6f);
                break;
            }
            case GAUGE: {
                stroke();
                Path p = new Path();
                p.addArc(new RectF(4, 5, 20, 21), 180, 180);
                c.drawPath(p, paint);
                c.drawLine(12, 13, 16.5f, 8.5f, paint);
                fill();
                c.drawCircle(12, 13, 1.6f, paint);
                break;
            }
            case THERMO: {
                stroke();
                Path p = new Path();
                p.moveTo(10, 4.5f);
                p.cubicTo(10, 3.4f, 14, 3.4f, 14, 4.5f);
                p.lineTo(14, 14.5f);
                p.cubicTo(16.2f, 15.8f, 17, 17.6f, 17, 19);
                p.cubicTo(17, 21.5f, 14.8f, 23, 12, 23);
                p.cubicTo(9.2f, 23, 7, 21.5f, 7, 19);
                p.cubicTo(7, 17.6f, 7.8f, 15.8f, 10, 14.5f);
                p.close();
                c.drawPath(p, paint);
                fill();
                c.drawCircle(12, 19, 2.4f, paint);
                c.drawLine(12, 19, 12, 9, paint);
                break;
            }
            case BATTERY: {
                stroke();
                c.drawRoundRect(new RectF(3, 8.5f, 19, 15.5f), 3, 3, paint);
                c.drawLine(21, 11, 21, 13, paint);
                fill();
                c.drawRoundRect(new RectF(5, 10.5f, 14, 13.5f), 1.5f, 1.5f, paint);
                break;
            }
            case SNOW: {
                stroke();
                for (int i = 0; i < 3; i++) {
                    double a = Math.PI * i / 3;
                    float dx = (float) Math.cos(a) * 7.5f, dy = (float) Math.sin(a) * 7.5f;
                    c.drawLine(12 - dx, 12 - dy, 12 + dx, 12 + dy, paint);
                }
                break;
            }
            case MOON: {
                stroke();
                Path p = new Path();
                p.moveTo(19.5f, 15.5f);
                p.cubicTo(16, 19.5f, 10, 20.5f, 6.5f, 17);
                p.cubicTo(3.5f, 14, 3.8f, 8.5f, 7, 5.5f);
                p.cubicTo(8.2f, 4.4f, 9.8f, 3.8f, 11.5f, 3.6f);
                p.cubicTo(9.8f, 6.8f, 10.2f, 10.6f, 12.8f, 13);
                p.cubicTo(14.8f, 14.9f, 17.2f, 15.6f, 19.5f, 15.5f);
                p.close();
                c.drawPath(p, paint);
                break;
            }
            case GAME: {
                stroke();
                c.drawRoundRect(new RectF(3, 8, 21, 17), 4.5f, 4.5f, paint);
                c.drawLine(7.5f, 10.8f, 7.5f, 14.2f, paint);
                c.drawLine(5.8f, 12.5f, 9.2f, 12.5f, paint);
                fill();
                c.drawCircle(15.8f, 11.2f, 1.2f, paint);
                c.drawCircle(18.2f, 13.8f, 1.2f, paint);
                break;
            }
            case HEART: {
                fill();
                Path p = new Path();
                p.moveTo(12, 20.5f);
                p.cubicTo(5, 15.5f, 3.2f, 11.8f, 3.2f, 8.6f);
                p.cubicTo(3.2f, 5.6f, 5.4f, 3.6f, 8.1f, 3.6f);
                p.cubicTo(9.8f, 3.6f, 11.3f, 4.5f, 12, 5.9f);
                p.cubicTo(12.7f, 4.5f, 14.2f, 3.6f, 15.9f, 3.6f);
                p.cubicTo(18.6f, 3.6f, 20.8f, 5.6f, 20.8f, 8.6f);
                p.cubicTo(20.8f, 11.8f, 19, 15.5f, 12, 20.5f);
                p.close();
                c.drawPath(p, paint);
                break;
            }
            case GLOBE: {
                stroke();
                c.drawCircle(12, 12, 8.5f, paint);
                c.drawLine(3.5f, 12, 20.5f, 12, paint);
                Path p = new Path();
                p.addArc(new RectF(7.5f, 3.5f, 16.5f, 20.5f), 90, 180);
                c.drawPath(p, paint);
                p.reset();
                p.addArc(new RectF(7.5f, 3.5f, 16.5f, 20.5f), 270, 180);
                c.drawPath(p, paint);
                break;
            }
            case SHARE: {
                stroke();
                c.drawLine(12, 15.5f, 12, 4.5f, paint);
                Path p = new Path();
                p.moveTo(7.5f, 8.5f); p.lineTo(12, 4); p.lineTo(16.5f, 8.5f);
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(6, 11); p.lineTo(4.5f, 11);
                p.lineTo(4.5f, 20); p.lineTo(19.5f, 20);
                p.lineTo(19.5f, 11); p.lineTo(18, 11);
                c.drawPath(p, paint);
                break;
            }
            case DOWNLOAD: {
                stroke();
                c.drawLine(12, 4, 12, 15, paint);
                Path p = new Path();
                p.moveTo(7.5f, 11); p.lineTo(12, 15.5f); p.lineTo(16.5f, 11);
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(4.5f, 16.5f); p.lineTo(4.5f, 20);
                p.lineTo(19.5f, 20); p.lineTo(19.5f, 16.5f);
                c.drawPath(p, paint);
                break;
            }
            case CAMERA: {
                stroke();
                c.drawRoundRect(new RectF(4, 4, 20, 20), 5, 5, paint);
                c.drawCircle(12, 12, 4.2f, paint);
                fill();
                c.drawCircle(17.2f, 6.8f, 1.1f, paint);
                break;
            }
            case NOTE: {
                stroke();
                Path p = new Path();
                p.moveTo(9.5f, 18.5f);
                p.lineTo(9.5f, 5.5f);
                p.cubicTo(11.5f, 7.5f, 14, 8.2f, 17, 8.2f);
                c.drawPath(p, paint);
                fill();
                c.drawCircle(6.8f, 18.5f, 2.9f, paint);
                break;
            }
            default: {
                fill();
                c.drawCircle(12, 12, 4, paint);
            }
        }
        c.restore();
    }

    private void sparkle(Canvas c, float cx, float cy, float r) {
        Path p = new Path();
        int steps = 72;
        for (int i = 0; i <= steps; i++) {
            double th = 2 * Math.PI * i / steps;
            float x = cx + r * (float) Math.pow(Math.cos(th), 3);
            float y = cy + r * (float) Math.pow(Math.sin(th), 3);
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        c.drawPath(p, paint);
    }

    private void stroke() { paint.setStyle(Paint.Style.STROKE); }
    private void fill() { paint.setStyle(Paint.Style.FILL); }
}
