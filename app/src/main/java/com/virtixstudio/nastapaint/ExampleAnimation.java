package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.io.IOException;

/** Animation d'exemple : une balle qui rebondit (12 images, 12 images/s, boucle sans saut). */
final class ExampleAnimation {
    private ExampleAnimation() {
    }

    static Project create(ProjectStore store, String title) throws IOException {
        AnimationFormat f = AnimationFormat.defaultFormat();
        int n = 12;
        Project p = store.create(Project.TYPE_ANIMATION, title, n, f.width, f.height, f.label);
        for (int i = 0; i < n; i++) {
            Bitmap b = frame(f.width, f.height, i, n);
            try {
                store.writePage(p, i, b);
            } finally {
                b.recycle();
            }
        }
        p.fps = 12;
        p.ensureHolds();
        store.save(p);
        return p;
    }

    private static Bitmap frame(int w, int h, int i, int n) {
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
