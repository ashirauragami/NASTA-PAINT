package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;

/**
 * Tracé automatique de précision : flou gaussien, gradient de Sobel, suppression des
 * non-maxima avec position au sous-pixel, hystérésis, réparation des petits trous,
 * chaînage directionnel, lissage, simplification (Douglas-Peucker) puis courbes
 * Catmull-Rom. Les lignes les plus longues et les plus contrastées sortent en premier.
 * Résultat : x,y,x,y... en coordonnées de la page ; chaque ligne finit par (NaN, NaN).
 */
final class AutoTracer {

    /** Précision : 0 = normale, 1 = fine, 2 = ultra (très petits traits). */
    static int detail = 0;
    private static final int MAX_SIDE = 800;
    private static final int FILL_SIDE = 1600;
    private static final int MIN_LEN = 10;
    private static final float SIMPLIFY = 0.7f;
    private static final int BRIDGE_R = 6;

    private static final int[] DX = {1, 0, -1, 0, 1, -1, -1, 1};
    private static final int[] DY = {0, 1, 0, -1, 1, 1, -1, -1};

    private AutoTracer() {
    }

    static float[] trace(Bitmap src, int pageW, int pageH) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float s = Math.min(1f, (detail == 2 ? 2000 : detail == 1 ? 1100 : MAX_SIDE) / (float) Math.max(sw, sh));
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

    static java.util.ArrayList<ColorPass.Part> fills(Bitmap src, int pageW, int pageH, int k) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float s = Math.min(1f, (detail == 2 ? 2400 : FILL_SIDE) / (float) Math.max(sw, sh));
        int w = Math.max(8, Math.round(sw * s));
        int h = Math.max(8, Math.round(sh * s));
        Bitmap small = (w == sw && h == sh) ? src : Bitmap.createScaledBitmap(src, w, h, true);
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        if (small != src) {
            small.recycle();
        }
        return ColorPass.run(px, w, h, pageW / (float) w, pageH / (float) h, k);
    }

    static float[] trace(int[] argb, int w, int h, float scaleX, float scaleY) {
        int total = w * h;

        // 1. Niveaux de gris (transparence posée sur du blanc)
        float[] gray = new float[total];
        for (int i = 0; i < total; i++) {
            int p = argb[i];
            float a = (p >>> 24) / 255f;
            float lum = 0.299f * ((p >> 16) & 255) + 0.587f * ((p >> 8) & 255)
                    + 0.114f * (p & 255);
            gray[i] = lum * a + 255f * (1f - a);
        }

        gray = TracePrep.run(gray, w, h);
        // 2. Flou gaussien 5x5 (séparable)
        float[] b = blur(gray, w, h);

        // 3. Sobel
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

        // 4. Suppression des non-maxima (contours d'un pixel d'épaisseur)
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
                if (m > mag[n1] && m >= mag[n2]) {
                    nms[i] = m;
                    survivors++;
                }
            }
        }
        if (survivors == 0) {
            return new float[0];
        }

        // 5. Seuils automatiques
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
        float hi = Math.max(detail == 2 ? 32f : detail == 1 ? 60f : 90f, Math.min(p90, 0.5f * maxMag));
        float lo = Math.max(detail == 2 ? 11f : detail == 1 ? 22f : 35f, hi * 0.4f);

        // 6. Hystérésis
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

        // 7. Réparation des petits trous entre deux bouts de ligne
        bridge(edge, w, h);

        // 8. Chaînage, positions au sous-pixel, lissage, simplification
        boolean[] used = new boolean[total];
        ArrayList<Chain> chains = new ArrayList<>();
        IntBuf fwd = new IntBuf();
        IntBuf back = new IntBuf();
        float[] off = new float[2];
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
            if (len < (detail == 2 ? 2 : detail == 1 ? 6 : MIN_LEN)) {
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

            float[] pts = new float[2 * len];
            float sum = 0f;
            int cnt = 0;
            for (int j = 0; j < len; j++) {
                int idx = chain[j];
                float ox = 0f;
                float oy = 0f;
                if (nms[idx] > 0f) {
                    refine(idx, w, mag, gxs, gys, off);
                    ox = off[0];
                    oy = off[1];
                    sum += nms[idx];
                    cnt++;
                }
                pts[2 * j] = idx % w + 0.5f + ox;
                pts[2 * j + 1] = idx / w + 0.5f + oy;
            }
            float strength = cnt > 0 ? sum / cnt : 0f;
            if (strength < hi && len < (detail == 2 ? 3 : detail == 1 ? 12 : 20)) {
                continue;
            }

            boolean closed = false;
            if (len >= 16) {
                float ddx = pts[0] - pts[2 * len - 2];
                float ddy = pts[1] - pts[2 * len - 1];
                closed = ddx * ddx + ddy * ddy <= 6.25f;
            }
            smooth121(pts, len);
            if (closed) {
                pts[2 * len - 2] = pts[0];
                pts[2 * len - 1] = pts[1];
            }

            int[] keep = simplify(pts, len, SIMPLIFY);
            if (keep.length < 2) {
                continue;
            }
            Chain ch = new Chain();
            ch.n = keep.length;
            ch.p = new float[2 * keep.length];
            for (int j = 0; j < keep.length; j++) {
                ch.p[2 * j] = pts[2 * keep[j]];
                ch.p[2 * j + 1] = pts[2 * keep[j] + 1];
            }
            ch.score = len * strength;
            chains.add(ch);
        }

        // 9. Les lignes principales d'abord
        Collections.sort(chains, new Comparator<Chain>() {
            @Override
            public int compare(Chain a, Chain bb) {
                return Float.compare(bb.score, a.score);
            }
        });

        FloatBuf out = new FloatBuf();
        for (Chain ch : chains) {
            emitSpline(ch.p, ch.n, out, scaleX, scaleY);
            out.add(Float.NaN, Float.NaN);
        }
        return out.toArray();
    }

    static float[] blur(float[] src, int w, int h) {
        float[] tmp = new float[src.length];
        float[] dst = new float[src.length];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int xm2 = Math.max(0, x - 2);
                int xm1 = Math.max(0, x - 1);
                int xp1 = Math.min(w - 1, x + 1);
                int xp2 = Math.min(w - 1, x + 2);
                tmp[row + x] = (src[row + xm2] + 4f * src[row + xm1] + 6f * src[row + x]
                        + 4f * src[row + xp1] + src[row + xp2]) / 16f;
            }
        }
        for (int y = 0; y < h; y++) {
            int r2 = Math.max(0, y - 2) * w;
            int r1 = Math.max(0, y - 1) * w;
            int r0 = y * w;
            int q1 = Math.min(h - 1, y + 1) * w;
            int q2 = Math.min(h - 1, y + 2) * w;
            for (int x = 0; x < w; x++) {
                dst[r0 + x] = (tmp[r2 + x] + 4f * tmp[r1 + x] + 6f * tmp[r0 + x]
                        + 4f * tmp[q1 + x] + tmp[q2 + x]) / 16f;
            }
        }
        return dst;
    }

    /** Position exacte du contour : sommet de la parabole le long du gradient. */
    private static void refine(int i, int w, float[] mag, float[] gxs, float[] gys,
                               float[] out) {
        float gx = gxs[i];
        float gy = gys[i];
        float ax = Math.abs(gx);
        float ay = Math.abs(gy);
        int sx;
        int sy;
        if (ay <= 0.4142f * ax) {
            sx = 1;
            sy = 0;
        } else if (ax <= 0.4142f * ay) {
            sx = 0;
            sy = 1;
        } else if ((gx > 0f) == (gy > 0f)) {
            sx = 1;
            sy = 1;
        } else {
            sx = 1;
            sy = -1;
        }
        int step = sy * w + sx;
        float m1 = mag[i - step];
        float m0 = mag[i];
        float m2 = mag[i + step];
        float den = m1 - 2f * m0 + m2;
        float t = 0f;
        if (den < -1e-6f) {
            t = 0.5f * (m1 - m2) / den;
            if (t > 0.5f) {
                t = 0.5f;
            } else if (t < -0.5f) {
                t = -0.5f;
            }
        }
        out[0] = t * sx;
        out[1] = t * sy;
    }

    /** Relie les bouts de ligne qui se font face à moins de BRIDGE_R pixels. */
    private static void bridge(boolean[] edge, int w, int h) {
        int total = w * h;
        int[] ends = new int[256];
        int ne = 0;
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                if (!edge[i]) {
                    continue;
                }
                int cnt = 0;
                for (int d = 0; d < 8; d++) {
                    if (edge[i + DY[d] * w + DX[d]]) {
                        cnt++;
                    }
                }
                if (cnt == 1) {
                    if (ne == ends.length) {
                        ends = Arrays.copyOf(ends, ne * 2);
                    }
                    ends[ne++] = i;
                }
            }
        }
        int[] mark = new int[total];
        int stamp = 0;
        int[] q = new int[512];
        int[] qd = new int[512];
        for (int n = 0; n < ne; n++) {
            int e = ends[n];
            stamp++;
            int qh = 0;
            int qt = 0;
            q[qt] = e;
            qd[qt] = 0;
            qt++;
            mark[e] = stamp;
            int far = e;
            while (qh < qt) {
                int cur = q[qh];
                int cd = qd[qh];
                qh++;
                far = cur;
                if (cd >= 8) {
                    continue;
                }
                int cx = cur % w;
                int cy = cur / w;
                for (int d = 0; d < 8; d++) {
                    int nx = cx + DX[d];
                    int ny = cy + DY[d];
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) {
                        continue;
                    }
                    int j = ny * w + nx;
                    if (edge[j] && mark[j] != stamp) {
                        mark[j] = stamp;
                        if (qt < q.length) {
                            q[qt] = j;
                            qd[qt] = cd + 1;
                            qt++;
                        }
                    }
                }
            }
            int ex = e % w;
            int ey = e / w;
            float vx = ex - far % w;
            float vy = ey - far / w;
            float vl = (float) Math.sqrt(vx * vx + vy * vy);
            if (vl < 1f) {
                continue;
            }
            int best = -1;
            float bd = 1e9f;
            int y0 = Math.max(1, ey - BRIDGE_R);
            int y1 = Math.min(h - 2, ey + BRIDGE_R);
            int x0 = Math.max(1, ex - BRIDGE_R);
            int x1 = Math.min(w - 2, ex + BRIDGE_R);
            for (int yy = y0; yy <= y1; yy++) {
                for (int xx = x0; xx <= x1; xx++) {
                    int j = yy * w + xx;
                    if (!edge[j] || mark[j] == stamp) {
                        continue;
                    }
                    float cx2 = xx - ex;
                    float cy2 = yy - ey;
                    float d2 = cx2 * cx2 + cy2 * cy2;
                    if (d2 > BRIDGE_R * BRIDGE_R) {
                        continue;
                    }
                    float dist = (float) Math.sqrt(d2);
                    if ((vx * cx2 + vy * cy2) / (vl * dist) < 0.5f) {
                        continue;
                    }
                    if (dist < bd) {
                        bd = dist;
                        best = j;
                    }
                }
            }
            if (best >= 0) {
                int xa = ex;
                int ya = ey;
                int xb = best % w;
                int yb = best / w;
                int adx = Math.abs(xb - xa);
                int ady = -Math.abs(yb - ya);
                int stx = xa < xb ? 1 : -1;
                int sty = ya < yb ? 1 : -1;
                int err = adx + ady;
                while (true) {
                    edge[ya * w + xa] = true;
                    if (xa == xb && ya == yb) {
                        break;
                    }
                    int e2 = 2 * err;
                    if (e2 >= ady) {
                        err += ady;
                        xa += stx;
                    }
                    if (e2 <= adx) {
                        err += adx;
                        ya += sty;
                    }
                }
            }
        }
    }

    /** Suit les pixels de contour voisins en gardant le cap (le plus droit d'abord). */
    private static void walk(int from, boolean[] edge, boolean[] used, int w, int h,
                             IntBuf out) {
        int cur = from;
        int pdx = 0;
        int pdy = 0;
        while (true) {
            int x = cur % w;
            int y = cur / w;
            int next = -1;
            float best = -9f;
            int bdx = 0;
            int bdy = 0;
            for (int d = 0; d < 8; d++) {
                int nx = x + DX[d];
                int ny = y + DY[d];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) {
                    continue;
                }
                int j = ny * w + nx;
                if (edge[j] && !used[j]) {
                    float sc = (pdx * DX[d] + pdy * DY[d]) / (d < 4 ? 1f : 1.4142f);
                    if (sc > best) {
                        best = sc;
                        next = j;
                        bdx = DX[d];
                        bdy = DY[d];
                    }
                }
            }
            if (next < 0) {
                return;
            }
            used[next] = true;
            out.add(next);
            pdx = bdx;
            pdy = bdy;
            cur = next;
        }
    }

    /** Lissage léger [1 2 1] des coordonnées (extrémités fixes). */
    private static void smooth121(float[] p, int n) {
        if (n < 3) {
            return;
        }
        float px = p[0];
        float py = p[1];
        for (int i = 1; i < n - 1; i++) {
            float cx = p[2 * i];
            float cy = p[2 * i + 1];
            p[2 * i] = (px + 2f * cx + p[2 * i + 2]) / 4f;
            p[2 * i + 1] = (py + 2f * cy + p[2 * i + 3]) / 4f;
            px = cx;
            py = cy;
        }
    }

    /** Douglas-Peucker (sans récursion) : indices des points conservés, dans l'ordre. */
    private static int[] simplify(float[] p, int n, float eps) {
        boolean[] keep = new boolean[n];
        keep[0] = true;
        keep[n - 1] = true;
        int[] st = new int[64];
        int sp = 0;
        st[sp++] = 0;
        st[sp++] = n - 1;
        float eps2 = eps * eps;
        while (sp > 0) {
            int b = st[--sp];
            int a = st[--sp];
            if (b - a < 2) {
                continue;
            }
            float ax = p[2 * a];
            float ay = p[2 * a + 1];
            float dxl = p[2 * b] - ax;
            float dyl = p[2 * b + 1] - ay;
            float len2 = dxl * dxl + dyl * dyl;
            float maxd = -1f;
            int mi = -1;
            for (int i = a + 1; i < b; i++) {
                float qx = p[2 * i] - ax;
                float qy = p[2 * i + 1] - ay;
                float d2;
                if (len2 < 1e-6f) {
                    d2 = qx * qx + qy * qy;
                } else {
                    float t = (qx * dxl + qy * dyl) / len2;
                    t = Math.max(0f, Math.min(1f, t));
                    float rx = qx - t * dxl;
                    float ry = qy - t * dyl;
                    d2 = rx * rx + ry * ry;
                }
                if (d2 > maxd) {
                    maxd = d2;
                    mi = i;
                }
            }
            if (mi >= 0 && maxd > eps2) {
                keep[mi] = true;
                if (sp + 4 > st.length) {
                    st = Arrays.copyOf(st, st.length * 2);
                }
                st[sp++] = a;
                st[sp++] = mi;
                st[sp++] = mi;
                st[sp++] = b;
            }
        }
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                count++;
            }
        }
        int[] res = new int[count];
        int k = 0;
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                res[k++] = i;
            }
        }
        return res;
    }

    /** Courbe Catmull-Rom passant par les points, un échantillon tous les ~2 pixels. */
    private static void emitSpline(float[] p, int m, FloatBuf out, float sx, float sy) {
        for (int i = 0; i < m - 1; i++) {
            int i0 = Math.max(i - 1, 0);
            int i3 = Math.min(i + 2, m - 1);
            float x0 = p[2 * i0];
            float y0 = p[2 * i0 + 1];
            float x1 = p[2 * i];
            float y1 = p[2 * i + 1];
            float x2 = p[2 * i + 2];
            float y2 = p[2 * i + 3];
            float x3 = p[2 * i3];
            float y3 = p[2 * i3 + 1];
            float segLen = (float) Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1));
            int steps = Math.max(1, (int) Math.ceil(segLen / 2f));
            for (int s = 0; s < steps; s++) {
                float t = s / (float) steps;
                float t2 = t * t;
                float t3 = t2 * t;
                float x = 0.5f * ((2f * x1) + (-x0 + x2) * t
                        + (2f * x0 - 5f * x1 + 4f * x2 - x3) * t2
                        + (-x0 + 3f * x1 - 3f * x2 + x3) * t3);
                float y = 0.5f * ((2f * y1) + (-y0 + y2) * t
                        + (2f * y0 - 5f * y1 + 4f * y2 - y3) * t2
                        + (-y0 + 3f * y1 - 3f * y2 + y3) * t3);
                out.add(x * sx, y * sy);
            }
        }
        out.add(p[2 * (m - 1)] * sx, p[2 * (m - 1) + 1] * sy);
    }

    private static final class Chain {
        float[] p;
        int n;
        float score;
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

        float[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }
}
