package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.Arrays;

/** Style du trait du dessin automatique : un trait, deux passes ou double trait. */
final class TraceStyle {
    /** 0 = un trait, 1 = deux passes (esquisse + encrage), 2 = double trait. */
    static int style = 0;

    private TraceStyle() {
    }

    static ArrayList<ColorPass.Part> build(float[] pts, int color, float width, boolean layered) {
        ArrayList<float[]> chains = split(pts);
        ArrayList<ColorPass.Part> out = new ArrayList<>();
        if (chains.isEmpty()) {
            return out;
        }
        String tag = layered ? "Contours" : null;
        if (style == 1) {
            out.add(part(chains, chains.size(), color, Math.max(1f, width * 0.45f), "Esquisse"));
            int keep = Math.max(1, (chains.size() * 2) / 5);
            out.add(part(chains, keep, color, width, "Encrage"));
        } else {
            out.add(part(chains, chains.size(), color, width, tag));
            if (style == 2) {
                ArrayList<float[]> off = new ArrayList<>();
                float d = width + 1.5f;
                for (float[] c : chains) {
                    off.add(offset(c, d));
                }
                out.add(part(off, off.size(), color, Math.max(1f, width * 0.45f), tag));
            }
        }
        return out;
    }

    private static ArrayList<float[]> split(float[] pts) {
        ArrayList<float[]> r = new ArrayList<>();
        int s = 0;
        for (int i = 0; i + 1 < pts.length; i += 2) {
            if (Float.isNaN(pts[i])) {
                if (i - s >= 4) {
                    r.add(Arrays.copyOfRange(pts, s, i));
                }
                s = i + 2;
            }
        }
        if (pts.length - s >= 4) {
            r.add(Arrays.copyOfRange(pts, s, pts.length));
        }
        return r;
    }

    private static float[] offset(float[] c, float d) {
        int n = c.length / 2;
        float[] o = new float[c.length];
        for (int k = 0; k < n; k++) {
            int a = Math.max(0, k - 1);
            int b = Math.min(n - 1, k + 1);
            float tx = c[2 * b] - c[2 * a];
            float ty = c[2 * b + 1] - c[2 * a + 1];
            float l = (float) Math.sqrt(tx * tx + ty * ty);
            if (l < 1e-4f) {
                o[2 * k] = c[2 * k];
                o[2 * k + 1] = c[2 * k + 1];
            } else {
                o[2 * k] = c[2 * k] - ty / l * d;
                o[2 * k + 1] = c[2 * k + 1] + tx / l * d;
            }
        }
        return o;
    }

    private static ColorPass.Part part(ArrayList<float[]> chains, int count, int color,
                                       float width, String tag) {
        int total = 0;
        for (int i = 0; i < count; i++) {
            total += chains.get(i).length + 2;
        }
        float[] all = new float[total];
        int k = 0;
        for (int i = 0; i < count; i++) {
            float[] c = chains.get(i);
            System.arraycopy(c, 0, all, k, c.length);
            k += c.length;
            all[k++] = Float.NaN;
            all[k++] = Float.NaN;
        }
        ColorPass.Part p = new ColorPass.Part();
        p.color = color;
        p.width = width;
        p.tag = tag;
        p.pts = all;
        p.n = all.length;
        return p;
    }
}
