package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.Arrays;

/** Passe aplats : jusqu'a K couleurs reelles de l'image, ligne par ligne, grandes surfaces d'abord. */
final class ColorPass {

    static final class Part {
        int color;
        float width;
        float[] pts;
        int n;
        String tag;
    }

    private ColorPass() {
    }

    static ArrayList<Part> run(int[] px, int w, int h, float sx, float sy, int k) {
        int total = w * h;
        k = Math.max(2, Math.min(24, k));
        int[] pal = palette(px, w, h, k);
        k = pal.length;
        ArrayList<Part> out = new ArrayList<>();
        if (k == 0) {
            return out;
        }
        float[] cr = new float[k];
        float[] cg = new float[k];
        float[] cb = new float[k];
        for (int c = 0; c < k; c++) {
            cr[c] = (pal[c] >> 16) & 255;
            cg[c] = (pal[c] >> 8) & 255;
            cb[c] = pal[c] & 255;
        }
        byte[] lab = new byte[total];
        final long[] area = new long[k];
        for (int i = 0; i < total; i++) {
            if ((px[i] >>> 24) < 16) {
                lab[i] = -1;
            } else {
                int c = nearest(px[i], cr, cg, cb, k);
                lab[i] = (byte) c;
                area[c]++;
            }
        }
        float bw = Math.max(1f, sy * 1.2f);
        Part[] parts = new Part[k];
        for (int c = 0; c < k; c++) {
            parts[c] = new Part();
            parts[c].pts = new float[256];
            parts[c].width = bw;
            parts[c].color = pal[c];
        }
        for (int y = 0; y < h; y++) {
            int row = y * w;
            float cy = (y + 0.5f) * sy;
            int x = 0;
            while (x < w) {
                int c = lab[row + x];
                int x0 = x;
                while (x < w && lab[row + x] == c) {
                    x++;
                }
                if (c >= 0) {
                    add(parts[c], x0 * sx, cy);
                    add(parts[c], x * sx, cy);
                    add(parts[c], Float.NaN, Float.NaN);
                }
            }
        }
        Integer[] order = new Integer[k];
        for (int c = 0; c < k; c++) {
            order[c] = c;
        }
        Arrays.sort(order, (p, q) -> Long.compare(area[q], area[p]));
        for (int c : order) {
            if (parts[c].n > 0) {
                out.add(parts[c]);
            }
        }
        return out;
    }

    private static void add(Part p, float x, float y) {
        if (p.n + 2 > p.pts.length) {
            p.pts = Arrays.copyOf(p.pts, p.pts.length * 2);
        }
        p.pts[p.n++] = x;
        p.pts[p.n++] = y;
    }

    /** Couleurs reellement presentes : lues sur les zones unies, jamais moyennees. */
    private static int[] palette(int[] px, int w, int h, int k) {
        int[] smp = new int[w * h];
        int ns = 0;
        for (int pass = 0; pass < 2 && ns == 0; pass++) {
            for (int y = 0; y < h - 1; y++) {
                for (int x = 0; x < w - 1; x++) {
                    int i = y * w + x;
                    int p = px[i];
                    if ((p >>> 24) < 16) {
                        continue;
                    }
                    // passe 0 : on ignore les bords flous
                    if (pass == 1 || (near(p, px[i + 1]) && near(p, px[i + w]))) {
                        smp[ns++] = p | 0xFF000000;
                    }
                }
            }
        }
        Arrays.sort(smp, 0, ns);
        // 32768 cases ; chaque case garde sa couleur exacte la plus frequente
        int[] count = new int[32768];
        int[] bestRun = new int[32768];
        int[] exact = new int[32768];
        for (int i = 0, j; i < ns; i = j) {
            int p = smp[i];
            for (j = i + 1; j < ns && smp[j] == p; j++) {
            }
            int bin = ((p >> 9) & 0x7C00) | ((p >> 6) & 0x3E0) | ((p >> 3) & 31);
            count[bin] += j - i;
            if (j - i > bestRun[bin]) {
                bestRun[bin] = j - i;
                exact[bin] = p;
            }
        }
        int minCount = Math.max(1, ns / (AutoTracer.detail == 2 ? 20000 : 5000));
        float[] d = new float[32768];
        Arrays.fill(d, Float.MAX_VALUE);
        int[] pal = new int[k];
        int n = 0;
        while (n < k) {
            int pick = -1;
            float best = 0;
            for (int b = 0; b < 32768; b++) {
                // d < 150 : teinte quasi identique a une couleur deja prise
                if (count[b] < minCount || d[b] < 150f) {
                    continue;
                }
                float score = count[b] * Math.min(d[b], 3000f);
                if (score > best) {
                    best = score;
                    pick = b;
                }
            }
            if (pick < 0) {
                break;
            }
            int c = exact[pick];
            pal[n++] = c;
            for (int b = 0; b < 32768; b++) {
                if (count[b] >= minCount) {
                    d[b] = Math.min(d[b], dist(exact[b], (c >> 16) & 255, (c >> 8) & 255, c & 255));
                }
            }
        }
        return Arrays.copyOf(pal, n);
    }

    private static boolean near(int a, int b) {
        return dist(a, (b >> 16) & 255, (b >> 8) & 255, b & 255) < 100f;
    }

    private static float dist(int p, float r, float g, float b) {
        float dr = ((p >> 16) & 255) - r;
        float dg = ((p >> 8) & 255) - g;
        float db = (p & 255) - b;
        return 0.30f * dr * dr + 0.50f * dg * dg + 0.20f * db * db;
    }

    private static int nearest(int p, float[] cr, float[] cg, float[] cb, int k) {
        int best = 0;
        float bd = Float.MAX_VALUE;
        for (int c = 0; c < k; c++) {
            float d = dist(p, cr[c], cg[c], cb[c]);
            if (d < bd) {
                bd = d;
                best = c;
            }
        }
        return best;
    }
}
