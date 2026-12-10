package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Réinterprète une photo en illustration : lissage, couleurs vives, ombres en paliers. */
final class IllustrationFx {
    private IllustrationFx() { }

    static Bitmap stylize(Bitmap src, int strength) {
        int w0 = src.getWidth(), h0 = src.getHeight();
        float k = Math.min(1f, 320f / Math.max(w0, h0));
        int w = Math.max(8, Math.round(w0 * k));
        int h = Math.max(8, Math.round(h0 * k));
        Bitmap sm = Bitmap.createScaledBitmap(src, w, h, true);
        int[] px = new int[w * h];
        sm.getPixels(px, 0, w, 0, 0, w, h);
        if (sm != src) sm.recycle();
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int a = p >>> 24;
            if (a < 255) {
                float f = a / 255f;
                int r = Math.round(((p >> 16) & 255) * f + 255 * (1 - f));
                int g = Math.round(((p >> 8) & 255) * f + 255 * (1 - f));
                int b = Math.round((p & 255) * f + 255 * (1 - f));
                px[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        for (int it = 0; it < 2; it++) px = smooth(px, w, h);
        int levels = strength >= 7 ? 5 : (strength >= 4 ? 4 : 3);
        float[] hsv = new float[3];
        for (int i = 0; i < px.length; i++) {
            Color.colorToHSV(px[i], hsv);
            hsv[0] = (Math.round(hsv[0] / 15f) * 15f) % 360f;
            hsv[1] = Math.min(1f, hsv[1] * 1.3f);
            float v = Math.round(hsv[2] * (levels - 1)) / (float) (levels - 1);
            hsv[2] = Math.max(0.08f, v);
            px[i] = Color.HSVToColor(255, hsv);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    /** Moyenne 3x3 limitée aux voisins de couleur proche : lisse sans écraser les contours. */
    private static int[] smooth(int[] s, int w, int h) {
        int[] o = s.clone();
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x, c = s[i];
                int cr = (c >> 16) & 255, cg = (c >> 8) & 255, cb = c & 255;
                int sr = 0, sg = 0, sb = 0, n = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int q = s[i + dy * w + dx];
                        int qr = (q >> 16) & 255, qg = (q >> 8) & 255, qb = q & 255;
                        if (Math.abs(qr - cr) + Math.abs(qg - cg) + Math.abs(qb - cb) < 70) {
                            sr += qr; sg += qg; sb += qb; n++;
                        }
                    }
                }
                o[i] = 0xFF000000 | ((sr / n) << 16) | ((sg / n) << 8) | (sb / n);
            }
        }
        return o;
    }
}
