package com.virtixstudio.nastapaint;
import android.graphics.*;
import java.util.Random;

final class BoxTool {
    static void add(DrawingView dv) {
        int w = dv.getPageWidth(), h = dv.getPageHeight();
        if (w <= 0 || h <= 0) return;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random();
        int[][] faces = {{0,1,3,2},{4,6,7,5},{0,4,5,1},{2,3,7,6},{0,2,6,4},{1,5,7,3}};
        for (int k = 0; k < 12; k++) {
            double[] s = {.5 + r.nextDouble() * .5, .5 + r.nextDouble() * .8, .5 + r.nextDouble() * .5};
            double ax = r.nextDouble() * 6.28, ay = r.nextDouble() * 6.28, dist = 3.2 + r.nextDouble() * 3;
            double size = Math.min(w / 3f, h / 4f) * .28;
            double cx = (k % 3 + .5) * w / 3, cy = (k / 3 + .5) * h / 4;
            double[][] v = new double[8][];
            for (int i = 0; i < 8; i++) {
                double x = (i & 4) == 0 ? -s[0] : s[0], y = (i & 2) == 0 ? -s[1] : s[1], z = (i & 1) == 0 ? -s[2] : s[2];
                double y2 = y * Math.cos(ax) - z * Math.sin(ax), z2 = y * Math.sin(ax) + z * Math.cos(ax);
                v[i] = new double[]{x * Math.cos(ay) + z2 * Math.sin(ay), y2, -x * Math.sin(ay) + z2 * Math.cos(ay)};
            }
            int shown = 0;
            for (int[] f : faces) {
                double[] m = new double[3];
                for (int i : f) for (int a = 0; a < 3; a++) m[a] += v[i][a] / 4;
                if (m[0] * m[0] + m[1] * m[1] + m[2] * (m[2] + dist) >= 0) continue;
                Path path = new Path();
                for (int j = 0; j < 4; j++) {
                    double[] q = v[f[j]];
                    float px = (float) (cx + size * dist * q[0] / (q[2] + dist));
                    float py = (float) (cy + size * dist * q[1] / (q[2] + dist));
                    if (j == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                path.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(shown++ == 0 ? 0xFF3B82F6 : Color.WHITE);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(2f, w / 500f));
                p.setColor(0xFF3B82F6);
                c.drawPath(path, p);
            }
        }
        if (!dv.addImageLayer("Boîtes", b)) b.recycle();
    }
}
