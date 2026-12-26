package com.virtixstudio.nastapaint;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

public class Brush {
    public static final int CIRCLE = 0, SQUARE = 1, TRIANGLE = 2, DIAMOND = 3, HEXAGON = 4, STAR = 5,
            HEART = 6, FLOWER = 7, LEAF = 8, DASH = 9, RING = 10, CROSS = 11;
    public static final int SWIRL = 12, FISH = 13, RAIN = 14, HATCH = 15, CROSSHATCH = 16, LEAF2 = 17,
            DROP = 18, SNOW = 19, WAVE = 20, SPARK = 21, BUBBLE = 22, GRASS = 23, CLOUD = 24, MOON = 25,
            BIRD = 26, FEATHER = 27, SCALE = 28, DOTS = 29, ZIGZAG = 30, FUR = 31, MAPLE = 32, PETAL = 33;

    public String name;
    public int shape;
    public float spacing = 0.1f;
    public float hardness = 1f;
    public float opacity = 1f;
    public float scatter = 0f;
    public float sizeJitter = 0f;
    public float sizeScale = 1f;
    public boolean randomAngle = false, followStroke = false;
    public boolean pixel = false;
    public int pixelCell = 0; // > 0 : pixel fixe, sinon suit l épaisseur
    public int tone = -1; // >= 0 : trame (indice ExtraTools), peinte avec un masque motif
    public float taperIn = 0f, taperOut = 0f, tipMin = 0.15f; // pointes (en multiples de la taille)

    public Brush(String name, int shape) {
        this.name = name;
        this.shape = shape;
    }

    private static Path poly(int n, float r, float rotDeg, float inner) {
        Path p = new Path();
        int pts = inner > 0 ? n * 2 : n;
        for (int i = 0; i < pts; i++) {
            double a = Math.toRadians(rotDeg + i * 360.0 / pts);
            float rr = (inner > 0 && i % 2 == 1) ? r * inner : r;
            float x = (float) Math.cos(a) * rr, y = (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    public void drawStamp(Canvas c, Paint p, float x, float y, float s, float angle) {
        float r = s / 2f;
        boolean soft = hardness < 1f;
        c.save();
        c.translate(x, y);
        c.rotate(angle);
        if (soft && shape != CIRCLE) {
            p.setMaskFilter(new BlurMaskFilter(Math.max(1f, s * (1f - hardness) * 0.4f), BlurMaskFilter.Blur.NORMAL));
        }
        switch (shape) {
            case CIRCLE:
                if (soft) {
                    int base = p.getColor() | 0xFF000000;
                    p.setShader(new RadialGradient(0, 0, r, new int[]{base, base, base & 0x00FFFFFF},
                            new float[]{0f, hardness, 1f}, Shader.TileMode.CLAMP));
                    c.drawCircle(0, 0, r, p);
                    p.setShader(null);
                } else {
                    c.drawCircle(0, 0, r, p);
                }
                break;
            case SQUARE: c.drawRect(-r, -r, r, r, p); break;
            case TRIANGLE: c.drawPath(poly(3, r, -90, 0), p); break;
            case DIAMOND: c.drawPath(poly(4, r, 0, 0), p); break;
            case HEXAGON: c.drawPath(poly(6, r, 0, 0), p); break;
            case STAR: c.drawPath(poly(5, r, -90, 0.45f), p); break;
            case HEART: {
                Path h = new Path();
                h.moveTo(0, r * 0.9f);
                h.cubicTo(-r * 1.6f, -r * 0.1f, -r * 0.8f, -r * 1.1f, 0, -r * 0.4f);
                h.cubicTo(r * 0.8f, -r * 1.1f, r * 1.6f, -r * 0.1f, 0, r * 0.9f);
                h.close();
                c.drawPath(h, p);
                break;
            }
            case FLOWER:
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(i * 60);
                    c.drawCircle((float) Math.cos(a) * r * 0.55f, (float) Math.sin(a) * r * 0.55f, r * 0.45f, p);
                }
                c.drawCircle(0, 0, r * 0.35f, p);
                break;
            case LEAF: c.drawOval(new RectF(-r, -r * 0.45f, r, r * 0.45f), p); break;
            case DASH: c.drawRoundRect(new RectF(-r, -r * 0.18f, r, r * 0.18f), r * 0.18f, r * 0.18f, p); break;
            case RING:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.25f));
                c.drawCircle(0, 0, r * 0.85f, p);
                p.setStyle(Paint.Style.FILL);
                break;
            case CROSS:
                c.drawRect(-r, -r * 0.2f, r, r * 0.2f, p);
                c.drawRect(-r * 0.2f, -r, r * 0.2f, r, p);
                break;
            default:
                drawExtra(c, p, r);
                break;
        }
        p.setMaskFilter(null);
        c.restore();
    }

    private static final float TAU = (float) (Math.PI * 2);

    /** Formes ajoutées : tourbillon, poisson, pluie, hachures, feuilles, flocon, nuage, etc. */
    private void drawExtra(Canvas c, Paint p, float r) {
        Paint.Style os = p.getStyle();
        Paint.Cap oc = p.getStrokeCap();
        Paint.Join oj = p.getStrokeJoin();
        float ow = p.getStrokeWidth();
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        Path q = new Path();
        switch (shape) {
            case SWIRL: {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.12f));
                q.moveTo(0, 0);
                for (int i = 1; i <= 70; i++) {
                    float a = i * 0.2f;
                    float rr = r * i / 70f;
                    q.lineTo((float) Math.cos(a) * rr, (float) Math.sin(a) * rr);
                }
                c.drawPath(q, p);
                break;
            }
            case FISH:
                p.setStyle(Paint.Style.FILL);
                c.drawOval(new RectF(-r * 0.7f, -r * 0.4f, r, r * 0.4f), p);
                q.moveTo(-r * 0.55f, 0);
                q.lineTo(-r, -r * 0.45f);
                q.lineTo(-r, r * 0.45f);
                q.close();
                c.drawPath(q, p);
                break;
            case RAIN:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.1f));
                c.drawLine(-r * 0.3f, -r, r * 0.3f, r, p);
                break;
            case HATCH:
            case CROSSHATCH:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.08f));
                c.clipRect(-r, -r, r, r);
                for (int k = -2; k <= 2; k++) {
                    float d = k * r * 0.6f;
                    c.drawLine(-r, d + r, r, d - r, p);
                    if (shape == CROSSHATCH) {
                        c.drawLine(-r, d - r, r, d + r, p);
                    }
                }
                break;
            case LEAF2:
                p.setStyle(Paint.Style.FILL);
                q.moveTo(-r, 0);
                q.quadTo(0, -r * 0.8f, r, 0);
                q.quadTo(0, r * 0.8f, -r, 0);
                c.drawPath(q, p);
                break;
            case DROP:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(0, r * 0.3f, r * 0.65f, p);
                q.moveTo(0, -r);
                q.lineTo(r * 0.6f, r * 0.15f);
                q.lineTo(-r * 0.6f, r * 0.15f);
                q.close();
                c.drawPath(q, p);
                break;
            case SNOW:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.1f));
                for (int i = 0; i < 3; i++) {
                    c.save();
                    c.rotate(i * 60);
                    c.drawLine(-r, 0, r, 0, p);
                    c.restore();
                }
                break;
            case WAVE:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.14f));
                q.moveTo(-r, 0);
                for (int i = 1; i <= 24; i++) {
                    float t = i / 24f;
                    q.lineTo(-r + 2 * r * t, (float) Math.sin(t * TAU * 1.5f) * r * 0.4f);
                }
                c.drawPath(q, p);
                break;
            case SPARK:
                p.setStyle(Paint.Style.FILL);
                c.drawPath(poly(4, r, -90, 0.18f), p);
                break;
            case BUBBLE:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.1f));
                c.drawCircle(0, 0, r * 0.85f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(-r * 0.35f, -r * 0.35f, r * 0.12f, p);
                break;
            case GRASS:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.12f));
                for (int i = -1; i <= 1; i++) {
                    Path b = new Path();
                    b.moveTo(i * r * 0.4f, r);
                    b.quadTo(i * r * 0.2f, 0, i * r * 0.6f, -r * (0.7f + 0.15f * (i + 1)));
                    c.drawPath(b, p);
                }
                break;
            case CLOUD:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(-r * 0.5f, r * 0.1f, r * 0.45f, p);
                c.drawCircle(0, -r * 0.15f, r * 0.6f, p);
                c.drawCircle(r * 0.5f, r * 0.1f, r * 0.45f, p);
                c.drawRect(-r * 0.5f, r * 0.1f, r * 0.5f, r * 0.55f, p);
                break;
            case MOON: {
                p.setStyle(Paint.Style.FILL);
                Path a = new Path();
                a.addCircle(0, 0, r, Path.Direction.CW);
                Path b = new Path();
                b.addCircle(r * 0.4f, -r * 0.1f, r * 0.8f, Path.Direction.CW);
                a.op(b, Path.Op.DIFFERENCE);
                c.drawPath(a, p);
                break;
            }
            case BIRD:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.12f));
                q.moveTo(-r, -r * 0.2f);
                q.quadTo(-r * 0.5f, -r * 0.6f, 0, r * 0.1f);
                q.quadTo(r * 0.5f, -r * 0.6f, r, -r * 0.2f);
                c.drawPath(q, p);
                break;
            case FEATHER:
                p.setStyle(Paint.Style.FILL);
                q.moveTo(-r, r * 0.2f);
                q.quadTo(0, -r * 0.9f, r, -r * 0.1f);
                q.quadTo(0, r * 0.3f, -r, r * 0.2f);
                c.drawPath(q, p);
                break;
            case SCALE:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.12f));
                c.drawArc(new RectF(-r, -r, r, r), 180, 180, false, p);
                c.drawArc(new RectF(-r * 0.55f, -r * 0.55f, r * 0.55f, r * 0.55f), 180, 180, false, p);
                break;
            case DOTS:
                p.setStyle(Paint.Style.FILL);
                for (int gx = -1; gx <= 1; gx++) {
                    for (int gy = -1; gy <= 1; gy++) {
                        c.drawCircle(gx * r * 0.6f, gy * r * 0.6f, r * 0.18f, p);
                    }
                }
                break;
            case ZIGZAG:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.12f));
                q.moveTo(-r, r * 0.4f);
                for (int i = 1; i <= 6; i++) {
                    q.lineTo(-r + 2 * r * i / 6f, (i % 2 == 0) ? r * 0.4f : -r * 0.4f);
                }
                c.drawPath(q, p);
                break;
            case FUR:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, r * 0.08f));
                for (int i = -2; i <= 2; i++) {
                    Path b = new Path();
                    b.moveTo(0, r * 0.5f);
                    b.quadTo(i * r * 0.2f, 0, i * r * 0.35f, -r);
                    c.drawPath(b, p);
                }
                break;
            case MAPLE:
                p.setStyle(Paint.Style.FILL);
                c.drawPath(poly(7, r, -90, 0.5f), p);
                break;
            case PETAL:
                p.setStyle(Paint.Style.FILL);
                q.moveTo(0, r);
                q.quadTo(-r * 0.9f, 0, 0, -r);
                q.quadTo(r * 0.9f, 0, 0, r);
                c.drawPath(q, p);
                break;
            default:
                break;
        }
        p.setStyle(os);
        p.setStrokeCap(oc);
        p.setStrokeJoin(oj);
        p.setStrokeWidth(ow);
    }
}
