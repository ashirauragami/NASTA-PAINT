package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;

import java.util.Arrays;

/**
 * Tracé automatique : détecte les contours d'une image (flou léger, Sobel, suppression des
 * non-maxima, seuillage par hystérésis) puis les convertit en lignes continues.
 * Le résultat est un tableau x,y,x,y... en coordonnées de la page ; chaque ligne est suivie
 * d'un couple (NaN, NaN) qui marque la fin du tracé.
 */
final class AutoTracer {

    private static final int MAX_SIDE = 520;
    private static final int MIN_CHAIN = 12;

    private static final int[] DX = {1, 0, -1, 0, 1, -1, -1, 1};
    private static final int[] DY = {0, 1, 0, -1, 1, 1, -1, -1};

    private AutoTracer() {
    }

    static float[] trace(Bitmap src, int pageW, int pageH) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float s = Math.min(1f, MAX_SIDE / (float) Math.max(sw, sh));
        int w = Math.max(8, Math.round(sw * s));
        int h = Math.max(8, Math.round(sh * s));
        Bitmap small = (w == sw && h == sh) ? src : Bitmap.createScaledBitmap(src, w, h, true);
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        if (small != src) {
            small.recycle();
        }
        return trace(px, w, h, pageW / (float) w, pageH / (float) h);
    }

    static float[] trace(int[] argb, int w, int h, float scaleX, float scaleY) {
        int total = w * h;

        // 1. Niveaux de gris (transparence posée sur du blanc)
        float[] gray = new float[total];
        for (int i = 0; i < total; i++) {
            int p = argb[i];
            float a = (p >>> 24) / 255f;
            float lum = 0.299f * ((p >> 16) & 255) + 0.587f * ((p >> 8) & 255) + 0.114f * (p & 255);
            gray[i] = lum * a + 255f * (1f - a);
        }

        // 2. Flou léger 3x3
        float[] b = new float[total];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - 1) * w;
            int y1 = y * w;
            int y2 = Math.min(h - 1, y + 1) * w;
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - 1);
                int x2 = Math.min(w - 1, x + 1);
                b[y1 + x] = (gray[y0 + x0] + 2f * gray[y0 + x] + gray[y0 + x2]
                        + 2f * gray[y1 + x0] + 4f * gray[y1 + x] + 2f * gray[y1 + x2]
                        + gray[y2 + x0] + 2f * gray[y2 + x] + gray[y2 + x2]) / 16f;
            }
        }

        // 3. Sobel + suppression des non-maxima
        float[] mag = new float[total];
        float[] gxs = new float[total];
        float[] gys = new float[total];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                float gx = (b[i - w + 1] + 2f * b[i + 1] + b[i + w + 1])
                        - (b[i - w - 1] + 2f * b[i - 1] + b[i + w - 1]);
                float gy = (b[i + w - 1] + 2f * b[i + w] + b[i + w + 1])
                        - (b[i - w - 1] + 2f * b[i - w] + b[i - w + 1]);
                gxs[i] = gx;
                gys[i] = gy;
                mag[i] = (float) Math.sqrt(gx * gx + gy * gy);
            }
        }
        float[] nms = new float[total];
        int survivors = 0;
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                float m = mag[i];
                if (m <= 0f) {
                    continue;
                }
                float ax = Math.abs(gxs[i]);
                float ay = Math.abs(gys[i]);
                int n1;
                int n2;
                if (ay <= 0.4142f * ax) {
                    n1 = i - 1;
                    n2 = i + 1;
                } else if (ax <= 0.4142f * ay) {
                    n1 = i - w;
                    n2 = i + w;
                } else if ((gxs[i] > 0f) == (gys[i] > 0f)) {
                    n1 = i - w - 1;
                    n2 = i + w + 1;
                } else {
                    n1 = i - w + 1;
                    n2 = i + w - 1;
                }
                if (m >= mag[n1] && m >= mag[n2]) {
                    nms[i] = m;
                    survivors++;
                }
            }
        }
        if (survivors == 0) {
            return new float[0];
        }

        // 4. Seuils automatiques
        float[] vals = new float[survivors];
        int c = 0;
        for (int i = 0; i < total; i++) {
            if (nms[i] > 0f) {
                vals[c++] = nms[i];
            }
        }
        Arrays.sort(vals);
        float p90 = vals[Math.min(vals.length - 1, (int) (vals.length * 0.90f))];
        float maxMag = vals[vals.length - 1];
        float hi = Math.max(150f, Math.min(p90, 0.5f * maxMag));
        float lo = Math.max(60f, hi * 0.4f);

        // 5. Hystérésis : on garde les contours forts et ce qui s'y rattache
        boolean[] edge = new boolean[total];
        int[] stack = new int[1024];
        int sp = 0;
        for (int i = 0; i < total; i++) {
            if (nms[i] >= hi) {
                edge[i] = true;
                if (sp == stack.length) {
                    stack = Arrays.copyOf(stack, sp * 2);
                }
                stack[sp++] = i;
            }
        }
        while (sp > 0) {
            int i = stack[--sp];
            int x = i % w;
            int y = i / w;
            for (int d = 0; d < 8; d++) {
                int nx = x + DX[d];
                int ny = y + DY[d];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) {
                    continue;
                }
                int j = ny * w + nx;
                if (!edge[j] && nms[j] >= lo) {
                    edge[j] = true;
                    if (sp == stack.length) {
                        stack = Arrays.copyOf(stack, sp * 2);
                    }
                    stack[sp++] = j;
                }
            }
        }

        // 6. Lignes continues, du haut vers le bas
        boolean[] used = new boolean[total];
        FloatBuf out = new FloatBuf();
        IntBuf fwd = new IntBuf();
        IntBuf back = new IntBuf();
        for (int i = 0; i < total; i++) {
            if (!edge[i] || used[i]) {
                continue;
            }
            used[i] = true;
            fwd.clear();
            back.clear();
            fwd.add(i);
            walk(i, edge, used, w, h, fwd);
            walk(i, edge, used, w, h, back);
            int len = fwd.size + back.size;
            if (len < MIN_CHAIN) {
                continue;
            }

            int[] chain = new int[len];
            int k = 0;
            for (int j = back.size - 1; j >= 0; j--) {
                chain[k++] = back.data[j];
            }
            for (int j = 0; j < fwd.size; j++) {
                chain[k++] = fwd.data[j];
            }

            // Simplification : un point tous les ~2 pixels
            int last = chain[0];
            out.add((last % w + 0.5f) * scaleX, (last / w + 0.5f) * scaleY);
            int kept = 1;
            for (int j = 1; j < len; j++) {
                int p = chain[j];
                int ddx = p % w - last % w;
                int ddy = p / w - last / w;
                if (ddx * ddx + ddy * ddy >= 4 || j == len - 1) {
                    out.add((p % w + 0.5f) * scaleX, (p / w + 0.5f) * scaleY);
                    last = p;
                    kept++;
                }
            }
            if (kept < 2) {
                out.removeLast();
                continue;
            }
            out.add(Float.NaN, Float.NaN);
        }
        return out.toArray();
    }

    /** Suit les pixels de contour voisins non utilisés à partir de 'from'. */
    private static void walk(int from, boolean[] edge, boolean[] used, int w, int h, IntBuf out) {
        int cur = from;
        while (true) {
            int x = cur % w;
            int y = cur / w;
            int next = -1;
            for (int d = 0; d < 8; d++) {
                int nx = x + DX[d];
                int ny = y + DY[d];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) {
                    continue;
                }
                int j = ny * w + nx;
                if (edge[j] && !used[j]) {
                    next = j;
                    break;
                }
            }
            if (next < 0) {
                return;
            }
            used[next] = true;
            out.add(next);
            cur = next;
        }
    }

    private static final class IntBuf {
        int[] data = new int[256];
        int size;

        void add(int v) {
            if (size == data.length) {
                data = Arrays.copyOf(data, size * 2);
            }
            data[size++] = v;
        }

        void clear() {
            size = 0;
        }
    }

    private static final class FloatBuf {
        float[] data = new float[1024];
        int size;

        void add(float x, float y) {
            if (size + 2 > data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = x;
            data[size++] = y;
        }

        void removeLast() {
            // Retire la dernière ligne commencée (jusqu'au dernier séparateur).
            while (size >= 2 && !Float.isNaN(data[size - 2])) {
                size -= 2;
            }
        }

        float[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }
}
