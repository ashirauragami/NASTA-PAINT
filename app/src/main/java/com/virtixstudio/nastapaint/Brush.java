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

    public String name;
    public int shape;
    public float spacing = 0.1f;
    public float hardness = 1f;
    public float opacity = 1f;
    public float scatter = 0f;
    public float sizeJitter = 0f;
    public float sizeScale = 1f;
    public boolean randomAngle = false, followStroke = false;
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
        }
        p.setMaskFilter(null);
        c.restore();
    }
}
