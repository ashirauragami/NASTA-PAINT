package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.io.File;
import java.io.IOException;

/** Exemples d'animation avec son (12 images, 12 images/s). */
final class ExampleAnimation {
    static final String[] NOMS = {"balle", "coeur"};
    private static final int RATE = 44100;

    private ExampleAnimation() {
    }

    static Project create(ProjectStore store, String title, int kind) throws IOException {
        AnimationFormat f = AnimationFormat.defaultFormat();
        int n = 12;
        Project p = store.create(Project.TYPE_ANIMATION, title, n, f.width, f.height, f.label);
        for (int i = 0; i < n; i++) {
            Bitmap b = kind == 0 ? ball(f.width, f.height, i, n) : heart(f.width, f.height, i);
            try {
                store.writePage(p, i, b);
            } finally {
                b.recycle();
            }
        }
        p.fps = 12;
        p.ensureHolds();
        try {
            AudioConvert.fromPcm(sound(kind), RATE, new File(store.projectDir(p), "audio.m4a"));
            p.audio = "audio.m4a";
        } catch (Exception e) {
            p.audio = "";
        }
        store.save(p);
        return p;
    }

    private static short[] sound(int kind) {
        short[] s = new short[RATE];
        double phase = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            double freq;
            double amp;
            if (kind == 0) {
                freq = 160 + 900 * t;
                amp = Math.exp(-9 * t);
            } else {
                freq = 110;
                amp = Math.exp(-22 * t) + (t >= 0.25 ? 0.7 * Math.exp(-22 * (t - 0.25)) : 0);
            }
            phase += 2 * Math.PI * freq / RATE;
            s[i] = (short) (Math.sin(phase) * Math.min(1, amp) * Math.min(1, t * 200) * 26000);
        }
        return s;
    }

    private static Bitmap heart(int w, int h, int i) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFFFFFFF);
        float[] beat = {1.18f, 1.08f, 1f, 1.14f, 1.06f, 1f, 1f, 1f, 1f, 1f, 1f, 1f};
        float s = h * 0.22f * beat[i];
        float x = w / 2f;
        float y = h / 2f;
        Path path = new Path();
        path.moveTo(x, y + s);
        path.cubicTo(x - s * 1.6f, y - s * 0.1f, x - s * 0.7f, y - s * 1.2f, x, y - s * 0.4f);
        path.cubicTo(x + s * 0.7f, y - s * 1.2f, x + s * 1.6f, y - s * 0.1f, x, y + s);
        path.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFE5533D);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, h * 0.006f));
        p.setColor(0xFF1B1C1F);
        c.drawPath(path, p);
        return b;
    }

    private static Bitmap ball(int w, int h, int i, int n) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFFFFFFF);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float ground = h * 0.78f;
        float r = h * 0.09f;
        float hmax = h * 0.45f;
        float k = (float) Math.abs(Math.sin(Math.PI * i / n));
        float sq = k < 0.25f ? 0.25f * (1f - k / 0.25f) : 0f;
        float rx = r * (1f + sq);
        float ry = r * (1f - sq);
        float cx = w / 2f;
        float cy = ground - ry - hmax * k;
        float sw = rx * (1.3f - 0.6f * k);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33000000);
        c.drawOval(new RectF(cx - sw, ground - h * 0.012f, cx + sw, ground + h * 0.012f), p);
        p.setColor(0xFF1B1C1F);
        p.setStrokeWidth(Math.max(2f, h * 0.006f));
        c.drawLine(w * 0.1f, ground, w * 0.9f, ground, p);
        RectF ball = new RectF(cx - rx, cy - ry, cx + rx, cy + ry);
        p.setColor(0xFFE5533D);
        c.drawOval(ball, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF1B1C1F);
        c.drawOval(ball, p);
        return b;
    }
}
