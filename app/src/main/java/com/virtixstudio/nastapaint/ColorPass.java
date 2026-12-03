package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.Arrays;

/** Passe aplats : K couleurs (k-means), peintes en bandes horizontales, grandes surfaces d'abord. */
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
        int[] smp = new int[total / 5 + 1];
        int ns = 0;
        for (int i = 0; i < total; i += 5) {
            if ((px[i] >>> 24) >= 16) {
                smp[ns++] = px[i];
            }
        }
        ArrayList<Part> out = new ArrayList<>();
        if (ns < k) {
            return out;
        }
        float[] cr = new float[k];
        float[] cg = new float[k];
        float[] cb = new float[k];
        float[] dmin = new float[ns];
        Arrays.fill(dmin, Float.MAX_VALUE);
        int pick = ns / 2;
        for (int c = 0; c < k; c++) {
            cr[c] = (smp[pick] >> 16) & 255;
            cg[c] = (smp[pick] >> 8) & 255;
            cb[c] = smp[pick] & 255;
            float best = -1f;
            for (int i = 0; i < ns; i++) {
                float d = dist(smp[i], cr[c], cg[c], cb[c]);
                if (d < dmin[i]) {
                    dmin[i] = d;
                }
                if (dmin[i] > best) {
                    best = dmin[i];
                    pick = i;
                }
            }
        }
        float[] sr = new float[k];
        float[] sg = new float[k];
        float[] sb = new float[k];
        int[] cnt = new int[k];
        for (int it = 0; it < 6; it++) {
            Arrays.fill(sr, 0);
            Arrays.fill(sg, 0);
            Arrays.fill(sb, 0);
            Arrays.fill(cnt, 0);
            for (int i = 0; i < ns; i++) {
                int c = nearest(smp[i], cr, cg, cb, k);
                sr[c] += (smp[i] >> 16) & 255;
                sg[c] += (smp[i] >> 8) & 255;
                sb[c] += smp[i] & 255;
                cnt[c]++;
            }
            for (int c = 0; c < k; c++) {
                if (cnt[c] > 0) {
                    cr[c] = sr[c] / cnt[c];
                    cg[c] = sg[c] / cnt[c];
                    cb[c] = sb[c] / cnt[c];
                }
            }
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
        int rs = Math.max(1, (int) Math.ceil(h / 400f));
        float bw = rs * sy * 1.1f;
        Part[] parts = new Part[k];
        for (int c = 0; c < k; c++) {
            parts[c] = new Part();
            parts[c].pts = new float[256];
            parts[c].width = bw;
            parts[c].color = 0xFF000000 | (Math.round(cr[c]) << 16)
                    | (Math.round(cg[c]) << 8) | Math.round(cb[c]);
        }
        for (int y = 0; y < h; y += rs) {
            int bh = Math.min(rs, h - y);
            int row = Math.min(h - 1, y + bh / 2) * w;
            float cy = (y + bh / 2f) * sy;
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

    private static float dist(int p, float r, float g, float b) {
        float dr = ((p >> 16) & 255) - r;
        float dg = ((p >> 8) & 255) - g;
        float db = (p & 255) - b;
        return 0.30f * dr * dr + 0.59f * dg * dg + 0.11f * db * db;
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
