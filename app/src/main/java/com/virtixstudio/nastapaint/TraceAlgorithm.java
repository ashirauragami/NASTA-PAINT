package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import java.util.ArrayList;

/** Modes du dessin automatique. Un seul point d'entree : run(). */
final class TraceAlgorithm {

    enum Mode { LINES, FILLS, FILLS_LINES, COMPLEX, MANGA, SKETCH, FINISHED, ILLUSTRATION }

    /** Force du dessin auto : 1 (léger) à 10 (très détaillé). */
    static int strength = 5;

    static boolean layered(Mode m) {
        return m.ordinal() >= Mode.COMPLEX.ordinal();
    }

    private TraceAlgorithm() {
    }

    static ArrayList<ColorPass.Part> run(Mode m, Bitmap src, int pw, int ph,
                                         int lineColor, float lineWidth) {
        ArrayList<ColorPass.Part> out = new ArrayList<>();
        if (m == Mode.FILLS || m == Mode.FILLS_LINES) {
            out.addAll(AutoTracer.fills(src, pw, ph, 24));
        }
        int s = Math.max(1, Math.min(10, strength));
        if (m == Mode.FINISHED) {
            out.addAll(tag(AutoTracer.fills(StyleFx.apply(src), pw, ph, 14 + s), "Aplats"));
        }
        if (m == Mode.MANGA || m == Mode.FINISHED) {
            out.addAll(tag(hatch(src, pw, ph, lineColor, lineWidth * 0.5f * StyleFx.lw(m), Math.max(3, Math.round((12 - s) * StyleFx.hs(m))), 14f * s * StyleFx.ht(m)), "Ombres"));
            out.addAll(tag(hatch(src, pw, ph, lineColor, lineWidth * 0.5f * StyleFx.lw(m), Math.max(3, Math.round((10 - s) * StyleFx.hs(m))), 7f * s * StyleFx.ht(m)), "Ombres"));
        }
        if (m == Mode.SKETCH) {
            out.addAll(tag(hatch(src, pw, ph, lineColor, lineWidth * 0.35f, Math.max(4, 14 - s), 5f * s), "Hachures"));
        }
        if (m == Mode.COMPLEX) {
            out.addAll(tag(AutoTracer.fills(src, pw, ph, 24), "Aplats"));
            out.addAll(tag(coarse(src, pw, ph, lineColor, lineWidth * 1.6f), "Contours larges"));
            out.addAll(tag(hatch(src, pw, ph, lineColor, lineWidth * 0.5f, 7, 70f), "Ombres"));
            out.addAll(tag(hatch(src, pw, ph, lineColor, lineWidth * 0.5f, 5, 35f), "Ombres"));
        }
        if (m == Mode.ILLUSTRATION) {
            Bitmap st = IllustrationFx.stylize(src, s);
            out.addAll(tag(AutoTracer.fills(st, pw, ph, 5 + (s + 1) / 2), "Aplats"));
            out.addAll(tag(coarse(st, pw, ph, lineColor, lineWidth * 1.3f), "Encre"));
            out.addAll(tag(hatch(st, pw, ph, lineColor, lineWidth * 0.4f, Math.max(4, 11 - s), 10f * s), "Ombres"));
        }
        return out;
    }

    /** Hachures diagonales la ou le gris est sous le seuil (ombres). */
    private static ArrayList<ColorPass.Part> hatch(Bitmap src, int pw, int ph,
            int color, float width, int step, float thresh) {
        int w = Math.min(src.getWidth(), 400);
        int h = Math.max(1, Math.round(src.getHeight() * (w / (float) src.getWidth())));
        Bitmap s = Bitmap.createScaledBitmap(src, w, h, true);
        int[] px = new int[w * h];
        s.getPixels(px, 0, w, 0, 0, w, h);
        if (s != src) {
            s.recycle();
        }
        float sx = pw / (float) w;
        float sy = ph / (float) h;
        ColorPass.Part p = new ColorPass.Part();
        p.color = color;
        p.width = width;
        p.pts = new float[2048];
        for (int c = 0; c < w + h; c += step) {
            boolean in = false;
            for (int x = Math.max(0, c - h + 1); x < Math.min(w, c + 1); x++) {
                int y = c - x;
                int v = px[y * w + x];
                float g = 0.299f * ((v >> 16) & 255) + 0.587f * ((v >> 8) & 255)
                        + 0.114f * (v & 255);
                boolean dark = g < thresh && (v >>> 24) > 40;
                if (dark) {
                    add(p, x * sx, y * sy);
                    in = true;
                } else if (in) {
                    add(p, Float.NaN, Float.NaN);
                    in = false;
                }
            }
            if (in) {
                add(p, Float.NaN, Float.NaN);
            }
        }
        ArrayList<ColorPass.Part> r = new ArrayList<>();
        if (p.n > 0) {
            r.add(p);
        }
        return r;
    }

    private static void add(ColorPass.Part p, float x, float y) {
        if (p.n + 2 > p.pts.length) {
            p.pts = java.util.Arrays.copyOf(p.pts, p.pts.length * 2);
        }
        p.pts[p.n++] = x;
        p.pts[p.n++] = y;
    }

    /** Grands contours : trace sur une image reduite (300 px). */
    private static ArrayList<ColorPass.Part> coarse(Bitmap src, int pw, int ph,
            int color, float width) {
        int w = Math.min(src.getWidth(), 300);
        int h = Math.max(8, Math.round(src.getHeight() * (w / (float) src.getWidth())));
        Bitmap s = Bitmap.createScaledBitmap(src, w, h, true);
        float[] pts = AutoTracer.trace(s, pw, ph);
        if (s != src) {
            s.recycle();
        }
        ArrayList<ColorPass.Part> r = new ArrayList<>();
        if (pts.length > 0) {
            ColorPass.Part p = new ColorPass.Part();
            p.color = color;
            p.width = width;
            p.pts = pts;
            p.n = pts.length;
            r.add(p);
        }
        return r;
    }

    private static ArrayList<ColorPass.Part> tag(ArrayList<ColorPass.Part> l, String t) {
        for (ColorPass.Part p : l) {
            p.tag = t;
        }
        return l;
    }
}
