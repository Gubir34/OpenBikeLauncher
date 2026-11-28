package tr.bisiklet.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Kaynak dosyası gerektirmeyen, kodla çizilen tek renkli ikonlar. */
class Ico extends Drawable {
    static final int SUN = 0, MOON = 1, AUTO = 2, APPS = 3, EYE = 4, EYE_OFF = 5, PORT = 6, LAND = 7, ROT = 8, BATT = 9, PLAY = 10, STOP = 11, PREV = 12, PLAY_PAUSE = 13, NEXT = 14, ARROW = 15, LOCK = 16, SLIDERS = 17, SOS = 18;

    final int kind;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    int level = 100;          // BATT için
    boolean charging;         // BATT için
    int levelColor, cutColor; // BATT için
    float rot;                // ARROW için: derece, 0 = yukarı

    Ico(int kind, int color) {
        this.kind = kind;
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        stroke.setColor(color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        levelColor = color;
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float cx = b.exactCenterX(), cy = b.exactCenterY();
        if (kind == BATT) { drawBattery(c, b); return; }
        float w = Math.min(b.width(), b.height());
        stroke.setStrokeWidth(w * 0.085f);
        switch (kind) {
            case SUN:
                c.drawCircle(cx, cy, w * 0.19f, fill);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    float co = (float) Math.cos(a), si = (float) Math.sin(a);
                    c.drawLine(cx + co * w * 0.31f, cy + si * w * 0.31f, cx + co * w * 0.43f, cy + si * w * 0.43f, stroke);
                }
                break;
            case MOON: {
                Path a = new Path();
                a.addCircle(cx, cy, w * 0.36f, Path.Direction.CW);
                Path m = new Path();
                m.addCircle(cx + w * 0.2f, cy - w * 0.17f, w * 0.29f, Path.Direction.CW);
                a.op(m, Path.Op.DIFFERENCE);
                c.drawPath(a, fill);
                break;
            }
            case AUTO: {
                float r = w * 0.34f;
                c.drawCircle(cx, cy, r, stroke);
                c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 90, 180, true, fill);
                break;
            }
            case APPS: {
                float r = w * 0.075f, g = w * 0.27f;
                for (int i = -1; i <= 1; i++)
                    for (int j = -1; j <= 1; j++) c.drawCircle(cx + i * g, cy + j * g, r, fill);
                break;
            }
            case EYE:
            case EYE_OFF: {
                Path e = new Path();
                e.moveTo(cx - w * 0.42f, cy);
                e.quadTo(cx, cy - w * 0.42f, cx + w * 0.42f, cy);
                e.quadTo(cx, cy + w * 0.42f, cx - w * 0.42f, cy);
                e.close();
                c.drawPath(e, stroke);
                c.drawCircle(cx, cy, w * 0.12f, fill);
                if (kind == EYE_OFF) c.drawLine(cx - w * 0.36f, cy + w * 0.36f, cx + w * 0.36f, cy - w * 0.36f, stroke);
                break;
            }
            case PORT:
                rr(c, cx, cy, w * 0.21f, w * 0.38f, w);
                break;
            case LAND:
                rr(c, cx, cy, w * 0.38f, w * 0.21f, w);
                break;
            case ROT: {
                float r = w * 0.32f;
                c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -90, 270, false, stroke);
                float ex = cx - r, ey = cy, a = w * 0.13f;
                c.drawLine(ex, ey, ex - a, ey + a, stroke);
                c.drawLine(ex, ey, ex + a, ey + a, stroke);
                break;
            }
            case PLAY: {
                Path t = new Path();
                t.moveTo(cx - w * 0.26f, cy - w * 0.36f);
                t.lineTo(cx + w * 0.36f, cy);
                t.lineTo(cx - w * 0.26f, cy + w * 0.36f);
                t.close();
                c.drawPath(t, fill);
                break;
            }
            case LOCK: {
                c.drawRoundRect(cx - w * 0.28f, cy - w * 0.04f, cx + w * 0.28f, cy + w * 0.36f, w * 0.07f, w * 0.07f, stroke);
                float r = w * 0.17f;
                c.drawArc(new RectF(cx - r, cy - w * 0.38f, cx + r, cy - w * 0.38f + 2 * r), 180, 180, false, stroke);
                c.drawLine(cx - r, cy - w * 0.38f + r, cx - r, cy - w * 0.04f, stroke);
                c.drawLine(cx + r, cy - w * 0.38f + r, cx + r, cy - w * 0.04f, stroke);
                c.drawCircle(cx, cy + w * 0.16f, w * 0.05f, fill);
                break;
            }
            case SLIDERS: {
                float[] ys = {-0.25f, 0, 0.25f}, ks = {-0.14f, 0.16f, -0.04f};
                for (int i = 0; i < 3; i++) {
                    float y = cy + w * ys[i];
                    c.drawLine(cx - w * 0.36f, y, cx + w * 0.36f, y, stroke);
                    c.drawCircle(cx + w * ks[i], y, w * 0.085f, fill);
                }
                break;
            }
            case SOS: {
                Path t = new Path();
                t.moveTo(cx, cy - w * 0.36f);
                t.lineTo(cx + w * 0.4f, cy + w * 0.33f);
                t.lineTo(cx - w * 0.4f, cy + w * 0.33f);
                t.close();
                c.drawPath(t, stroke);
                c.drawLine(cx, cy - w * 0.1f, cx, cy + w * 0.1f, stroke);
                c.drawCircle(cx, cy + w * 0.21f, w * 0.05f, fill);
                break;
            }
            case ARROW: {
                c.save();
                c.rotate(rot, cx, cy);
                Path a = new Path();
                a.moveTo(cx, cy - w * 0.42f);
                a.lineTo(cx + w * 0.3f, cy + w * 0.02f);
                a.lineTo(cx + w * 0.09f, cy + w * 0.02f);
                a.lineTo(cx + w * 0.09f, cy + w * 0.42f);
                a.lineTo(cx - w * 0.09f, cy + w * 0.42f);
                a.lineTo(cx - w * 0.09f, cy + w * 0.02f);
                a.lineTo(cx - w * 0.3f, cy + w * 0.02f);
                a.close();
                c.drawPath(a, fill);
                c.restore();
                break;
            }
            case PREV:
            case NEXT: {
                float d = kind == NEXT ? 1 : -1, hh = w * 0.27f, bw = w * 0.09f;
                tri(c, cx - d * w * 0.26f, cy - hh, cx - d * w * 0.26f, cy + hh, cx + d * w * 0.2f, cy);
                float bx = cx + d * w * 0.2f;
                c.drawRect(Math.min(bx, bx + d * bw), cy - hh, Math.max(bx, bx + d * bw), cy + hh, fill);
                break;
            }
            case PLAY_PAUSE: {
                float hh = w * 0.25f, bw = w * 0.08f;
                tri(c, cx - w * 0.38f, cy - hh, cx - w * 0.38f, cy + hh, cx + w * 0.02f, cy);
                c.drawRect(cx + w * 0.12f, cy - hh, cx + w * 0.12f + bw, cy + hh, fill);
                c.drawRect(cx + w * 0.28f, cy - hh, cx + w * 0.28f + bw, cy + hh, fill);
                break;
            }
            case STOP: {
                float r = w * 0.3f;
                c.drawRoundRect(cx - r, cy - r, cx + r, cy + r, w * 0.07f, w * 0.07f, fill);
                break;
            }
        }
    }

    void tri(Canvas c, float x0, float y0, float x1, float y1, float x2, float y2) {
        Path t = new Path();
        t.moveTo(x0, y0);
        t.lineTo(x1, y1);
        t.lineTo(x2, y2);
        t.close();
        c.drawPath(t, fill);
    }

    void rr(Canvas c, float cx, float cy, float hw, float hh, float w) {
        c.drawRoundRect(cx - hw, cy - hh, cx + hw, cy + hh, w * 0.07f, w * 0.07f, stroke);
    }

    void drawBattery(Canvas c, Rect b) {
        float h = b.height(), w = b.width();
        float sw = h * 0.12f;
        stroke.setStrokeWidth(sw);
        float tip = w * 0.08f;
        RectF body = new RectF(b.left + sw / 2, b.top + sw / 2, b.right - tip - sw / 2, b.bottom - sw / 2);
        c.drawRoundRect(body, h * 0.18f, h * 0.18f, stroke);
        c.drawRoundRect(b.right - tip, b.top + h * 0.3f, b.right, b.bottom - h * 0.3f, tip / 2, tip / 2, fill);
        float in = sw * 1.4f;
        float fw = (body.width() - 2 * in) * Math.max(0, Math.min(100, level)) / 100f;
        Paint lp = new Paint(fill);
        lp.setColor(levelColor);
        c.drawRoundRect(body.left + in, body.top + in, body.left + in + fw, body.bottom - in, h * 0.08f, h * 0.08f, lp);
        if (charging) {
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
            bp.setColor(cutColor);
            float mx = body.centerX(), my = body.centerY(), s = h * 0.36f;
            Path bolt = new Path();
            bolt.moveTo(mx + s * 0.25f, my - s);
            bolt.lineTo(mx - s * 0.55f, my + s * 0.12f);
            bolt.lineTo(mx - s * 0.02f, my + s * 0.12f);
            bolt.lineTo(mx - s * 0.25f, my + s);
            bolt.lineTo(mx + s * 0.55f, my - s * 0.12f);
            bolt.lineTo(mx + s * 0.02f, my - s * 0.12f);
            bolt.close();
            c.drawPath(bolt, bp);
        }
    }

    @Override public void setAlpha(int a) { fill.setAlpha(a); stroke.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); stroke.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
