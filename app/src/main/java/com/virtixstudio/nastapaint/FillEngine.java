package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Remplissage précis : la zone est calculée une seule fois puis stockée (alpha compressé). */
final class FillEngine {

    private static final int HEADER = 20;

    private FillEngine() {
    }

    private static int dist(int p, int ta, int tr, int tg, int tb) {
        int a = p >>> 24;
        int r = ((p >> 16) & 255) * a / 255;
        int g = ((p >> 8) & 255) * a / 255;
        int b = (p & 255) * a / 255;
        int d = Math.abs(a - ta);
        int t = Math.abs(r - tr);
        if (t > d) {
            d = t;
        }
        t = Math.abs(g - tg);
        if (t > d) {
            d = t;
        }
        t = Math.abs(b - tb);
        if (t > d) {
            d = t;
        }
        return d;
    }

    private static boolean similar(byte[] blocked, int[] ref, int i,
                                   int ta, int tr, int tg, int tb, int tol) {
        if (blocked != null) {
            return blocked[i] == 0;
        }
        return dist(ref[i], ta, tr, tg, tb) <= tol;
    }

    private static byte[] dilate(byte[] src, int w, int h, int r) {
        byte[] tmp = new byte[w * h];
        int[] cs = new int[Math.max(w, h) + 1];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            cs[0] = 0;
            for (int x = 0; x < w; x++) {
                cs[x + 1] = cs[x] + src[row + x];
            }
            for (int x = 0; x < w; x++) {
                int a = Math.max(0, x - r);
                int b = Math.min(w, x + r + 1);
                tmp[row + x] = (byte) (cs[b] - cs[a] > 0 ? 1 : 0);
            }
        }
        byte[] out = new byte[w * h];
        for (int x = 0; x < w; x++) {
            cs[0] = 0;
            for (int y = 0; y < h; y++) {
                cs[y + 1] = cs[y] + tmp[y * w + x];
            }
            for (int y = 0; y < h; y++) {
                int a = Math.max(0, y - r);
                int b = Math.min(h, y + r + 1);
                out[y * w + x] = (byte) (cs[b] - cs[a] > 0 ? 1 : 0);
            }
        }
        return out;
    }

    /**
     * Calcule la zone à remplir.
     * ref = pixels lus pour trouver la zone, target = pixels du calque qui reçoit la couleur.
     * Retourne les données compressées, ou null s'il n'y a rien à remplir.
     */
    static byte[] compute(int[] ref, int[] target, int w, int h, int sx, int sy,
                          int tolIn, int expandIn, int gapIn) {
        if (ref == null || target == null || sx < 0 || sy < 0 || sx >= w || sy >= h) {
            return null;
        }
        final int tol = Math.max(0, Math.min(254, tolIn));
        final int expand = Math.max(0, Math.min(8, expandIn));
        final int gap = Math.max(0, Math.min(8, gapIn));
        final int n = w * h;
        final int seed = sy * w + sx;
        final int sp = ref[seed];
        final int ta = sp >>> 24;
        final int tr = ((sp >> 16) & 255) * ta / 255;
        final int tg = ((sp >> 8) & 255) * ta / 255;
        final int tb = (sp & 255) * ta / 255;

        // Barrière : traits épaissis pour fermer les petits trous
        byte[] blocked = null;
        if (gap > 0) {
            byte[] bar = new byte[n];
            for (int i = 0; i < n; i++) {
                if (dist(ref[i], ta, tr, tg, tb) > tol) {
                    bar[i] = 1;
                }
            }
            blocked = dilate(bar, w, h, gap);
            if (blocked[seed] != 0) {
                blocked = null;
            }
        }

        // Remplissage par lignes (sans récursion)
        byte[] mask = new byte[n];
        int[] stack = new int[1024];
        int top = 0;
        stack[top++] = seed;
        int minX = sx;
        int maxX = sx;
        int minY = sy;
        int maxY = sy;
        while (top > 0) {
            int idx = stack[--top];
            if (mask[idx] != 0 || !similar(blocked, ref, idx, ta, tr, tg, tb, tol)) {
                continue;
            }
            int y = idx / w;
            int row = y * w;
            int xl = idx - row;
            int xr = xl;
            while (xl > 0 && mask[row + xl - 1] == 0
                    && similar(blocked, ref, row + xl - 1, ta, tr, tg, tb, tol)) {
                xl--;
            }
            while (xr < w - 1 && mask[row + xr + 1] == 0
                    && similar(blocked, ref, row + xr + 1, ta, tr, tg, tb, tol)) {
                xr++;
            }
            for (int x = xl; x <= xr; x++) {
                mask[row + x] = 1;
            }
            if (xl < minX) {
                minX = xl;
            }
            if (xr > maxX) {
                maxX = xr;
            }
            if (y < minY) {
                minY = y;
            }
            if (y > maxY) {
                maxY = y;
            }
            for (int dy = -1; dy <= 1; dy += 2) {
                int yy = y + dy;
                if (yy < 0 || yy >= h) {
                    continue;
                }
                int r2 = yy * w;
                boolean inRun = false;
                for (int x = xl; x <= xr; x++) {
                    int j = r2 + x;
                    boolean can = mask[j] == 0
                            && similar(blocked, ref, j, ta, tr, tg, tb, tol);
                    if (can && !inRun) {
                        if (top == stack.length) {
                            stack = Arrays.copyOf(stack, top * 2);
                        }
                        stack[top++] = j;
                        inRun = true;
                    } else if (!can) {
                        inRun = false;
                    }
                }
            }
        }

        // Après fermeture des trous : on rend à la zone la marge qui avait été retirée
        if (blocked != null) {
            for (int round = 0; round < gap; round++) {
                int x0 = Math.max(0, minX - 1);
                int x1 = Math.min(w - 1, maxX + 1);
                int y0 = Math.max(0, minY - 1);
                int y1 = Math.min(h - 1, maxY + 1);
                int[] add = new int[1024];
                int cnt = 0;
                for (int y = y0; y <= y1; y++) {
                    int row = y * w;
                    for (int x = x0; x <= x1; x++) {
                        int i = row + x;
                        if (mask[i] != 0 || dist(ref[i], ta, tr, tg, tb) > tol) {
                            continue;
                        }
                        boolean nb = (x > 0 && mask[i - 1] != 0)
                                || (x < w - 1 && mask[i + 1] != 0)
                                || (y > 0 && mask[i - w] != 0)
                                || (y < h - 1 && mask[i + w] != 0);
                        if (nb) {
                            if (cnt == add.length) {
                                add = Arrays.copyOf(add, cnt * 2);
                            }
                            add[cnt++] = i;
                        }
                    }
                }
                for (int k = 0; k < cnt; k++) {
                    int i = add[k];
                    mask[i] = 1;
                    int x = i % w;
                    int y = i / w;
                    if (x < minX) {
                        minX = x;
                    }
                    if (x > maxX) {
                        maxX = x;
                    }
                    if (y < minY) {
                        minY = y;
                    }
                    if (y > maxY) {
                        maxY = y;
                    }
                }
            }
        }

        // Alpha final : zone pleine + anneaux (extension sous les traits, bord lissé)
        byte[] alpha = new byte[n];
        for (int y = minY; y <= maxY; y++) {
            int row = y * w;
            for (int x = minX; x <= maxX; x++) {
                if (mask[row + x] != 0) {
                    alpha[row + x] = (byte) 255;
                }
            }
        }
        final int denom = 255 - tol;
        for (int k = 1; k <= expand + 1; k++) {
            int x0 = Math.max(0, minX - k);
            int x1 = Math.min(w - 1, maxX + k);
            int y0 = Math.max(0, minY - k);
            int y1 = Math.min(h - 1, maxY + k);
            for (int y = y0; y <= y1; y++) {
                int row = y * w;
                for (int x = x0; x <= x1; x++) {
                    int i = row + x;
                    if (mask[i] != 0) {
                        continue;
                    }
                    boolean nb = (x > 0 && mask[i - 1] != 0 && mask[i - 1] <= k)
                            || (x < w - 1 && mask[i + 1] != 0 && mask[i + 1] <= k)
                            || (y > 0 && mask[i - w] != 0 && mask[i - w] <= k)
                            || (y < h - 1 && mask[i + w] != 0 && mask[i + w] <= k);
                    if (!nb) {
                        continue;
                    }
                    int d = dist(ref[i], ta, tr, tg, tb);
                    int val;
                    if (d <= tol) {
                        val = 0;
                    } else if (k <= expand && (target[i] >>> 24) < 8) {
                        val = 255;
                    } else {
                        val = 255 * (255 - d) / denom;
                    }
                    if (val > 0) {
                        alpha[i] = (byte) val;
                        mask[i] = (byte) (k + 1);
                    }
                }
            }
        }

        int px0 = Math.max(0, minX - expand - 1);
        int px1 = Math.min(w - 1, maxX + expand + 1);
        int py0 = Math.max(0, minY - expand - 1);
        int py1 = Math.min(h - 1, maxY + expand + 1);
        int bw = px1 - px0 + 1;
        int bh = py1 - py0 + 1;
        byte[] raw = new byte[bw * bh];
        for (int y = 0; y < bh; y++) {
            System.arraycopy(alpha, (py0 + y) * w + px0, raw, y * bw, bw);
        }
        return pack(px0, py0, bw, bh, raw);
    }

    private static byte[] pack(int x0, int y0, int bw, int bh, byte[] raw) {
        Deflater def = new Deflater(Deflater.BEST_SPEED);
        def.setInput(raw);
        def.finish();
        ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(64, raw.length / 8));
        byte[] buf = new byte[8192];
        while (!def.finished()) {
            int c = def.deflate(buf);
            bos.write(buf, 0, c);
        }
        def.end();
        byte[] comp = bos.toByteArray();
        ByteBuffer bb = ByteBuffer.allocate(HEADER + comp.length);
        bb.putInt(x0);
        bb.putInt(y0);
        bb.putInt(bw);
        bb.putInt(bh);
        bb.putInt(raw.length);
        bb.put(comp);
        return bb.array();
    }

    /** Applique la couleur sur le calque avec la zone enregistrée. */
    static void apply(Bitmap bmp, byte[] data, int color, int opacity) {
        if (bmp == null || bmp.isRecycled() || data == null || data.length < HEADER) {
            return;
        }
        try {
            ByteBuffer bb = ByteBuffer.wrap(data);
            int x0 = bb.getInt();
            int y0 = bb.getInt();
            int bw = bb.getInt();
            int bh = bb.getInt();
            int rawLen = bb.getInt();
            if (bw <= 0 || bh <= 0 || rawLen != bw * bh) {
                return;
            }
            byte[] raw = new byte[rawLen];
            Inflater inf = new Inflater();
            inf.setInput(data, HEADER, data.length - HEADER);
            int off = 0;
            try {
                while (off < rawLen && !inf.finished()) {
                    int c = inf.inflate(raw, off, rawLen - off);
                    if (c == 0 && (inf.needsInput() || inf.needsDictionary())) {
                        break;
                    }
                    off += c;
                }
            } finally {
                inf.end();
            }
            if (off != rawLen) {
                return;
            }
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            int cx0 = Math.max(0, x0);
            int cy0 = Math.max(0, y0);
            int cx1 = Math.min(w, x0 + bw);
            int cy1 = Math.min(h, y0 + bh);
            if (cx1 <= cx0 || cy1 <= cy0) {
                return;
            }
            int cw = cx1 - cx0;
            int ch = cy1 - cy0;
            int[] px = new int[cw * ch];
            bmp.getPixels(px, 0, cw, cx0, cy0, cw, ch);

            final int cr = (color >> 16) & 255;
            final int cg = (color >> 8) & 255;
            final int cb = color & 255;
            final int ca = color >>> 24;
            final int op = Math.max(0, Math.min(255, opacity));
            for (int y = 0; y < ch; y++) {
                int rawRow = (cy0 - y0 + y) * bw + (cx0 - x0);
                int pxRow = y * cw;
                for (int x = 0; x < cw; x++) {
                    int a = raw[rawRow + x] & 255;
                    if (a == 0) {
                        continue;
                    }
                    int sa = a * ca / 255 * op / 255;
                    if (sa <= 0) {
                        continue;
                    }
                    int p = px[pxRow + x];
                    int da = p >>> 24;
                    if (sa >= 255 || da == 0) {
                        px[pxRow + x] = (sa << 24) | (cr << 16) | (cg << 8) | cb;
                    } else {
                        float s = sa / 255f;
                        float d = da / 255f;
                        float oa = s + d * (1f - s);
                        float k = d * (1f - s);
                        int r = Math.round((cr * s + ((p >> 16) & 255) * k) / oa);
                        int g = Math.round((cg * s + ((p >> 8) & 255) * k) / oa);
                        int b = Math.round((cb * s + (p & 255) * k) / oa);
                        px[pxRow + x] = (Math.round(oa * 255f) << 24)
                                | (Math.min(255, r) << 16)
                                | (Math.min(255, g) << 8)
                                | Math.min(255, b);
                    }
                }
            }
            bmp.setPixels(px, 0, cw, cx0, cy0, cw, ch);
        } catch (DataFormatException | OutOfMemoryError e) {
            // Zone illisible ou mémoire insuffisante : le remplissage est ignoré.
        }
    }
}
