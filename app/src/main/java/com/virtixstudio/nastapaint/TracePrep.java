package com.virtixstudio.nastapaint;

/** Prétraitement du tracé : étire le contraste et accentue les contours (images floues). */
class TracePrep {
    /** 0 = désactivé, 1 = normal, 2 = fort. */
    static float force = 1f;

    static float[] run(float[] g, int w, int h) {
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
}
