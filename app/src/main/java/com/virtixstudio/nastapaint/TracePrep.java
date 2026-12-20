package com.virtixstudio.nastapaint;

/** Prétraitement du tracé : étire le contraste et accentue les contours (images floues). */
class TracePrep {
    /** 0 = désactivé, 1 = normal, 2 = fort. */
    static float force = 1f;

    /** 0 = aucun, 1 = fond uniforme, 2 = traits fins, 3 = noir et blanc net, 4 = traits pâles. */
    static int mode = 0;

    static float[] run(float[] g, int w, int h) {
        float[] o0 = prep(g, w, h);
        return mode == 0 ? o0 : filter(o0, w, h);
    }

    private static float[] prep(float[] g, int w, int h) {
        if (force <= 0f) return g;
        int n = g.length;
        int[] hist = new int[256];
        for (int i = 0; i < n; i++) hist[Math.max(0, Math.min(255, (int) g[i]))]++;
        int lo = 0, hi = 255, acc = 0, cut = n / 50;
        while (lo < 254 && (acc += hist[lo]) < cut) lo++;
        acc = 0;
        while (hi > lo + 1 && (acc += hist[hi]) < cut) hi--;
        float span = Math.max(64f, hi - lo);
        float[] bl = AutoTracer.blur(g, w, h);
        float k = 1.2f * force;
        float[] o = new float[n];
        for (int i = 0; i < n; i++) {
            float v = (g[i] - lo) * 255f / span;
            float vb = (bl[i] - lo) * 255f / span;
            v = v + k * (v - vb);
            o[i] = v < 0f ? 0f : (v > 255f ? 255f : v);
        }
        return o;
    }

    static float[] filter(float[] g, int w, int h) {
        int n = g.length;
        float[] o = new float[n];
        int big = Math.max(8, Math.min(w, h) / 12);
        int small = Math.max(3, Math.min(w, h) / 80);
        float[] bg = mode == 4 ? null : box(g, w, h, mode == 2 ? small : big);
        for (int i = 0; i < n; i++) {
            float v;
            if (mode == 1) {
                v = g[i] - bg[i] + 255f;
            } else if (mode == 2) {
                v = 255f - (bg[i] - g[i]) * 3f;
            } else if (mode == 3) {
                v = g[i] < bg[i] * 0.9f - 4f ? 0f : 255f;
            } else {
                float t = g[i] / 255f;
                v = 255f * t * t * t;
            }
            o[i] = v < 0f ? 0f : (v > 255f ? 255f : v);
        }
        return o;
    }

    private static float[] box(float[] g, int w, int h, int r) {
        double[] s = new double[(w + 1) * (h + 1)];
        for (int y = 0; y < h; y++) {
            double row = 0;
            for (int x = 0; x < w; x++) {
                row += g[y * w + x];
                s[(y + 1) * (w + 1) + x + 1] = s[y * (w + 1) + x + 1] + row;
            }
        }
        float[] o = new float[g.length];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - r);
            int y1 = Math.min(h, y + r + 1);
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - r);
                int x1 = Math.min(w, x + r + 1);
                double sum = s[y1 * (w + 1) + x1] - s[y0 * (w + 1) + x1] - s[y1 * (w + 1) + x0] + s[y0 * (w + 1) + x0];
                o[y * w + x] = (float) (sum / ((x1 - x0) * (y1 - y0)));
            }
        }
        return o;
    }
}
